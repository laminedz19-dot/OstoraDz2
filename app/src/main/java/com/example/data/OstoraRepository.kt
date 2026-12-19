package com.example.data

import android.content.Context
import android.util.Log
import com.example.auth.AuthManager
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.ConcurrentHashMap

/** Minimal session contract so OstoraRepository works with Supabase Auth or test fakes. */
data class AuthSessionUser(
    val uid: String,
    val email: String? = null,
    val isEmailVerified: Boolean = false
)

interface AuthSessionProvider {
    fun currentUser(): AuthSessionUser?
}

class SupabaseAuthSessionProvider(
    private val clientProvider: () -> SupabaseClient? = { SupabaseClientProvider.getOrNull() }
) : AuthSessionProvider {
    override fun currentUser(): AuthSessionUser? {
        val user = clientProvider()?.auth?.currentUserOrNull() ?: return null
        return AuthSessionUser(
            uid = user.id,
            email = user.email,
            isEmailVerified = AuthManager.isEmailVerified(user)
        )
    }
}

class OstoraRepository(
    private val authProvider: AuthSessionProvider = SupabaseAuthSessionProvider(),
    private val accountDataSource: AccountDataSource? = SupabaseClientProvider.getOrNull()?.let(::SupabaseAccountDataSource),
    private val educationRecords: EducationRecordsRepository = EducationRecordsRepository(
        SupabaseClientProvider.getOrNull()?.let(::SupabaseEducationRecords)
    )
) {
    @Suppress("UNUSED_PARAMETER")
    constructor(context: Context) : this()

    private val profileStreams = ConcurrentHashMap<String, MutableStateFlow<TeacherProfile?>>()
    private val paymentConfigStream = MutableStateFlow(PaymentConfig())
    private val myRequestsStreams = ConcurrentHashMap<String, MutableStateFlow<List<SubscriptionRequest>>>()
    private val allRequestsStream = MutableStateFlow<List<SubscriptionRequest>>(emptyList())
    private val activationCodesStream = MutableStateFlow<List<ActivationCode>>(emptyList())

    companion object {
        private const val TAG = "OstoraRepository"
        const val ADMIN_EMAIL = "laminedz.19@gmail.com"
        const val SUPABASE_UNCONFIGURED_MESSAGE = EducationRecordsRepository.UNCONFIGURED_MESSAGE
    }

    private fun profileStream(uid: String): MutableStateFlow<TeacherProfile?> =
        profileStreams.getOrPut(uid) { MutableStateFlow(null) }

    private fun myRequestsStream(uid: String): MutableStateFlow<List<SubscriptionRequest>> =
        myRequestsStreams.getOrPut(uid) { MutableStateFlow(emptyList()) }

    fun isCurrentUserAdmin(): Boolean {
        val user = authProvider.currentUser() ?: return false
        return user.email?.trim().equals(ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun requireUserId(): String =
        authProvider.currentUser()?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً.")

    private fun requireAccountSource(): AccountDataSource =
        accountDataSource ?: throw IllegalStateException(SUPABASE_UNCONFIGURED_MESSAGE)

    // --- PROFILE ---

    fun observeProfile(userId: String): Flow<TeacherProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        val source = accountDataSource
        if (source == null) {
            emit(null)
            return@flow
        }
        val state = profileStream(uid)
        state.value = source.getProfile(uid)
        emitAll(state)
    }

    suspend fun ensureProfileInitialized(defaultDisplayName: String): Result<Unit> {
        val uid = authProvider.currentUser()?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("المستخدم غير مسجل الدخول."))
        return try {
            val source = accountDataSource ?: return Result.success(Unit)
            val existing = source.getProfile(uid)
            val safeName = defaultDisplayName.trim().take(100)
            if (existing != null &&
                safeName.isNotBlank() &&
                existing.fullName.trim() == "أستاذ الرياضيات"
            ) {
                source.updateProfileHeader(
                    userId = uid,
                    fullName = safeName,
                    wilaya = existing.wilaya,
                    schoolName = existing.schoolName,
                    academicYear = existing.academicYear,
                    taughtLevels = existing.taughtLevels
                )
                profileStream(uid).value = source.getProfile(uid)
            } else {
                profileStream(uid).value = existing
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed ensuring profile initialized: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    suspend fun saveProfileHeader(
        fullName: String,
        wilaya: String,
        schoolName: String,
        academicYear: String,
        taughtLevels: List<String>
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(100)
            require(cleanName.isNotEmpty()) { "يرجى إدخال اسم الأستاذ(ة)" }
            val cleanWilaya = wilaya.trim().take(80)
            val cleanSchool = schoolName.trim().take(120)
            val cleanYear = academicYear.trim().ifBlank { "2026 / 2027" }.take(30)
            val cleanLevels = taughtLevels.filter { it in listOf("1AM", "2AM", "3AM", "4AM") }.distinct().take(4)

            val source = requireAccountSource()
            source.updateProfileHeader(
                userId = uid,
                fullName = cleanName,
                wilaya = cleanWilaya,
                schoolName = cleanSchool,
                academicYear = cleanYear,
                taughtLevels = cleanLevels
            )
            profileStream(uid).value = runCatching { source.getProfile(uid) }.getOrNull()
                ?: profileStream(uid).value?.copy(
                    fullName = cleanName,
                    wilaya = cleanWilaya,
                    schoolName = cleanSchool,
                    academicYear = cleanYear,
                    taughtLevels = cleanLevels
                )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving profile header: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    suspend fun updateCompletedResources(completedResources: List<String>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val safeList = completedResources.distinct().take(200)
            val source = requireAccountSource()
            source.updateCompletedResources(uid, safeList)
            profileStream(uid).value = runCatching { source.getProfile(uid) }.getOrNull()
                ?: profileStream(uid).value?.copy(completedResources = safeList)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed updating completed resources: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    suspend fun updateTenureChecklist(checklist: List<String>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val safeList = checklist.distinct().take(30)
            val source = requireAccountSource()
            source.updateTenureChecklist(uid, safeList)
            profileStream(uid).value = runCatching { source.getProfile(uid) }.getOrNull()
                ?: profileStream(uid).value?.copy(tenureChecklist = safeList)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed updating tenure checklist: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    // --- SUBSCRIPTION PAYMENTS & ADMIN VERIFICATION ---

    fun observePaymentConfig(): Flow<PaymentConfig> = flow {
        requireUserId()
        val source = accountDataSource
        if (source == null) {
            emit(PaymentConfig())
            return@flow
        }
        paymentConfigStream.value = source.getPaymentConfig()
        emitAll(paymentConfigStream)
    }

    fun observeMySubscriptionRequests(userId: String): Flow<List<SubscriptionRequest>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        val source = accountDataSource
        if (source == null) {
            emit(emptyList())
            return@flow
        }
        val state = myRequestsStream(uid)
        state.value = source.listMySubscriptionRequests(uid)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        emitAll(state)
    }

    fun observeAllSubscriptionRequests(): Flow<List<SubscriptionRequest>> = flow {
        requireUserId()
        if (!isCurrentUserAdmin()) {
            emit(emptyList())
            return@flow
        }
        val source = accountDataSource
        if (source == null) {
            emit(emptyList())
            return@flow
        }
        allRequestsStream.value = source.listAllSubscriptionRequests()
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        emitAll(allRequestsStream)
    }

    suspend fun submitSubscriptionPayment(
        plan: SubscriptionPlan,
        method: PaymentMethod,
        receiptRef: String,
        payerName: String,
        note: String,
        teacherName: String,
        receiptImageBase64: String = ""
    ): Result<String> {
        return try {
            val uid = requireUserId()
            require(plan in SubscriptionPlan.paidPlans) { "يرجى اختيار باقة اشتراك صالحة" }
            val cleanRef = receiptRef.trim().take(60)
            val cleanPayer = payerName.trim().take(100)
            require(cleanRef.length >= 4) { "يرجى إدخال رقم الوصل أو المرجع (4 أحرف على الأقل)" }
            require(cleanPayer.length >= 2) { "يرجى إدخال اسم صاحب التحويل" }

            val cleanNote = note.trim().take(400)
            val cleanReceiptImg = receiptImageBase64.trim()
                .takeIf { it.isNotEmpty() && it.length <= 150_000 }
                .orEmpty()

            val source = requireAccountSource()
            val requestId = source.submitSubscriptionPayment(
                planCode = plan.code,
                methodCode = method.code,
                receiptRef = cleanRef,
                receiptImageBase64 = cleanReceiptImg,
                payerName = cleanPayer,
                note = cleanNote
            )
            runCatching {
                myRequestsStream(uid).value = source.listMySubscriptionRequests(uid)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                profileStream(uid).value = source.getProfile(uid)
            }
            Result.success(requestId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed submitting subscription payment: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    suspend fun savePaymentConfig(
        accountHolder: String,
        ccpAccount: String,
        baridiMobRip: String,
        supportContact: String
    ): Result<Unit> {
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            val cleanHolder = accountHolder.trim().take(120)
            require(cleanHolder.isNotEmpty()) { "يرجى إدخال اسم صاحب الحساب" }

            val cleanCcp = ccpAccount.trim().take(60)
            val cleanRip = baridiMobRip.trim().take(60)
            val cleanSupport = supportContact.trim().take(160)

            val source = requireAccountSource()
            source.savePaymentConfig(cleanHolder, cleanCcp, cleanRip, cleanSupport)
            paymentConfigStream.value = runCatching { source.getPaymentConfig() }.getOrElse {
                PaymentConfig(
                    id = "payment_config",
                    accountHolder = cleanHolder,
                    ccpAccount = cleanCcp,
                    baridiMobRip = cleanRip,
                    supportContact = cleanSupport
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving payment config: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    suspend fun reviewSubscriptionRequest(
        request: SubscriptionRequest,
        approve: Boolean,
        adminNote: String
    ): Result<Unit> {
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            require(request.id.isNotBlank() && request.userId.isNotBlank()) { "بيانات الطلب غير مكتملة" }

            val cleanAdminNote = adminNote.trim().take(300)
            val source = requireAccountSource()
            source.reviewSubscriptionRequest(request.id, approve, cleanAdminNote)
            runCatching {
                allRequestsStream.value = source.listAllSubscriptionRequests()
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                if (request.userId == authProvider.currentUser()?.uid) {
                    profileStream(request.userId).value = source.getProfile(request.userId)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed reviewing subscription request: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    // --- ACTIVATION CODES (رموز التفعيل الفوري) ---

    data class ActivationReceipt(
        val code: String,
        val plan: SubscriptionPlan,
        val durationDays: Int,
        val expiresAtMillis: Long?
    )

    fun extractActivationCode(rawInput: String): String {
        val bidiCleaned = rawInput
            .replace(Regex("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]"), "")
        val normalizedDigits = buildString(bidiCleaned.length) {
            bidiCleaned.forEach { ch ->
                when (ch) {
                    in '٠'..'٩' -> append(('0'.code + (ch - '٠')).toChar())
                    in '۰'..'۹' -> append(('0'.code + (ch - '۰')).toChar())
                    else -> append(ch)
                }
            }
        }.uppercase()
        val ostMatch = Regex("OST-[A-Z0-9]{2,6}-[A-Z0-9]{4,10}").find(normalizedDigits)
        if (ostMatch != null) return ostMatch.value
        return normalizedDigits.filter { ch -> ch in 'A'..'Z' || ch in '0'..'9' || ch == '-' || ch == '_' }
    }

    fun observeActivationCodes(): Flow<List<ActivationCode>> = flow {
        requireUserId()
        if (!isCurrentUserAdmin()) {
            emit(emptyList())
            return@flow
        }
        val source = accountDataSource
        if (source == null) {
            emit(emptyList())
            return@flow
        }
        activationCodesStream.value = source.listActivationCodes()
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        emitAll(activationCodesStream)
    }

    suspend fun createActivationCodeBatch(
        plan: SubscriptionPlan,
        count: Int,
        durationDays: Int,
        note: String
    ): Result<List<String>> {
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            require(plan in SubscriptionPlan.paidPlans) { "يرجى اختيار باقة صالحة" }
            val safeCount = count.coerceIn(1, 200)
            val safeDuration = durationDays.coerceIn(0, 3650)
            val cleanNote = note.trim().take(200)

            val source = requireAccountSource()
            val codes = source.createActivationCodeBatch(plan.code, safeCount, safeDuration, cleanNote)
            runCatching {
                activationCodesStream.value = source.listActivationCodes()
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            Result.success(codes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed creating activation code batch: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    suspend fun toggleActivationCodeDisabled(codeId: String, disabled: Boolean): Result<Unit> {
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            require(codeId.isNotBlank()) { "رمز غير صالح" }
            val source = requireAccountSource()
            source.toggleActivationCodeDisabled(codeId, disabled)
            runCatching {
                activationCodesStream.value = source.listActivationCodes()
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed toggling activation code: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateTeacherSubscription(
        targetUid: String,
        active: Boolean,
        plan: SubscriptionPlan,
        durationDays: Int
    ): Result<Unit> {
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            require(targetUid.isNotBlank()) { "معرّف الأستاذ غير صالح" }
            val safeDuration = durationDays.coerceIn(0, 3650)

            val source = requireAccountSource()
            source.adminUpdateTeacherSubscription(targetUid, active, plan.code, safeDuration)
            if (targetUid == authProvider.currentUser()?.uid) {
                runCatching { profileStream(targetUid).value = source.getProfile(targetUid) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed updating teacher subscription: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    suspend fun deleteActivationCode(codeId: String): Result<Unit> {
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            require(codeId.isNotBlank()) { "رمز غير صالح" }
            val source = requireAccountSource()
            source.deleteActivationCode(codeId)
            runCatching {
                activationCodesStream.value = source.listActivationCodes()
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed deleting activation code: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    suspend fun redeemActivationCode(
        rawCode: String,
        teacherName: String
    ): Result<ActivationReceipt> {
        val normalized = extractActivationCode(rawCode)
        return try {
            val uid = requireUserId()
            require(normalized.matches(Regex("^[A-Z0-9_\\-]{6,32}$"))) {
                "صيغة رمز التفعيل غير صالحة (مثلاً: OST-ANN-7K4M9P)"
            }
            val cleanName = teacherName.trim().ifBlank { "أستاذ الرياضيات" }.take(100)
            val source = requireAccountSource()
            val result = source.redeemActivationCode(normalized, cleanName)
            if (!result.ok) {
                val failure: Exception = when (result.error) {
                    "TOO_MANY_ATTEMPTS" -> IllegalStateException("تم تجاوز الحد الأقصى لمحاولات التفعيل. يرجى الانتظار ساعة والمحاولة مجدداً.")
                    "CODE_DISABLED" -> IllegalStateException("عذراً، هذا الرمز موقوف حالياً من طرف الإدارة.")
                    "CODE_USED" -> IllegalStateException("عذراً، هذا الرمز تم استخدامه مسبقاً.")
                    else -> IllegalArgumentException("رمز التفعيل غير صحيح. تأكد من كتابته بدقة أو تواصَل مع الإدارة.")
                }
                return Result.failure(failure)
            }
            val plan = SubscriptionPlan.fromCode(result.planCode)
            val expiresAtMillis = AppTimestamp.fromIsoOrNull(result.expiresAtIso)?.toDate()?.time
            runCatching { profileStream(uid).value = source.getProfile(uid) }
            Result.success(
                ActivationReceipt(
                    code = result.code.ifBlank { normalized },
                    plan = plan,
                    durationDays = result.durationDays,
                    expiresAtMillis = expiresAtMillis
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed redeeming activation code: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    private inline fun <T> observeUserRecords(
        userId: String,
        crossinline source: (String) -> Flow<List<T>>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        emitAll(source(uid))
    }

    private suspend inline fun <R> withAuthenticatedUser(
        block: (String) -> Result<R>
    ): Result<R> {
        val uid = authProvider.currentUser()?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول أولاً."))
        return block(uid)
    }

    suspend fun refreshEducationRecords(userId: String) {
        val uid = authProvider.currentUser()?.uid ?: return
        if (uid == userId) {
            educationRecords.refreshAll(uid)
        }
    }

    // --- LESSON NOTES (Supabase education_records) ---

    fun observeLessonNotes(userId: String): Flow<List<LessonNote>> =
        observeUserRecords(userId) { uid -> educationRecords.observeLessonNotes(uid) }

    suspend fun saveLessonNote(note: LessonNote): Result<String> =
        withAuthenticatedUser { uid -> educationRecords.saveLessonNote(uid, note) }

    suspend fun deleteLessonNote(noteId: String): Result<Unit> =
        withAuthenticatedUser { uid -> educationRecords.deleteLessonNote(uid, noteId) }

    // --- ASSESSMENTS (Supabase education_records) ---

    fun observeAssessments(userId: String): Flow<List<AssessmentDoc>> =
        observeUserRecords(userId) { uid -> educationRecords.observeAssessments(uid) }

    suspend fun saveAssessment(assessment: AssessmentDoc): Result<String> =
        withAuthenticatedUser { uid -> educationRecords.saveAssessment(uid, assessment) }

    suspend fun deleteAssessment(assessmentId: String): Result<Unit> =
        withAuthenticatedUser { uid -> educationRecords.deleteAssessment(uid, assessmentId) }

    // --- CUSTOM EXERCISES (Supabase education_records) ---

    fun observeCustomExercises(userId: String): Flow<List<CustomExercise>> =
        observeUserRecords(userId) { uid -> educationRecords.observeCustomExercises(uid) }

    suspend fun saveCustomExercise(exercise: CustomExercise): Result<String> =
        withAuthenticatedUser { uid -> educationRecords.saveCustomExercise(uid, exercise) }

    suspend fun deleteCustomExercise(exerciseId: String): Result<Unit> =
        withAuthenticatedUser { uid -> educationRecords.deleteCustomExercise(uid, exerciseId) }

    // --- PEDAGOGICAL DAILY LOGS (Supabase education_records) ---

    fun observePedagogicalLogs(userId: String): Flow<List<PedagogicalLog>> =
        observeUserRecords(userId) { uid -> educationRecords.observePedagogicalLogs(uid) }

    suspend fun savePedagogicalLog(log: PedagogicalLog): Result<String> =
        withAuthenticatedUser { uid -> educationRecords.savePedagogicalLog(uid, log) }

    suspend fun deletePedagogicalLog(logId: String): Result<Unit> =
        withAuthenticatedUser { uid -> educationRecords.deletePedagogicalLog(uid, logId) }

    // --- STUDENT GRADES (Supabase education_records) ---

    fun observeStudentGrades(userId: String): Flow<List<StudentGrade>> =
        observeUserRecords(userId) { uid -> educationRecords.observeStudentGrades(uid) }

    suspend fun saveStudentGrade(grade: StudentGrade): Result<String> =
        withAuthenticatedUser { uid -> educationRecords.saveStudentGrade(uid, grade) }

    suspend fun deleteStudentGrade(gradeId: String): Result<Unit> =
        withAuthenticatedUser { uid -> educationRecords.deleteStudentGrade(uid, gradeId) }

    // --- WEEKLY TIMETABLE SLOTS (Supabase education_records) ---

    fun observeTimetableSlots(userId: String): Flow<List<TimetableSlot>> =
        observeUserRecords(userId) { uid -> educationRecords.observeTimetableSlots(uid) }

    suspend fun saveTimetableSlot(slot: TimetableSlot): Result<String> =
        withAuthenticatedUser { uid -> educationRecords.saveTimetableSlot(uid, slot) }

    suspend fun deleteTimetableSlot(slotId: String): Result<Unit> =
        withAuthenticatedUser { uid -> educationRecords.deleteTimetableSlot(uid, slotId) }

    // --- ATTENDANCE & CLASSROOM PARTICIPATION (Supabase education_records) ---

    fun observeAttendanceRecords(userId: String): Flow<List<AttendanceRecord>> =
        observeUserRecords(userId) { uid -> educationRecords.observeAttendanceRecords(uid) }

    suspend fun saveAttendanceRecord(record: AttendanceRecord): Result<String> =
        withAuthenticatedUser { uid -> educationRecords.saveAttendanceRecord(uid, record) }

    suspend fun deleteAttendanceRecord(recordId: String): Result<Unit> =
        withAuthenticatedUser { uid -> educationRecords.deleteAttendanceRecord(uid, recordId) }

    suspend fun saveStudentGradesBatch(grades: List<StudentGrade>): Result<Int> =
        withAuthenticatedUser { uid -> educationRecords.saveStudentGradesBatch(uid, grades) }
}
