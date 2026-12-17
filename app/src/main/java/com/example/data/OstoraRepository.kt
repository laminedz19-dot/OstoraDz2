package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class OstoraRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val functions: FirebaseFunctions by lazy { FirebaseFunctions.getInstance("us-central1") }

    suspend fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.getIdToken(true).await().claims["admin"] == true
    }

    private suspend fun callFunction(name: String, data: Map<String, Any?> = emptyMap()): Map<String, Any?> {
        val response = functions.getHttpsCallable(name).call(data).await()
        val raw = response.data as? Map<*, *> ?: return emptyMap()
        return raw.entries.mapNotNull { (key, value) ->
            (key as? String)?.let { it to value }
        }.toMap()
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً.")

    private fun userDocRef(uid: String) = db.collection("users").document(uid)

    fun observeProfile(userId: String): Flow<TeacherProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        val path = "users/$uid"
        emitAll(
            userDocRef(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            TeacherProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileInitialized(defaultDisplayName: String): Result<Unit> {
        return try {
            requireUserId()
            callFunction("ensureMyProfile", mapOf("displayName" to defaultDisplayName.trim().take(100)))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(100)
            require(cleanName.isNotEmpty()) { "يرجى إدخال اسم الأستاذ(ة)" }
            val cleanWilaya = wilaya.trim().take(80)
            val cleanSchool = schoolName.trim().take(120)
            val cleanYear = academicYear.trim().ifBlank { "2026 / 2027" }.take(30)
            val cleanLevels = taughtLevels.filter { it in listOf("1AM", "2AM", "3AM", "4AM") }.distinct().take(4)

            val docRef = userDocRef(uid)
            path = docRef.path
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "wilaya" to cleanWilaya,
                        "schoolName" to cleanSchool,
                        "academicYear" to cleanYear,
                        "taughtLevels" to cleanLevels,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to cleanName,
                        "wilaya" to cleanWilaya,
                        "schoolName" to cleanSchool,
                        "academicYear" to cleanYear,
                        "taughtLevels" to cleanLevels,
                        "completedResources" to emptyList<String>(),
                        "tenureChecklist" to emptyList<String>(),
                        "subscriptionStatus" to SubscriptionStatus.TRIAL.code,
                        "subscriptionPlan" to SubscriptionPlan.NONE.code,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setCompletedResource(resourceKey: String, completed: Boolean): Result<Unit> {
        val key = resourceKey.trim().take(160)
        if (key.isBlank()) return Result.failure(IllegalArgumentException("معرف المورد غير صالح"))
        return updateProfileArray("completedResources", key, completed)
    }

    suspend fun setTenureChecklistItem(itemKey: String, checked: Boolean): Result<Unit> {
        val key = itemKey.trim().take(160)
        if (key.isBlank()) return Result.failure(IllegalArgumentException("معرف العنصر غير صالح"))
        return updateProfileArray("tenureChecklist", key, checked)
    }

    private suspend fun updateProfileArray(field: String, value: String, add: Boolean): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            userDocRef(uid).update(
                mapOf(
                    field to if (add) FieldValue.arrayUnion(value) else FieldValue.arrayRemove(value),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun isoTimestamp(date: Date): String = SimpleDateFormat(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        Locale.US
    ).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(date)

    private fun jsonValue(value: Any?): Any? = when (value) {
        null -> JSONObject.NULL
        is com.google.firebase.Timestamp -> isoTimestamp(value.toDate())
        is Date -> isoTimestamp(value)
        is Map<*, *> -> JSONObject().apply {
            value.forEach { (key, item) -> if (key is String) put(key, jsonValue(item)) }
        }
        is Iterable<*> -> JSONArray().apply { value.forEach { put(jsonValue(it)) } }
        is Array<*> -> JSONArray().apply { value.forEach { put(jsonValue(it)) } }
        is String, is Number, is Boolean -> value
        else -> value.toString()
    }

    suspend fun requireServerProAccess() {
        requireUserId()
        callFunction("assertMyProAccess")
    }

    suspend fun exportMyDataJson(): Result<String> {
        return try {
            val uid = requireUserId()
            val profile = userDocRef(uid).get(Source.SERVER).await()
            val exportedAt = isoTimestamp(Date())
            val archive = JSONObject()
                .put("schemaVersion", 1)
                .put("exportedAt", exportedAt)
                .put("account", JSONObject().put("uid", uid).put("email", auth.currentUser?.email ?: JSONObject.NULL))
                .put("profile", if (profile.exists()) jsonValue(profile.data) else JSONObject.NULL)
            val collections = JSONObject()
            val privateCollections = listOf(
                "lesson_notes", "assessments", "pedagogical_logs", "student_grades",
                "timetable_slots", "attendance_records"
            )
            for (collectionName in privateCollections) {
                val snapshot = userDocRef(uid).collection(collectionName).get(Source.SERVER).await()
                val records = JSONArray()
                snapshot.documents.forEach { document ->
                    val record = JSONObject().put("_documentId", document.id)
                    document.data?.forEach { (key, value) -> record.put(key, jsonValue(value)) }
                    records.put(record)
                }
                collections.put(collectionName, records)
            }
            val requests = db.collection("subscription_requests")
                .whereEqualTo("userId", uid)
                .get(Source.SERVER)
                .await()
            val paymentRequests = JSONArray()
            requests.documents.forEach { document ->
                val record = JSONObject().put("_documentId", document.id)
                document.data?.forEach { (key, value) -> record.put(key, jsonValue(value)) }
                paymentRequests.put(record)
            }
            collections.put("subscription_requests", paymentRequests)
            archive.put("data", collections)
            Result.success(archive.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("تعذر إنشاء نسخة كاملة من الخادم. يلزم اتصال بالإنترنت؛ لم يُصدّر ملف جزئي.", e))
        }
    }

    suspend fun deleteMyAccount(): Result<Unit> {
        return try {
            requireUserId()
            callFunction("deleteMyAccount")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- SUBSCRIPTION PAYMENTS & ADMIN VERIFICATION ---

    fun observePaymentConfig(): Flow<PaymentConfig> = flow {
        val uid = requireUserId()
        val path = "app_settings/payment_config"
        emitAll(
            db.collection("app_settings").document("payment_config")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            PaymentConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: PaymentConfig()
                    } else {
                        PaymentConfig()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMySubscriptionRequests(userId: String): Flow<List<SubscriptionRequest>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        val path = "subscription_requests"
        emitAll(
            db.collection("subscription_requests")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SubscriptionRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllSubscriptionRequests(): Flow<List<SubscriptionRequest>> = flow {
        val uid = requireUserId()
        if (!isCurrentUserAdmin()) {
            emit(emptyList())
            return@flow
        }
        val path = "subscription_requests"
        emitAll(
            db.collection("subscription_requests")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SubscriptionRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitSubscriptionPayment(
        plan: SubscriptionPlan,
        method: PaymentMethod,
        receiptRef: String,
        payerName: String,
        note: String,
        teacherName: String
    ): Result<String> {
        return try {
            requireUserId()
            require(plan in SubscriptionPlan.paidPlans) { "يرجى اختيار باقة اشتراك صالحة" }
            val cleanRef = receiptRef.trim().take(60)
            val cleanPayer = payerName.trim().take(100)
            require(cleanRef.length >= 4) { "يرجى إدخال رقم الوصل أو المرجع (4 أحرف على الأقل)" }
            require(cleanPayer.length >= 2) { "يرجى إدخال اسم صاحب التحويل" }
            val response = callFunction(
                "submitPaymentRequest",
                mapOf(
                    "planId" to plan.code,
                    "paymentMethod" to method.code,
                    "receiptRef" to cleanRef,
                    "payerName" to cleanPayer,
                    "note" to note.trim().take(400),
                    "teacherName" to teacherName.trim().take(100)
                )
            )
            Result.success(response["requestId"] as? String ?: error("لم يُرجع الخادم رقم الطلب"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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
            callFunction(
                "savePaymentConfig",
                mapOf(
                    "accountHolder" to accountHolder.trim().take(120),
                    "ccpAccount" to ccpAccount.trim().take(60),
                    "baridiMobRip" to baridiMobRip.trim().take(60),
                    "supportContact" to supportContact.trim().take(160)
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reviewSubscriptionRequest(
        request: SubscriptionRequest,
        approve: Boolean,
        adminNote: String
    ): Result<Unit> {
        return try {
            require(request.id.isNotBlank()) { "معرف الطلب غير صالح" }
            callFunction(
                "reviewSubscriptionRequest",
                mapOf("requestId" to request.id, "approve" to approve, "adminNote" to adminNote.trim().take(300))
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- ACTIVATION CODES (رموز التفعيل الفوري) ---

    fun observeActivationCodes(): Flow<List<ActivationCode>> = flow {
        val uid = requireUserId()
        if (!isCurrentUserAdmin()) {
            emit(emptyList())
            return@flow
        }
        val path = "activation_codes"
        emitAll(
            db.collection("activation_codes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ActivationCode::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createActivationCode(
        plan: SubscriptionPlan,
        note: String
    ): Result<String> {
        return try {
            require(plan in SubscriptionPlan.paidPlans) { "يرجى اختيار باقة صالحة" }
            val response = callFunction(
                "createActivationCode",
                mapOf("planId" to plan.code, "note" to note.trim().take(200))
            )
            Result.success(response["code"] as? String ?: error("لم يُرجع الخادم رمز التفعيل"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteActivationCode(codeId: String): Result<Unit> {
        return try {
            require(codeId.isNotBlank()) { "رمز غير صالح" }
            callFunction("deleteActivationCode", mapOf("code" to codeId.trim()))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun redeemActivationCode(
        rawCode: String,
        teacherName: String
    ): Result<SubscriptionPlan> {
        return try {
            requireUserId()
            val response = callFunction("redeemActivationCode", mapOf("code" to rawCode.trim().uppercase().replace(" ", "")))
            val plan = SubscriptionPlan.fromCode(response["planId"] as? String ?: "")
            require(plan in SubscriptionPlan.paidPlans) { "ردّ الخادم بباقة غير صالحة" }
            Result.success(plan)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- LESSON NOTES ---

    fun observeLessonNotes(userId: String): Flow<List<LessonNote>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        val path = "users/$uid/lesson_notes"
        emitAll(
            userDocRef(uid).collection("lesson_notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LessonNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveLessonNote(note: LessonNote): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lesson_notes"
        return try {
            val uid = requireUserId()
            val cleanDomain = note.domain.trim().ifBlank { "أنشطة عددية" }.take(80)
            val cleanSequence = note.sequenceTitle.trim().take(150)
            val cleanResource = note.resourceTitle.trim().take(180)
            require(cleanSequence.isNotEmpty()) { "يرجى إدخال عنوان المقطع التعليمي" }
            require(cleanResource.isNotEmpty()) { "يرجى إدخال عنوان المورد المعرفي" }

            val validLevel = MathLevel.fromCode(note.level).code
            val validTerm = AcademicTerm.fromCode(note.term).code
            val validStyle = NoteTemplateStyle.fromCode(note.templateStyle).code
            val validDuration = note.durationMinutes.coerceIn(15L, 240L)

            val col = userDocRef(uid).collection("lesson_notes")
            val isUpdate = note.id.isNotBlank()
            val docRef = if (isUpdate) col.document(note.id) else col.document()
            path = docRef.path

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "level" to validLevel,
                        "term" to validTerm,
                        "domain" to cleanDomain,
                        "sequenceTitle" to cleanSequence,
                        "resourceTitle" to cleanResource,
                        "templateStyle" to validStyle,
                        "durationMinutes" to validDuration,
                        "targetCompetency" to note.targetCompetency.trim().take(500),
                        "warmUpStage" to note.warmUpStage.trim().take(2000),
                        "discoveryStage" to note.discoveryStage.trim().take(4000),
                        "summaryStage" to note.summaryStage.trim().take(4000),
                        "applicationStage" to note.applicationStage.trim().take(4000),
                        "pedagogicalNotes" to note.pedagogicalNotes.trim().take(1500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "level" to validLevel,
                        "term" to validTerm,
                        "domain" to cleanDomain,
                        "sequenceTitle" to cleanSequence,
                        "resourceTitle" to cleanResource,
                        "templateStyle" to validStyle,
                        "durationMinutes" to validDuration,
                        "targetCompetency" to note.targetCompetency.trim().take(500),
                        "warmUpStage" to note.warmUpStage.trim().take(2000),
                        "discoveryStage" to note.discoveryStage.trim().take(4000),
                        "summaryStage" to note.summaryStage.trim().take(4000),
                        "applicationStage" to note.applicationStage.trim().take(4000),
                        "pedagogicalNotes" to note.pedagogicalNotes.trim().take(1500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (note.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLessonNote(noteId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lesson_notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "معرف المذكرة غير صالح" }
            val docRef = userDocRef(uid).collection("lesson_notes").document(noteId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ASSESSMENTS ---

    fun observeAssessments(userId: String): Flow<List<AssessmentDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        val path = "users/$uid/assessments"
        emitAll(
            userDocRef(uid).collection("assessments")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AssessmentDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveAssessment(assessment: AssessmentDoc): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assessments"
        return try {
            val uid = requireUserId()
            val cleanTitle = assessment.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان الموضوع" }
            val cleanExercises = assessment.exercises
                .filter { it.statement.isNotBlank() }
                .take(12)
            require(cleanExercises.isNotEmpty()) { "يرجى إضافة تمرين واحد على الأقل" }

            val validType = AssessmentType.fromCode(assessment.docType).code
            val validLevel = MathLevel.fromCode(assessment.level).code
            val validTerm = AcademicTerm.fromCode(assessment.term).code
            val cleanDuration = assessment.durationLabel.trim().ifBlank { "1 ساعة" }.take(40)
            val computedPoints = cleanExercises.sumOf { it.points.coerceIn(1L, 20L) }.coerceIn(1L, 40L)
            val exerciseMaps = cleanExercises.map { it.toMap() }

            val col = userDocRef(uid).collection("assessments")
            val isUpdate = assessment.id.isNotBlank()
            val docRef = if (isUpdate) col.document(assessment.id) else col.document()
            path = docRef.path

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "docType" to validType,
                        "level" to validLevel,
                        "term" to validTerm,
                        "durationLabel" to cleanDuration,
                        "totalPoints" to computedPoints,
                        "exercises" to exerciseMaps,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "docType" to validType,
                        "level" to validLevel,
                        "term" to validTerm,
                        "durationLabel" to cleanDuration,
                        "totalPoints" to computedPoints,
                        "exercises" to exerciseMaps,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (assessment.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAssessment(assessmentId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assessments/$assessmentId"
        return try {
            val uid = requireUserId()
            require(assessmentId.isNotBlank()) { "معرف الموضوع غير صالح" }
            val docRef = userDocRef(uid).collection("assessments").document(assessmentId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- PEDAGOGICAL DAILY LOGS ---

    fun observePedagogicalLogs(userId: String): Flow<List<PedagogicalLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        val path = "users/$uid/pedagogical_logs"
        emitAll(
            userDocRef(uid).collection("pedagogical_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PedagogicalLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.sessionDate }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePedagogicalLog(log: PedagogicalLog): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pedagogical_logs"
        return try {
            val uid = requireUserId()
            val cleanClass = log.classGroup.trim().take(40)
            val cleanDate = log.sessionDate.trim().take(30)
            val cleanTitle = log.lessonTitle.trim().take(200)
            require(cleanClass.isNotEmpty()) { "يرجى إدخال رمز القسم (مثلاً 4م1)" }
            require(cleanDate.isNotEmpty()) { "يرجى تحديد تاريخ الحصة" }
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان الدرس أو النشاط" }

            val validLevel = MathLevel.fromCode(log.level).code
            val validActivity = LogActivityType.fromCode(log.activityType).code

            val col = userDocRef(uid).collection("pedagogical_logs")
            val isUpdate = log.id.isNotBlank()
            val docRef = if (isUpdate) col.document(log.id) else col.document()
            path = docRef.path

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "sessionDate" to cleanDate,
                        "activityType" to validActivity,
                        "lessonTitle" to cleanTitle,
                        "homeworkNote" to log.homeworkNote.trim().take(500),
                        "observation" to log.observation.trim().take(1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "sessionDate" to cleanDate,
                        "activityType" to validActivity,
                        "lessonTitle" to cleanTitle,
                        "homeworkNote" to log.homeworkNote.trim().take(500),
                        "observation" to log.observation.trim().take(1000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (log.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePedagogicalLog(logId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pedagogical_logs/$logId"
        return try {
            val uid = requireUserId()
            require(logId.isNotBlank()) { "معرف الحصة غير صالح" }
            val docRef = userDocRef(uid).collection("pedagogical_logs").document(logId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- STUDENT GRADES (دفتر التنقيط) ---

    fun observeStudentGrades(userId: String): Flow<List<StudentGrade>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        val path = "users/$uid/student_grades"
        emitAll(
            userDocRef(uid).collection("student_grades")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudentGrade::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<StudentGrade> { it.classGroup }.thenBy { it.studentName })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveStudentGrade(grade: StudentGrade): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/student_grades"
        return try {
            val uid = requireUserId()
            val cleanClass = grade.classGroup.trim().take(40)
            val cleanName = grade.studentName.trim().take(100)
            require(cleanClass.isNotEmpty()) { "يرجى إدخال رمز القسم (مثلاً 4م1)" }
            require(cleanName.isNotEmpty()) { "يرجى إدخال اسم ولقب التلميذ" }

            val validLevel = MathLevel.fromCode(grade.level).code
            val validTerm = AcademicTerm.fromCode(grade.term).code
            val safeCont = grade.continuousEval.coerceIn(0.0, 20.0)
            val safeTest = grade.testScore.coerceIn(0.0, 20.0)
            val safeExam = grade.examScore.coerceIn(0.0, 20.0)
            val cleanObs = grade.observation.trim().take(300)

            val col = userDocRef(uid).collection("student_grades")
            val isUpdate = grade.id.isNotBlank()
            val docRef = if (isUpdate) col.document(grade.id) else col.document()
            path = docRef.path

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "term" to validTerm,
                        "studentName" to cleanName,
                        "continuousEval" to safeCont,
                        "testScore" to safeTest,
                        "examScore" to safeExam,
                        "observation" to cleanObs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "term" to validTerm,
                        "studentName" to cleanName,
                        "continuousEval" to safeCont,
                        "testScore" to safeTest,
                        "examScore" to safeExam,
                        "observation" to cleanObs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (grade.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudentGrade(gradeId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/student_grades/$gradeId"
        return try {
            val uid = requireUserId()
            require(gradeId.isNotBlank()) { "معرف النقطة غير صالح" }
            val docRef = userDocRef(uid).collection("student_grades").document(gradeId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- WEEKLY TIMETABLE SLOTS (جدول التوقيت الأسبوعي) ---

    fun observeTimetableSlots(userId: String): Flow<List<TimetableSlot>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        val path = "users/$uid/timetable_slots"
        emitAll(
            userDocRef(uid).collection("timetable_slots")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TimetableSlot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<TimetableSlot> { it.dayOfWeek }.thenBy { it.startTime })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveTimetableSlot(slot: TimetableSlot): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/timetable_slots"
        return try {
            val uid = requireUserId()
            val cleanClass = slot.classGroup.trim().take(40)
            val cleanStart = slot.startTime.trim().take(15)
            val cleanEnd = slot.endTime.trim().take(15)
            require(cleanClass.isNotEmpty()) { "يرجى إدخال رمز القسم (مثلاً 4م1)" }
            require(cleanStart.isNotEmpty() && cleanEnd.isNotEmpty()) { "يرجى تحديد وقت الحصة" }

            val validDay = slot.dayOfWeek.coerceIn(0L, 4L)
            val validLevel = MathLevel.fromCode(slot.level).code
            val cleanRoom = slot.room.trim().take(40)
            val cleanNoteId = slot.linkedNoteId.trim().take(128)
            val cleanNoteTitle = slot.linkedNoteTitle.trim().take(180)

            val col = userDocRef(uid).collection("timetable_slots")
            val isUpdate = slot.id.isNotBlank()
            val docRef = if (isUpdate) col.document(slot.id) else col.document()
            path = docRef.path

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "dayOfWeek" to validDay,
                        "startTime" to cleanStart,
                        "endTime" to cleanEnd,
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "room" to cleanRoom,
                        "linkedNoteId" to cleanNoteId,
                        "linkedNoteTitle" to cleanNoteTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dayOfWeek" to validDay,
                        "startTime" to cleanStart,
                        "endTime" to cleanEnd,
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "room" to cleanRoom,
                        "linkedNoteId" to cleanNoteId,
                        "linkedNoteTitle" to cleanNoteTitle,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (slot.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTimetableSlot(slotId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/timetable_slots/$slotId"
        return try {
            val uid = requireUserId()
            require(slotId.isNotBlank()) { "معرف الحصة غير صالح" }
            val docRef = userDocRef(uid).collection("timetable_slots").document(slotId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ATTENDANCE & CLASSROOM PARTICIPATION (دفتر الغيابات والمشاركة) ---

    fun observeAttendanceRecords(userId: String): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        val path = "users/$uid/attendance_records"
        emitAll(
            userDocRef(uid).collection("attendance_records")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<AttendanceRecord> { it.classGroup }.thenBy { it.studentName })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveAttendanceRecord(record: AttendanceRecord): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attendance_records"
        return try {
            val uid = requireUserId()
            val cleanClass = record.classGroup.trim().take(40)
            val cleanName = record.studentName.trim().take(100)
            require(cleanClass.isNotEmpty()) { "يرجى إدخال رمز القسم (مثلاً 4م1)" }
            require(cleanName.isNotEmpty()) { "يرجى إدخال اسم ولقب التلميذ" }

            val validLevel = MathLevel.fromCode(record.level).code
            val validTerm = AcademicTerm.fromCode(record.term).code
            val safeAbs = record.absencesCount.coerceIn(0L, 60L)
            val safeLates = record.latesCount.coerceIn(0L, 60L)
            val safePart = record.participationPoints.coerceIn(0L, 20L)
            val safeBeh = record.behaviorScore.coerceIn(0L, 20L)
            val cleanDate = record.lastSessionDate.trim().take(30)
            val cleanNote = record.note.trim().take(300)

            val col = userDocRef(uid).collection("attendance_records")
            val isUpdate = record.id.isNotBlank()
            val docRef = if (isUpdate) col.document(record.id) else col.document()
            path = docRef.path

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "term" to validTerm,
                        "studentName" to cleanName,
                        "absencesCount" to safeAbs,
                        "latesCount" to safeLates,
                        "participationPoints" to safePart,
                        "behaviorScore" to safeBeh,
                        "lastSessionDate" to cleanDate,
                        "note" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "term" to validTerm,
                        "studentName" to cleanName,
                        "absencesCount" to safeAbs,
                        "latesCount" to safeLates,
                        "participationPoints" to safePart,
                        "behaviorScore" to safeBeh,
                        "lastSessionDate" to cleanDate,
                        "note" to cleanNote,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (record.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAttendanceRecord(recordId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attendance_records/$recordId"
        return try {
            val uid = requireUserId()
            require(recordId.isNotBlank()) { "معرف السجل غير صالح" }
            val docRef = userDocRef(uid).collection("attendance_records").document(recordId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStudentGradesBatch(grades: List<StudentGrade>): Result<Int> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/student_grades"
        return try {
            val uid = requireUserId()
            val col = userDocRef(uid).collection("student_grades")
            // Reuse legacy random-ID documents on the first import after the deterministic-ID update.
            val legacyDocs = col.get(Source.SERVER).await().documents.sortedBy { it.id }
            fun identity(classGroup: String, level: String, term: String, studentName: String): String =
                "${classGroup.trim().ifBlank { "4م1" }.take(40).lowercase(Locale.ROOT)}|" +
                    "${MathLevel.fromCode(level).code}|${AcademicTerm.fromCode(term).code}|" +
                    studentName.trim().take(100).lowercase(Locale.ROOT)
            val existingIdsByIdentity = legacyDocs.mapNotNull { document ->
                val studentName = document.getString("studentName")?.trim().orEmpty()
                if (studentName.isBlank()) null else {
                    identity(
                        document.getString("classGroup").orEmpty(),
                        document.getString("level").orEmpty(),
                        document.getString("term").orEmpty(),
                        studentName
                    ) to document.id
                }
            }.groupBy({ it.first }, { it.second })
            val prepared = linkedMapOf<String, StudentGrade>()
            val sameNameOccurrences = mutableMapOf<String, Int>()
            grades.take(120).forEach { grade ->
                val cleanName = grade.studentName.trim().take(100)
                if (cleanName.isNotEmpty()) {
                    val cleanClass = grade.classGroup.trim().ifBlank { "4م1" }.take(40)
                    val levelCode = MathLevel.fromCode(grade.level).code
                    val termCode = AcademicTerm.fromCode(grade.term).code
                    val baseIdentity = identity(cleanClass, levelCode, termCode, cleanName)
                    // Keep separate records for same-name students; reimports of the same ordered file
                    // map to the same occurrence, while existing random-ID documents are reused.
                    val occurrence = sameNameOccurrences.getOrDefault(baseIdentity, 0)
                    sameNameOccurrences[baseIdentity] = occurrence + 1
                    val stableIdentity = "$baseIdentity|$occurrence"
                    val deterministicId = java.security.MessageDigest.getInstance("SHA-256")
                        .digest(stableIdentity.toByteArray(Charsets.UTF_8))
                        .joinToString("") { byte -> "%02x".format(byte) }
                    val stableId = existingIdsByIdentity[baseIdentity]?.getOrNull(occurrence) ?: deterministicId
                    prepared[stableId] = grade.copy(
                        studentName = cleanName,
                        classGroup = cleanClass,
                        level = levelCode,
                        term = termCode
                    )
                }
            }

            var saved = 0
            prepared.entries.toList().chunked(40).forEach { chunk ->
                // Transactions read existing IDs so retries update the same document without
                // changing immutable createdAt. Each chunk is atomic; prior chunks can be safely replayed.
                db.runTransaction { transaction ->
                    // Firestore requires all transaction reads to finish before the first write.
                    val existingById = chunk.associate { (stableId, _) ->
                        stableId to transaction.get(col.document(stableId)).exists()
                    }
                    chunk.forEach { (stableId, grade) ->
                        val ref = col.document(stableId)
                        val fields = mapOf(
                            "userId" to uid,
                            "classGroup" to grade.classGroup,
                            "level" to grade.level,
                            "term" to grade.term,
                            "studentName" to grade.studentName,
                            "continuousEval" to grade.continuousEval.coerceIn(0.0, 20.0),
                            "testScore" to grade.testScore.coerceIn(0.0, 20.0),
                            "examScore" to grade.examScore.coerceIn(0.0, 20.0),
                            "observation" to grade.observation.trim().take(300),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (existingById[stableId] == true) {
                            transaction.update(ref, fields)
                        } else {
                            transaction.set(ref, fields + ("createdAt" to FieldValue.serverTimestamp()))
                        }
                    }
                    chunk.size
                }.await()
                saved += chunk.size
            }
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}

