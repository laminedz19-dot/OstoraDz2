package com.example.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONArray
import org.json.JSONObject

/** Account, profile, payment, subscription, and activation code operations. */
interface AccountDataSource {
    suspend fun getProfile(userId: String): TeacherProfile?
    suspend fun updateProfileHeader(
        userId: String,
        fullName: String,
        wilaya: String,
        schoolName: String,
        academicYear: String,
        taughtLevels: List<String>
    )
    suspend fun updateCompletedResources(userId: String, completedResources: List<String>)
    suspend fun updateTenureChecklist(userId: String, checklist: List<String>)

    suspend fun getPaymentConfig(): PaymentConfig
    suspend fun savePaymentConfig(
        accountHolder: String,
        ccpAccount: String,
        baridiMobRip: String,
        supportContact: String
    )

    suspend fun listMySubscriptionRequests(userId: String): List<SubscriptionRequest>
    suspend fun listAllSubscriptionRequests(): List<SubscriptionRequest>
    suspend fun submitSubscriptionPayment(
        planCode: String,
        methodCode: String,
        receiptRef: String,
        receiptImageBase64: String,
        payerName: String,
        note: String
    ): String
    suspend fun reviewSubscriptionRequest(
        requestId: String,
        approve: Boolean,
        adminNote: String
    )

    suspend fun listActivationCodes(): List<ActivationCode>
    suspend fun createActivationCodeBatch(
        planCode: String,
        count: Int,
        durationDays: Int,
        note: String
    ): List<String>
    suspend fun toggleActivationCodeDisabled(codeId: String, disabled: Boolean)
    suspend fun adminUpdateTeacherSubscription(
        targetUid: String,
        active: Boolean,
        planCode: String,
        durationDays: Int
    )
    suspend fun deleteActivationCode(codeId: String)
    suspend fun redeemActivationCode(
        code: String,
        teacherName: String
    ): ActivationCodeRedeemResult
}

data class ActivationCodeRedeemResult(
    val ok: Boolean,
    val error: String = "",
    val code: String = "",
    val planCode: String = "",
    val durationDays: Int = 0,
    val expiresAtIso: String? = null
)

class SupabaseAccountDataSource(private val client: SupabaseClient) : AccountDataSource {
    override suspend fun getProfile(userId: String): TeacherProfile? {
        val result = client.from("profiles").select {
            filter { eq("id", userId) }
        }
        val rows = JSONArray(result.data)
        if (rows.length() == 0) return null
        return SupabaseAccountMapper.decodeProfile(rows.getJSONObject(0))
    }

    override suspend fun updateProfileHeader(
        userId: String,
        fullName: String,
        wilaya: String,
        schoolName: String,
        academicYear: String,
        taughtLevels: List<String>
    ) {
        val payload = buildJsonObject {
            put("full_name", fullName)
            put("wilaya", wilaya)
            put("school_name", schoolName)
            put("academic_year", academicYear)
            put("taught_levels", JsonArray(taughtLevels.map(::JsonPrimitive)))
        }
        client.from("profiles").update(payload) {
            filter { eq("id", userId) }
        }
    }

    override suspend fun updateCompletedResources(userId: String, completedResources: List<String>) {
        val payload = buildJsonObject {
            put("completed_resources", JsonArray(completedResources.map(::JsonPrimitive)))
        }
        client.from("profiles").update(payload) {
            filter { eq("id", userId) }
        }
    }

    override suspend fun updateTenureChecklist(userId: String, checklist: List<String>) {
        val payload = buildJsonObject {
            put("tenure_checklist", JsonArray(checklist.map(::JsonPrimitive)))
        }
        client.from("profiles").update(payload) {
            filter { eq("id", userId) }
        }
    }

    override suspend fun getPaymentConfig(): PaymentConfig {
        val result = client.from("payment_config").select {
            filter { eq("id", "payment_config") }
        }
        val rows = JSONArray(result.data)
        return if (rows.length() > 0) {
            SupabaseAccountMapper.decodePaymentConfig(rows.getJSONObject(0))
        } else {
            PaymentConfig()
        }
    }

    override suspend fun savePaymentConfig(
        accountHolder: String,
        ccpAccount: String,
        baridiMobRip: String,
        supportContact: String
    ) {
        val payload = buildJsonObject {
            put("account_holder", accountHolder)
            put("ccp_account", ccpAccount)
            put("baridi_mob_rip", baridiMobRip)
            put("support_contact", supportContact)
        }
        client.from("payment_config").update(payload) {
            filter { eq("id", "payment_config") }
        }
    }

    override suspend fun listMySubscriptionRequests(userId: String): List<SubscriptionRequest> {
        val result = client.from("subscription_requests").select {
            filter { eq("user_id", userId) }
            order("created_at", Order.DESCENDING)
        }
        val rows = JSONArray(result.data)
        return (0 until rows.length()).map { SupabaseAccountMapper.decodeSubscriptionRequest(rows.getJSONObject(it)) }
    }

    override suspend fun listAllSubscriptionRequests(): List<SubscriptionRequest> {
        val result = client.from("subscription_requests").select {
            order("created_at", Order.DESCENDING)
        }
        val rows = JSONArray(result.data)
        return (0 until rows.length()).map { SupabaseAccountMapper.decodeSubscriptionRequest(rows.getJSONObject(it)) }
    }

    override suspend fun submitSubscriptionPayment(
        planCode: String,
        methodCode: String,
        receiptRef: String,
        receiptImageBase64: String,
        payerName: String,
        note: String
    ): String {
        val params = buildJsonObject {
            put("p_plan", planCode)
            put("p_method", methodCode)
            put("p_receipt_ref", receiptRef)
            put("p_receipt_image", receiptImageBase64)
            put("p_payer_name", payerName)
            put("p_note", note)
        }
        val result = client.postgrest.rpc("submit_subscription_payment", params)
        return result.data.trim().trim('"')
    }

    override suspend fun reviewSubscriptionRequest(
        requestId: String,
        approve: Boolean,
        adminNote: String
    ) {
        val params = buildJsonObject {
            put("p_id", requestId)
            put("p_approve", approve)
            put("p_note", adminNote)
        }
        client.postgrest.rpc("review_subscription_request", params)
    }

    override suspend fun listActivationCodes(): List<ActivationCode> {
        val result = client.from("activation_codes").select {
            order("created_at", Order.DESCENDING)
        }
        val rows = JSONArray(result.data)
        return (0 until rows.length()).map { SupabaseAccountMapper.decodeActivationCode(rows.getJSONObject(it)) }
    }

    override suspend fun createActivationCodeBatch(
        planCode: String,
        count: Int,
        durationDays: Int,
        note: String
    ): List<String> {
        val params = buildJsonObject {
            put("p_count", count)
            put("p_plan", planCode)
            put("p_days", durationDays)
            put("p_note", note)
        }
        val result = client.postgrest.rpc("create_activation_codes", params)
        val arr = JSONArray(result.data)
        return (0 until arr.length()).mapNotNull { idx ->
            arr.optString(idx, "").takeIf { it.isNotBlank() }
        }
    }

    override suspend fun toggleActivationCodeDisabled(codeId: String, disabled: Boolean) {
        val payload = buildJsonObject {
            put("disabled", disabled)
        }
        client.from("activation_codes").update(payload) {
            filter { eq("code", codeId) }
        }
    }

    override suspend fun adminUpdateTeacherSubscription(
        targetUid: String,
        active: Boolean,
        planCode: String,
        durationDays: Int
    ) {
        val params = buildJsonObject {
            put("p_target", targetUid)
            put("p_active", active)
            put("p_plan", planCode)
            put("p_days", durationDays)
        }
        client.postgrest.rpc("admin_update_teacher_subscription", params)
    }

    override suspend fun deleteActivationCode(codeId: String) {
        client.from("activation_codes").delete {
            filter { eq("code", codeId) }
        }
    }

    override suspend fun redeemActivationCode(
        code: String,
        teacherName: String
    ): ActivationCodeRedeemResult {
        val params = buildJsonObject {
            put("p_code", code)
            put("p_teacher_name", teacherName)
        }
        val result = client.postgrest.rpc("redeem_activation_code", params)
        val json = JSONObject(result.data)
        return ActivationCodeRedeemResult(
            ok = json.optBoolean("ok", false),
            error = json.optString("error", ""),
            code = json.optString("code", code),
            planCode = json.optString("plan", ""),
            durationDays = json.optInt("durationDays", 0),
            expiresAtIso = json.optString("expiresAt", "").takeIf { it.isNotBlank() && it != "null" }
        )
    }
}
