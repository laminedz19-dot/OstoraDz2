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
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OstoraRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val educationRecords: EducationRecordsRepository = EducationRecordsRepository(
        SupabaseClientProvider.createOrNull()?.let(::SupabaseEducationRecords)
    )
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val ADMIN_EMAIL = "laminedz.19@gmail.com"
    }

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email?.trim().equals(ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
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
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("المستخدم غير مسجل الدخول."))
        val path = "users/$uid"
        return try {
            val docRef = userDocRef(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = defaultDisplayName.trim().ifBlank { "أستاذ الرياضيات" }.take(100)
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "wilaya" to "الجزائر وسط",
                    "schoolName" to "متوسطة نموذجية",
                    "academicYear" to "2026 / 2027",
                    "taughtLevels" to listOf("1AM", "2AM", "3AM", "4AM"),
                    "completedResources" to emptyList<String>(),
                    "tenureChecklist" to emptyList<String>(),
                    "subscriptionStatus" to SubscriptionStatus.TRIAL.code,
                    "subscriptionPlan" to SubscriptionPlan.NONE.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else if (!isCurrentUserAdmin()) {
                val currentStatus = snap.getString("subscriptionStatus").orEmpty()
                val currentPlan = snap.getString("subscriptionPlan").orEmpty()
                val hasTrialStartedAt = snap.getTimestamp("trialStartedAt") != null
                if (currentStatus == SubscriptionStatus.FREE.code &&
                    currentPlan == SubscriptionPlan.NONE.code &&
                    !hasTrialStartedAt
                ) {
                    docRef.update(
                        mapOf(
                            "subscriptionStatus" to SubscriptionStatus.TRIAL.code,
                            "subscriptionPlan" to SubscriptionPlan.NONE.code,
                            "trialStartedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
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

    suspend fun updateCompletedResources(completedResources: List<String>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = userDocRef(uid)
            path = docRef.path
            val safeList = completedResources.distinct().take(200)
            docRef.update(
                mapOf(
                    "completedResources" to safeList,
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

    suspend fun updateTenureChecklist(checklist: List<String>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = userDocRef(uid)
            path = docRef.path
            val safeList = checklist.distinct().take(30)
            docRef.update(
                mapOf(
                    "tenureChecklist" to safeList,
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
        teacherName: String,
        receiptImageBase64: String = ""
    ): Result<String> {
        var path = "subscription_requests"
        return try {
            val uid = requireUserId()
            require(plan in SubscriptionPlan.paidPlans) { "يرجى اختيار باقة اشتراك صالحة" }
            val cleanRef = receiptRef.trim().take(60)
            val cleanPayer = payerName.trim().take(100)
            require(cleanRef.length >= 4) { "يرجى إدخال رقم الوصل أو المرجع (4 أحرف على الأقل)" }
            require(cleanPayer.length >= 2) { "يرجى إدخال اسم صاحب التحويل" }

            val cleanTeacherName = teacherName.trim().ifBlank { cleanPayer }.take(100)
            val cleanEmail = auth.currentUser?.email.orEmpty().take(160)
            val cleanNote = note.trim().take(400)
            val cleanReceiptImg = receiptImageBase64.trim().takeIf { it.isNotEmpty() && it.length <= 150_000 }

            val docRef = db.collection("subscription_requests").document()
            path = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "teacherName" to cleanTeacherName,
                "teacherEmail" to cleanEmail,
                "planId" to plan.code,
                "amountDzd" to plan.priceDzd,
                "paymentMethod" to method.code,
                "receiptRef" to cleanRef,
                "payerName" to cleanPayer,
                "note" to cleanNote,
                "status" to PaymentRequestStatus.PENDING.code,
                "adminNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanReceiptImg != null) {
                payload["receiptImageBase64"] = cleanReceiptImg
            }
            docRef.set(payload).await()

            // Mark teacher profile as PENDING review (never ACTIVE from client)
            val profileRef = userDocRef(uid)
            val profileSnap = profileRef.get().await()
            if (profileSnap.exists()) {
                val currentStatus = profileSnap.getString("subscriptionStatus") ?: SubscriptionStatus.FREE.code
                if (currentStatus != SubscriptionStatus.ACTIVE.code) {
                    profileRef.update(
                        mapOf(
                            "subscriptionStatus" to SubscriptionStatus.PENDING.code,
                            "subscriptionPlan" to plan.code,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun savePaymentConfig(
        accountHolder: String,
        ccpAccount: String,
        baridiMobRip: String,
        supportContact: String
    ): Result<Unit> {
        val path = "app_settings/payment_config"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            val cleanHolder = accountHolder.trim().take(120)
            require(cleanHolder.isNotEmpty()) { "يرجى إدخال اسم صاحب الحساب" }

            db.collection("app_settings").document("payment_config")
                .set(
                    mapOf(
                        "accountHolder" to cleanHolder,
                        "ccpAccount" to ccpAccount.trim().take(60),
                        "baridiMobRip" to baridiMobRip.trim().take(60),
                        "supportContact" to supportContact.trim().take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewSubscriptionRequest(
        request: SubscriptionRequest,
        approve: Boolean,
        adminNote: String
    ): Result<Unit> {
        val path = "subscription_requests/${request.id}"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            require(request.id.isNotBlank() && request.userId.isNotBlank()) { "بيانات الطلب غير مكتملة" }

            val newReqStatus = if (approve) PaymentRequestStatus.APPROVED.code else PaymentRequestStatus.REJECTED.code
            val cleanAdminNote = adminNote.trim().take(300)

            db.collection("subscription_requests").document(request.id)
                .update(
                    mapOf(
                        "status" to newReqStatus,
                        "adminNote" to cleanAdminNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            val targetProfileRef = userDocRef(request.userId)
            val targetSnap = targetProfileRef.get().await()
            if (targetSnap.exists()) {
                val plan = SubscriptionPlan.fromCode(request.planId)
                val updates = mutableMapOf<String, Any>(
                    "subscriptionStatus" to if (approve) SubscriptionStatus.ACTIVE.code else SubscriptionStatus.FREE.code,
                    "subscriptionPlan" to if (approve) request.planId else SubscriptionPlan.NONE.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (approve) {
                    updates["activatedAt"] = FieldValue.serverTimestamp()
                    if (plan.durationDays > 0) {
                        val expDate = java.util.Date(System.currentTimeMillis() + plan.durationDays * 86_400_000L)
                        updates["expiresAt"] = com.google.firebase.Timestamp(expDate)
                    } else {
                        updates["expiresAt"] = FieldValue.delete()
                    }
                } else {
                    updates["expiresAt"] = FieldValue.delete()
                }
                targetProfileRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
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

    suspend fun createActivationCodeBatch(
        plan: SubscriptionPlan,
        count: Int,
        durationDays: Int,
        note: String
    ): Result<List<String>> {
        var path = "activation_codes"
        return try {
            val uid = requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            require(plan in SubscriptionPlan.paidPlans) { "يرجى اختيار باقة صالحة" }
            val safeCount = count.coerceIn(1, 20)
            val safeDuration = durationDays.coerceIn(0, 3650)

            val prefix = when (plan) {
                SubscriptionPlan.TERM -> "OST-TRM"
                SubscriptionPlan.ANNUAL -> "OST-ANN"
                SubscriptionPlan.TENURE_PRO -> "OST-TNR"
                else -> "OST-PRO"
            }
            val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val rng = java.security.SecureRandom()
            val cleanNote = note.trim().take(200)
            val generatedCodes = LinkedHashSet<String>(safeCount)
            while (generatedCodes.size < safeCount) {
                val suffix = (1..6).map { alphabet[rng.nextInt(alphabet.length)] }.joinToString("")
                generatedCodes += "$prefix-$suffix"
            }

            val batch = db.batch()
            val codeList = generatedCodes.toList()
            codeList.forEach { code ->
                val docRef = db.collection("activation_codes").document(code)
                path = docRef.path
                batch.set(
                    docRef,
                    mapOf(
                        "code" to code,
                        "planId" to plan.code,
                        "durationDays" to safeDuration.toLong(),
                        "disabled" to false,
                        "redeemed" to false,
                        "redeemedByUid" to "",
                        "redeemedByName" to "",
                        "redeemedByEmail" to "",
                        "note" to cleanNote,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(codeList)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleActivationCodeDisabled(codeId: String, disabled: Boolean): Result<Unit> {
        val path = "activation_codes/$codeId"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            require(codeId.isNotBlank()) { "رمز غير صالح" }
            db.collection("activation_codes").document(codeId)
                .update(
                    mapOf(
                        "disabled" to disabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateTeacherSubscription(
        targetUid: String,
        active: Boolean,
        plan: SubscriptionPlan,
        durationDays: Int
    ): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            require(targetUid.isNotBlank()) { "معرّف الأستاذ غير صالح" }

            val targetRef = userDocRef(targetUid)
            val snap = targetRef.get().await()
            require(snap.exists()) { "ملف الأستاذ غير موجود في قاعدة البيانات" }

            val safeDuration = durationDays.coerceIn(0, 3650)
            val updates = mutableMapOf<String, Any>(
                "subscriptionStatus" to if (active) SubscriptionStatus.ACTIVE.code else SubscriptionStatus.FREE.code,
                "subscriptionPlan" to if (active) plan.code else SubscriptionPlan.NONE.code,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (active) {
                updates["activatedAt"] = FieldValue.serverTimestamp()
                if (safeDuration > 0) {
                    val expDate = java.util.Date(System.currentTimeMillis() + safeDuration * 86_400_000L)
                    updates["expiresAt"] = com.google.firebase.Timestamp(expDate)
                } else {
                    updates["expiresAt"] = FieldValue.delete()
                }
            } else {
                updates["expiresAt"] = FieldValue.delete()
            }
            targetRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteActivationCode(codeId: String): Result<Unit> {
        val path = "activation_codes/$codeId"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "هذه العملية مخصصة للمشرف فقط" }
            require(codeId.isNotBlank()) { "رمز غير صالح" }
            db.collection("activation_codes").document(codeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun redeemActivationCode(
        rawCode: String,
        teacherName: String
    ): Result<ActivationReceipt> {
        val normalized = extractActivationCode(rawCode)
        val path = "activation_codes/${normalized.ifBlank { "empty" }}"
        return try {
            val uid = requireUserId()
            require(normalized.matches(Regex("^[A-Z0-9_\\-]{6,32}$"))) {
                "صيغة رمز التفعيل غير صالحة (مثلاً: OST-ANN-7K4M9P)"
            }

            val codeRef = db.collection("activation_codes").document(normalized)
            val snap = codeRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("رمز التفعيل غير صحيح. تأكد من كتابته بدقة أو تواصَل مع الإدارة."))
            }
            if (snap.getBoolean("disabled") == true) {
                return Result.failure(IllegalStateException("عذراً، هذا الرمز موقوف حالياً من طرف الإدارة."))
            }
            if (snap.getBoolean("redeemed") == true) {
                return Result.failure(IllegalStateException("عذراً، هذا الرمز تم استخدامه مسبقاً."))
            }

            val planId = snap.getString("planId") ?: SubscriptionPlan.ANNUAL.code
            val plan = SubscriptionPlan.fromCode(planId)
            require(plan in SubscriptionPlan.paidPlans) { "بيانات الباقة المرتبطة بالرمز غير صالحة." }

            val rawDuration = snap.getLong("durationDays")
            val durationDays = (rawDuration ?: plan.durationDays.toLong()).toInt().coerceIn(0, 3650)

            val cleanName = teacherName.trim().ifBlank { "أستاذ الرياضيات" }.take(100)
            val cleanEmail = auth.currentUser?.email.orEmpty().take(160)
            val profileRef = userDocRef(uid)

            // Ensure profile exists before atomic update
            if (!profileRef.get().await().exists()) {
                ensureProfileInitialized(cleanName).getOrThrow()
            }

            val expiresAtMillis = if (durationDays > 0) {
                System.currentTimeMillis() + durationDays * 86_400_000L
            } else {
                null
            }

            // Atomic WriteBatch verified by Firestore get() & getAfter() zero-trust rules
            val batch = db.batch()
            batch.update(
                codeRef,
                mapOf(
                    "redeemed" to true,
                    "redeemedByUid" to uid,
                    "redeemedByName" to cleanName,
                    "redeemedByEmail" to cleanEmail,
                    "redeemedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val profileUpdates = mutableMapOf<String, Any>(
                "subscriptionStatus" to SubscriptionStatus.ACTIVE.code,
                "subscriptionPlan" to plan.code,
                "activatedCode" to normalized,
                "activatedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (expiresAtMillis != null) {
                profileUpdates["expiresAt"] = com.google.firebase.Timestamp(java.util.Date(expiresAtMillis))
            } else {
                profileUpdates["expiresAt"] = FieldValue.delete()
            }
            batch.update(profileRef, profileUpdates)
            batch.commit().await()
            Result.success(
                ActivationReceipt(
                    code = normalized,
                    plan = plan,
                    durationDays = durationDays,
                    expiresAtMillis = expiresAtMillis
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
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
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول أولاً."))
        return block(uid)
    }

    suspend fun refreshEducationRecords(userId: String) {
        val uid = auth.currentUser?.uid ?: return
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


