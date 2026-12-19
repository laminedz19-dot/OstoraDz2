package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SupabaseAccountMapperTest {

    @Test
    fun `decodeProfile maps fields, arrays, and timestamps`() {
        val json = JSONObject().apply {
            put("id", "user-uuid-1")
            put("full_name", "الأستاذ محمد")
            put("wilaya", "وهران")
            put("school_name", "متوسطة الإخوة")
            put("academic_year", "2026 / 2027")
            put("taught_levels", JSONArray(listOf("1AM", "4AM")))
            put("completed_resources", JSONArray(listOf("res-1", "res-2")))
            put("tenure_checklist", JSONArray(listOf("item-1")))
            put("subscription_status", "ACTIVE")
            put("subscription_plan", "ANNUAL")
            put("activated_code", "OST-ANN-123456")
            put("activated_at", "2026-12-01T08:00:00Z")
            put("expires_at", "2027-12-01T08:00:00+00:00")
            put("trial_started_at", "2026-11-28T08:00:00Z")
            put("created_at", "2026-11-28T08:00:00Z")
            put("updated_at", JSONObject.NULL)
        }

        val profile = SupabaseAccountMapper.decodeProfile(json)
        assertEquals("user-uuid-1", profile.id)
        assertEquals("user-uuid-1", profile.userId)
        assertEquals("الأستاذ محمد", profile.fullName)
        assertEquals("وهران", profile.wilaya)
        assertEquals(listOf("1AM", "4AM"), profile.taughtLevels)
        assertEquals(listOf("res-1", "res-2"), profile.completedResources)
        assertEquals(listOf("item-1"), profile.tenureChecklist)
        assertEquals(SubscriptionStatus.ACTIVE.code, profile.subscriptionStatus)
        assertEquals(SubscriptionPlan.ANNUAL.code, profile.subscriptionPlan)
        assertNotNull(profile.activatedAt)
        assertNotNull(profile.expiresAt)
        assertNull(profile.updatedAt)
    }

    @Test
    fun `decodePaymentConfig, decodeSubscriptionRequest, and decodeActivationCode handle defaults`() {
        val paymentJson = JSONObject().apply {
            put("id", "payment_config")
            put("account_holder", "إدارة OstoraDz")
            put("ccp_account", "00112233 44")
            put("baridi_mob_rip", "00799999000112233445")
            put("support_contact", "support@ostoradz.dz")
        }
        val config = SupabaseAccountMapper.decodePaymentConfig(paymentJson)
        assertEquals("00112233 44", config.ccpAccount)

        val reqJson = JSONObject().apply {
            put("id", "req-1")
            put("user_id", "user-1")
            put("teacher_name", "أستاذة سلمى")
            put("plan_id", "TERM")
            put("amount_dzd", 1200L)
            put("payment_method", "CCP")
            put("receipt_ref", "REF-9988")
            put("payer_name", "سلمى")
            put("status", "PENDING")
        }
        val req = SupabaseAccountMapper.decodeSubscriptionRequest(reqJson)
        assertEquals(1200L, req.amountDzd)
        assertEquals("CCP", req.paymentMethod)

        val codeJson = JSONObject().apply {
            put("code", "OST-TRM-ABCDEF")
            put("plan_id", "TERM")
            put("duration_days", 120L)
            put("disabled", false)
            put("redeemed", true)
            put("redeemed_by_name", "أستاذ")
        }
        val code = SupabaseAccountMapper.decodeActivationCode(codeJson)
        assertEquals("OST-TRM-ABCDEF", code.id)
        assertFalse(code.disabled)
        assertTrue(code.redeemed)
        assertEquals(120L, code.durationDays)
    }
}
