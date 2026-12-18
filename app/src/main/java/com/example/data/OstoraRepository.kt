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
    private val academicStore: SupabaseAcademicStore? = null,
    private val profileStore: SupabaseProfileStore? = null,
    private val paymentStore: SupabasePaymentConfigStore? = null,
    private val subscriptionStore: SupabaseSubscriptionRequestStore? = null
) {
    constructor(
        context: Context,
        academicStore: SupabaseAcademicStore? = null,
        profileStore: SupabaseProfileStore? = null,
        paymentStore: SupabasePaymentConfigStore? = null,
        subscriptionStore: SupabaseSubscriptionRequestStore? = null
    ) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        academicStore = academicStore,
        profileStore = profileStore,
        paymentStore = paymentStore,
        subscriptionStore = subscriptionStore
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
        profileStore?.let { store ->
            emitAll(store.observe(uid))
            return@flow
        }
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
            profileStore?.let { store ->
                requireNotNull(store.get(uid)) { "Supabase profile has not been initialized" }
                return Result.success(Unit)
            }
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

            profileStore?.let { store ->
                store.saveHeader(uid, cleanName, cleanWilaya, cleanSchool, cleanYear, cleanLevels)
                return Result.success(Unit)
            }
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
            profileStore?.let { store ->
                store.updateCompletedResources(uid, safeList)
                return Result.success(Unit)
            }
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
            profileStore?.let { store ->
                store.updateTenureChecklist(uid, safeList)
                return Result.success(Unit)
            }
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
        paymentStore?.let { store ->
            emitAll(store.observe())
            return@flow
        }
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
        subscriptionStore?.let { store ->
            emitAll(store.observeMine(uid))
            return@flow
        }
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
        subscriptionStore?.let { store ->
            emitAll(store.observeAll())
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

            paymentStore?.let { store ->
                store.save(cleanHolder, ccpAccount.trim().take(60), baridiMobRip.trim().take(60),
                    supportContact.trim().take(160))
                return Result.success(Unit)
            }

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

    // --- LESSON NOTES ---

    fun observeLessonNotes(userId: String): Flow<List<LessonNote>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        academicStore?.let { store ->
            emitAll(store.observe(uid, "lesson_notes", LessonNote::class.java).map { it.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L } })
            return@flow
        }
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

            academicStore?.let { store ->
                val fields = if (isUpdate) mapOf(
                        "level" to validLevel,
                        "term" to validTerm,
                        "domain" to cleanDomain,
                        "sequenceTitle" to cleanSequence,
                        "resourceTitle" to cleanResource,
                        "noteNumber" to note.noteNumber.trim().take(24),
                        "templateStyle" to validStyle,
                        "durationMinutes" to validDuration,
                        "targetCompetency" to note.targetCompetency.trim().take(500),
                        "warmUpStage" to note.warmUpStage.trim().take(2000),
                        "warmUpEval" to note.warmUpEval.trim().take(1200),
                        "discoveryStage" to note.discoveryStage.trim().take(4000),
                        "discoveryEval" to note.discoveryEval.trim().take(1500),
                        "summaryStage" to note.summaryStage.trim().take(4000),
                        "summaryEval" to note.summaryEval.trim().take(1500),
                        "applicationStage" to note.applicationStage.trim().take(4000),
                        "applicationEval" to note.applicationEval.trim().take(1500),
                        "expectedDifficulties" to note.expectedDifficulties.trim().take(2000),
                        "teachingTools" to note.teachingTools.trim().take(1000),
                        "pedagogicalNotes" to note.pedagogicalNotes.trim().take(1500),
                        "updatedAt" to null
                    ) else mapOf(
                        "userId" to uid,
                        "level" to validLevel,
                        "term" to validTerm,
                        "domain" to cleanDomain,
                        "sequenceTitle" to cleanSequence,
                        "resourceTitle" to cleanResource,
                        "noteNumber" to note.noteNumber.trim().take(24),
                        "templateStyle" to validStyle,
                        "durationMinutes" to validDuration,
                        "targetCompetency" to note.targetCompetency.trim().take(500),
                        "warmUpStage" to note.warmUpStage.trim().take(2000),
                        "warmUpEval" to note.warmUpEval.trim().take(1200),
                        "discoveryStage" to note.discoveryStage.trim().take(4000),
                        "discoveryEval" to note.discoveryEval.trim().take(1500),
                        "summaryStage" to note.summaryStage.trim().take(4000),
                        "summaryEval" to note.summaryEval.trim().take(1500),
                        "applicationStage" to note.applicationStage.trim().take(4000),
                        "applicationEval" to note.applicationEval.trim().take(1500),
                        "expectedDifficulties" to note.expectedDifficulties.trim().take(2000),
                        "teachingTools" to note.teachingTools.trim().take(1000),
                        "pedagogicalNotes" to note.pedagogicalNotes.trim().take(1500),
                        "createdAt" to null,
                        "updatedAt" to null
                    )
                store.save(uid, "lesson_notes", docRef.id,
                    fields.filterKeys { it != "createdAt" && it != "updatedAt" }, isUpdate)
                return Result.success(docRef.id)
            }

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "level" to validLevel,
                        "term" to validTerm,
                        "domain" to cleanDomain,
                        "sequenceTitle" to cleanSequence,
                        "resourceTitle" to cleanResource,
                        "noteNumber" to note.noteNumber.trim().take(24),
                        "templateStyle" to validStyle,
                        "durationMinutes" to validDuration,
                        "targetCompetency" to note.targetCompetency.trim().take(500),
                        "warmUpStage" to note.warmUpStage.trim().take(2000),
                        "warmUpEval" to note.warmUpEval.trim().take(1200),
                        "discoveryStage" to note.discoveryStage.trim().take(4000),
                        "discoveryEval" to note.discoveryEval.trim().take(1500),
                        "summaryStage" to note.summaryStage.trim().take(4000),
                        "summaryEval" to note.summaryEval.trim().take(1500),
                        "applicationStage" to note.applicationStage.trim().take(4000),
                        "applicationEval" to note.applicationEval.trim().take(1500),
                        "expectedDifficulties" to note.expectedDifficulties.trim().take(2000),
                        "teachingTools" to note.teachingTools.trim().take(1000),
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
                        "noteNumber" to note.noteNumber.trim().take(24),
                        "templateStyle" to validStyle,
                        "durationMinutes" to validDuration,
                        "targetCompetency" to note.targetCompetency.trim().take(500),
                        "warmUpStage" to note.warmUpStage.trim().take(2000),
                        "warmUpEval" to note.warmUpEval.trim().take(1200),
                        "discoveryStage" to note.discoveryStage.trim().take(4000),
                        "discoveryEval" to note.discoveryEval.trim().take(1500),
                        "summaryStage" to note.summaryStage.trim().take(4000),
                        "summaryEval" to note.summaryEval.trim().take(1500),
                        "applicationStage" to note.applicationStage.trim().take(4000),
                        "applicationEval" to note.applicationEval.trim().take(1500),
                        "expectedDifficulties" to note.expectedDifficulties.trim().take(2000),
                        "teachingTools" to note.teachingTools.trim().take(1000),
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
            academicStore?.let { store ->
                store.delete(uid, "lesson_notes", noteId)
                return Result.success(Unit)
            }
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
        academicStore?.let { store ->
            emitAll(store.observe(uid, "assessments", AssessmentDoc::class.java).map { it.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L } })
            return@flow
        }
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

            academicStore?.let { store ->
                val fields = if (isUpdate) mapOf(
                        "title" to cleanTitle,
                        "docType" to validType,
                        "level" to validLevel,
                        "term" to validTerm,
                        "durationLabel" to cleanDuration,
                        "totalPoints" to computedPoints,
                        "exercises" to exerciseMaps,
                        "updatedAt" to null
                    ) else mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "docType" to validType,
                        "level" to validLevel,
                        "term" to validTerm,
                        "durationLabel" to cleanDuration,
                        "totalPoints" to computedPoints,
                        "exercises" to exerciseMaps,
                        "createdAt" to null,
                        "updatedAt" to null
                    )
                store.save(uid, "assessments", docRef.id,
                    fields.filterKeys { it != "createdAt" && it != "updatedAt" }, isUpdate)
                return Result.success(docRef.id)
            }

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
            academicStore?.let { store ->
                store.delete(uid, "assessments", assessmentId)
                return Result.success(Unit)
            }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOM EXERCISES (بنك التمارين المخصصة لكل مستوى) ---

    fun observeCustomExercises(userId: String): Flow<List<CustomExercise>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session UID mismatch" }
        academicStore?.let { store ->
            emitAll(store.observe(uid, "custom_exercises", CustomExercise::class.java).map { it.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L } })
            return@flow
        }
        val path = "users/$uid/custom_exercises"
        emitAll(
            userDocRef(uid).collection("custom_exercises")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomExercise::class.java,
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

    suspend fun saveCustomExercise(exercise: CustomExercise): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/custom_exercises"
        return try {
            val uid = requireUserId()
            val cleanTitle = exercise.title.trim().take(120)
            val cleanStatement = exercise.statement.trim().take(4000)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان التمرين" }
            require(cleanStatement.isNotEmpty()) { "يرجى إدخال نص التمرين" }

            val validLevel = MathLevel.fromCode(exercise.level).code
            val validTerm = AcademicTerm.fromCode(exercise.term).code
            val cleanDomain = exercise.domain.trim().ifBlank { "أنشطة عددية" }.take(80)
            val validDifficulty = ExerciseDifficulty.fromCode(exercise.difficulty).code
            val validPoints = exercise.points.coerceIn(1L, 20L)
            val cleanSolution = exercise.solution.trim().take(4000)

            val col = userDocRef(uid).collection("custom_exercises")
            val isUpdate = exercise.id.isNotBlank()
            val docRef = if (isUpdate) col.document(exercise.id) else col.document()
            path = docRef.path

            academicStore?.let { store ->
                val fields = if (isUpdate) mapOf(
                        "level" to validLevel,
                        "term" to validTerm,
                        "domain" to cleanDomain,
                        "difficulty" to validDifficulty,
                        "title" to cleanTitle,
                        "points" to validPoints,
                        "statement" to cleanStatement,
                        "solution" to cleanSolution,
                        "updatedAt" to null
                    ) else mapOf(
                        "userId" to uid,
                        "level" to validLevel,
                        "term" to validTerm,
                        "domain" to cleanDomain,
                        "difficulty" to validDifficulty,
                        "title" to cleanTitle,
                        "points" to validPoints,
                        "statement" to cleanStatement,
                        "solution" to cleanSolution,
                        "createdAt" to null,
                        "updatedAt" to null
                    )
                store.save(uid, "custom_exercises", docRef.id,
                    fields.filterKeys { it != "createdAt" && it != "updatedAt" }, isUpdate)
                return Result.success(docRef.id)
            }

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "level" to validLevel,
                        "term" to validTerm,
                        "domain" to cleanDomain,
                        "difficulty" to validDifficulty,
                        "title" to cleanTitle,
                        "points" to validPoints,
                        "statement" to cleanStatement,
                        "solution" to cleanSolution,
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
                        "difficulty" to validDifficulty,
                        "title" to cleanTitle,
                        "points" to validPoints,
                        "statement" to cleanStatement,
                        "solution" to cleanSolution,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (exercise.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomExercise(exerciseId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/custom_exercises/$exerciseId"
        return try {
            val uid = requireUserId()
            require(exerciseId.isNotBlank()) { "معرف التمرين غير صالح" }
            val docRef = userDocRef(uid).collection("custom_exercises").document(exerciseId)
            path = docRef.path
            academicStore?.let { store ->
                store.delete(uid, "custom_exercises", exerciseId)
                return Result.success(Unit)
            }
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
        academicStore?.let { store ->
            emitAll(store.observe(uid, "pedagogical_logs", PedagogicalLog::class.java).map { it.sortedByDescending { it.sessionDate } })
            return@flow
        }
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

            academicStore?.let { store ->
                val fields = if (isUpdate) mapOf(
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "sessionDate" to cleanDate,
                        "activityType" to validActivity,
                        "lessonTitle" to cleanTitle,
                        "homeworkNote" to log.homeworkNote.trim().take(500),
                        "observation" to log.observation.trim().take(1000),
                        "updatedAt" to null
                    ) else mapOf(
                        "userId" to uid,
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "sessionDate" to cleanDate,
                        "activityType" to validActivity,
                        "lessonTitle" to cleanTitle,
                        "homeworkNote" to log.homeworkNote.trim().take(500),
                        "observation" to log.observation.trim().take(1000),
                        "createdAt" to null,
                        "updatedAt" to null
                    )
                store.save(uid, "pedagogical_logs", docRef.id,
                    fields.filterKeys { it != "createdAt" && it != "updatedAt" }, isUpdate)
                return Result.success(docRef.id)
            }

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
            academicStore?.let { store ->
                store.delete(uid, "pedagogical_logs", logId)
                return Result.success(Unit)
            }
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
        academicStore?.let { store ->
            emitAll(store.observe(uid, "student_grades", StudentGrade::class.java).map { it.sortedWith(compareBy<StudentGrade> { it.classGroup }.thenBy { it.studentName }) })
            return@flow
        }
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

            academicStore?.let { store ->
                val fields = if (isUpdate) mapOf(
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "term" to validTerm,
                        "studentName" to cleanName,
                        "continuousEval" to safeCont,
                        "testScore" to safeTest,
                        "examScore" to safeExam,
                        "observation" to cleanObs,
                        "updatedAt" to null
                    ) else mapOf(
                        "userId" to uid,
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "term" to validTerm,
                        "studentName" to cleanName,
                        "continuousEval" to safeCont,
                        "testScore" to safeTest,
                        "examScore" to safeExam,
                        "observation" to cleanObs,
                        "createdAt" to null,
                        "updatedAt" to null
                    )
                store.save(uid, "student_grades", docRef.id,
                    fields.filterKeys { it != "createdAt" && it != "updatedAt" }, isUpdate)
                return Result.success(docRef.id)
            }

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
            academicStore?.let { store ->
                store.delete(uid, "student_grades", gradeId)
                return Result.success(Unit)
            }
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
        academicStore?.let { store ->
            emitAll(store.observe(uid, "timetable_slots", TimetableSlot::class.java).map { it.sortedWith(compareBy<TimetableSlot> { it.dayOfWeek }.thenBy { it.startTime }) })
            return@flow
        }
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

            academicStore?.let { store ->
                val fields = if (isUpdate) mapOf(
                        "dayOfWeek" to validDay,
                        "startTime" to cleanStart,
                        "endTime" to cleanEnd,
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "room" to cleanRoom,
                        "linkedNoteId" to cleanNoteId,
                        "linkedNoteTitle" to cleanNoteTitle,
                        "updatedAt" to null
                    ) else mapOf(
                        "userId" to uid,
                        "dayOfWeek" to validDay,
                        "startTime" to cleanStart,
                        "endTime" to cleanEnd,
                        "classGroup" to cleanClass,
                        "level" to validLevel,
                        "room" to cleanRoom,
                        "linkedNoteId" to cleanNoteId,
                        "linkedNoteTitle" to cleanNoteTitle,
                        "createdAt" to null,
                        "updatedAt" to null
                    )
                store.save(uid, "timetable_slots", docRef.id,
                    fields.filterKeys { it != "createdAt" && it != "updatedAt" }, isUpdate)
                return Result.success(docRef.id)
            }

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
            academicStore?.let { store ->
                store.delete(uid, "timetable_slots", slotId)
                return Result.success(Unit)
            }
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
        academicStore?.let { store ->
            emitAll(store.observe(uid, "attendance_records", AttendanceRecord::class.java).map { it.sortedWith(compareBy<AttendanceRecord> { it.classGroup }.thenBy { it.studentName }) })
            return@flow
        }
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

            academicStore?.let { store ->
                val fields = if (isUpdate) mapOf(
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
                        "updatedAt" to null
                    ) else mapOf(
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
                        "createdAt" to null,
                        "updatedAt" to null
                    )
                store.save(uid, "attendance_records", docRef.id,
                    fields.filterKeys { it != "createdAt" && it != "updatedAt" }, isUpdate)
                return Result.success(docRef.id)
            }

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
            academicStore?.let { store ->
                store.delete(uid, "attendance_records", recordId)
                return Result.success(Unit)
            }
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
            if (academicStore != null) {
                var count = 0
                grades.filter { it.studentName.isNotBlank() }.forEach { grade ->
                    saveStudentGrade(grade.copy(classGroup = grade.classGroup.trim().ifBlank { "4م1" }))
                        .getOrThrow()
                    count++
                }
                return Result.success(count)
            }
            val col = userDocRef(uid).collection("student_grades")
            var saved = 0
            grades.chunked(40).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { g ->
                    val cleanName = g.studentName.trim().take(100)
                    val cleanClass = g.classGroup.trim().ifBlank { "4م1" }.take(40)
                    if (cleanName.isNotEmpty()) {
                        if (g.id.isNotBlank()) {
                            val ref = col.document(g.id)
                            batch.update(
                                ref,
                                mapOf(
                                    "classGroup" to cleanClass,
                                    "level" to MathLevel.fromCode(g.level).code,
                                    "term" to AcademicTerm.fromCode(g.term).code,
                                    "studentName" to cleanName,
                                    "continuousEval" to g.continuousEval.coerceIn(0.0, 20.0),
                                    "testScore" to g.testScore.coerceIn(0.0, 20.0),
                                    "examScore" to g.examScore.coerceIn(0.0, 20.0),
                                    "observation" to g.observation.trim().take(300),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            val ref = col.document()
                            batch.set(
                                ref,
                                mapOf(
                                    "userId" to uid,
                                    "classGroup" to cleanClass,
                                    "level" to MathLevel.fromCode(g.level).code,
                                    "term" to AcademicTerm.fromCode(g.term).code,
                                    "studentName" to cleanName,
                                    "continuousEval" to g.continuousEval.coerceIn(0.0, 20.0),
                                    "testScore" to g.testScore.coerceIn(0.0, 20.0),
                                    "examScore" to g.examScore.coerceIn(0.0, 20.0),
                                    "observation" to g.observation.trim().take(300),
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        saved += 1
                    }
                }
                batch.commit().await()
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


