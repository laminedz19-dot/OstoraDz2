package com.example.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OstoraRepositoryAccountTest {

    private class FakeAuthProvider(var session: AuthSessionUser?) : AuthSessionProvider {
        override fun currentUser(): AuthSessionUser? = session
    }

    private class FakeAccountDataSource : AccountDataSource {
        val profiles = linkedMapOf<String, TeacherProfile>()
        var paymentConfig = PaymentConfig(id = "payment_config")
        val requests = mutableListOf<SubscriptionRequest>()
        val codes = linkedMapOf<String, ActivationCode>()
        var nextRedeemResult: ActivationCodeRedeemResult = ActivationCodeRedeemResult(
            ok = true,
            code = "OST-ANN-ABC123",
            planCode = SubscriptionPlan.ANNUAL.code,
            durationDays = 365,
            expiresAtIso = "2027-12-18T00:00:00Z"
        )

        override suspend fun getProfile(userId: String): TeacherProfile? = profiles[userId]

        override suspend fun updateProfileHeader(
            userId: String,
            fullName: String,
            wilaya: String,
            schoolName: String,
            academicYear: String,
            taughtLevels: List<String>
        ) {
            val base = profiles[userId] ?: TeacherProfile(id = userId, userId = userId)
            profiles[userId] = base.copy(
                fullName = fullName,
                wilaya = wilaya,
                schoolName = schoolName,
                academicYear = academicYear,
                taughtLevels = taughtLevels
            )
        }

        override suspend fun updateCompletedResources(userId: String, completedResources: List<String>) {
            val base = profiles[userId] ?: TeacherProfile(id = userId, userId = userId)
            profiles[userId] = base.copy(completedResources = completedResources)
        }

        override suspend fun updateTenureChecklist(userId: String, checklist: List<String>) {
            val base = profiles[userId] ?: TeacherProfile(id = userId, userId = userId)
            profiles[userId] = base.copy(tenureChecklist = checklist)
        }

        override suspend fun getPaymentConfig(): PaymentConfig = paymentConfig

        override suspend fun savePaymentConfig(
            accountHolder: String,
            ccpAccount: String,
            baridiMobRip: String,
            supportContact: String
        ) {
            paymentConfig = paymentConfig.copy(
                accountHolder = accountHolder,
                ccpAccount = ccpAccount,
                baridiMobRip = baridiMobRip,
                supportContact = supportContact
            )
        }

        override suspend fun listMySubscriptionRequests(userId: String): List<SubscriptionRequest> =
            requests.filter { it.userId == userId }

        override suspend fun listAllSubscriptionRequests(): List<SubscriptionRequest> = requests.toList()

        override suspend fun submitSubscriptionPayment(
            planCode: String,
            methodCode: String,
            receiptRef: String,
            receiptImageBase64: String,
            payerName: String,
            note: String
        ): String {
            val id = "req-${requests.size + 1}"
            requests += SubscriptionRequest(
                id = id,
                userId = "teacher-1",
                planId = planCode,
                paymentMethod = methodCode,
                receiptRef = receiptRef,
                receiptImageBase64 = receiptImageBase64,
                payerName = payerName,
                note = note
            )
            return id
        }

        override suspend fun reviewSubscriptionRequest(requestId: String, approve: Boolean, adminNote: String) {
            val idx = requests.indexOfFirst { it.id == requestId }
            if (idx >= 0) {
                requests[idx] = requests[idx].copy(
                    status = if (approve) PaymentRequestStatus.APPROVED.code else PaymentRequestStatus.REJECTED.code,
                    adminNote = adminNote
                )
            }
        }

        override suspend fun listActivationCodes(): List<ActivationCode> = codes.values.toList()

        override suspend fun createActivationCodeBatch(
            planCode: String,
            count: Int,
            durationDays: Int,
            note: String
        ): List<String> {
            return (1..count).map { idx ->
                val c = "OST-ANN-TEST0$idx"
                codes[c] = ActivationCode(id = c, code = c, planId = planCode, durationDays = durationDays.toLong(), note = note)
                c
            }
        }

        override suspend fun toggleActivationCodeDisabled(codeId: String, disabled: Boolean) {
            codes[codeId]?.let { codes[codeId] = it.copy(disabled = disabled) }
        }

        override suspend fun adminUpdateTeacherSubscription(
            targetUid: String,
            active: Boolean,
            planCode: String,
            durationDays: Int
        ) {
            val base = profiles[targetUid] ?: TeacherProfile(id = targetUid, userId = targetUid)
            profiles[targetUid] = base.copy(
                subscriptionStatus = if (active) SubscriptionStatus.ACTIVE.code else SubscriptionStatus.FREE.code,
                subscriptionPlan = if (active) planCode else SubscriptionPlan.NONE.code
            )
        }

        override suspend fun deleteActivationCode(codeId: String) {
            codes.remove(codeId)
        }

        override suspend fun redeemActivationCode(code: String, teacherName: String): ActivationCodeRedeemResult =
            nextRedeemResult
    }

    @Test
    fun `profile validation, payment submission, and code extraction preserve rules`() = runTest {
        val auth = FakeAuthProvider(AuthSessionUser(uid = "teacher-1", email = "t@example.com", isEmailVerified = true))
        val account = FakeAccountDataSource()
        account.profiles["teacher-1"] = TeacherProfile(id = "teacher-1", userId = "teacher-1", fullName = "أستاذ الرياضيات")
        val repo = OstoraRepository(auth, account, EducationRecordsRepository(dataSource = null))

        assertFalse(repo.isCurrentUserAdmin())
        assertTrue(repo.saveProfileHeader("  ", "وهران", "متوسطة", "2026", listOf("4AM")).isFailure)

        repo.saveProfileHeader("الأستاذ أمين", "الجزائر", "متوسطة النصر", "", listOf("1AM", "INVALID", "4AM", "1AM")).getOrThrow()
        val updated = repo.observeProfile("teacher-1").first()
        assertEquals("الأستاذ أمين", updated?.fullName)
        assertEquals(listOf("1AM", "4AM"), updated?.taughtLevels)

        // Subscription validation
        assertTrue(
            repo.submitSubscriptionPayment(
                plan = SubscriptionPlan.NONE,
                method = PaymentMethod.CCP,
                receiptRef = "1234",
                payerName = "أمين",
                note = "",
                teacherName = "أمين"
            ).isFailure
        )
        assertTrue(
            repo.submitSubscriptionPayment(
                plan = SubscriptionPlan.TERM,
                method = PaymentMethod.CCP,
                receiptRef = "12",
                payerName = "أمين",
                note = "",
                teacherName = "أمين"
            ).isFailure
        )

        val reqId = repo.submitSubscriptionPayment(
            plan = SubscriptionPlan.TERM,
            method = PaymentMethod.BARIDIMOB,
            receiptRef = "  REF-2026  ",
            payerName = " أمين ",
            note = "تم التحويل",
            teacherName = "أمين"
        ).getOrThrow()
        assertEquals("req-1", reqId)
        assertEquals(1, repo.observeMySubscriptionRequests("teacher-1").first().size)

        // Activation code extraction supports Arabic-Indic numerals & bidi characters
        assertEquals(
            "OST-ANN-7049",
            repo.extractActivationCode("\u200FOST-ann-٧٠٤٩")
        )

        // Non-admin cannot execute admin actions
        assertTrue(repo.savePaymentConfig("إدارة", "123", "456", "support").isFailure)
        assertTrue(repo.createActivationCodeBatch(SubscriptionPlan.ANNUAL, 2, 365, "").isFailure)
    }

    @Test
    fun `activation code redemption maps server error codes and admin operations require verified admin`() = runTest {
        val auth = FakeAuthProvider(
            AuthSessionUser(uid = "admin-1", email = OstoraRepository.ADMIN_EMAIL, isEmailVerified = true)
        )
        val account = FakeAccountDataSource()
        val repo = OstoraRepository(auth, account, EducationRecordsRepository(dataSource = null))

        assertTrue(repo.isCurrentUserAdmin())
        val created = repo.createActivationCodeBatch(SubscriptionPlan.ANNUAL, 2, 365, "دفعة").getOrThrow()
        assertEquals(2, created.size)
        assertEquals(2, repo.observeActivationCodes().first().size)

        account.nextRedeemResult = ActivationCodeRedeemResult(ok = false, error = "CODE_USED")
        val usedErr = repo.redeemActivationCode("OST-ANN-ABC123", "المشرف")
        assertTrue(usedErr.isFailure)
        assertTrue(usedErr.exceptionOrNull()?.message?.contains("مسبقاً") == true)

        account.nextRedeemResult = ActivationCodeRedeemResult(ok = false, error = "TOO_MANY_ATTEMPTS")
        val throttleErr = repo.redeemActivationCode("OST-ANN-ABC123", "المشرف")
        assertTrue(throttleErr.exceptionOrNull()?.message?.contains("الحد الأقصى") == true)

        account.nextRedeemResult = ActivationCodeRedeemResult(
            ok = true,
            code = "OST-ANN-ABC123",
            planCode = SubscriptionPlan.ANNUAL.code,
            durationDays = 365,
            expiresAtIso = "2027-12-18T00:00:00Z"
        )
        val receipt = repo.redeemActivationCode("OST-ANN-ABC123", "المشرف").getOrThrow()
        assertEquals(SubscriptionPlan.ANNUAL, receipt.plan)
        assertEquals(365, receipt.durationDays)
    }
}
