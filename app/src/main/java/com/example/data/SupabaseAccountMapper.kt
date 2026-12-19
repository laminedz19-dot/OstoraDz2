package com.example.data

import org.json.JSONArray
import org.json.JSONObject

/** JSON mapping helpers between Supabase Postgres rows and domain account/subscription models. */
object SupabaseAccountMapper {
    fun decodeProfile(json: JSONObject): TeacherProfile {
        val defaults = TeacherProfile()
        val id = json.optString("id", "")
        return defaults.copy(
            id = id,
            userId = id,
            fullName = optCleanString(json, "full_name", defaults.fullName),
            wilaya = optCleanString(json, "wilaya", defaults.wilaya),
            schoolName = optCleanString(json, "school_name", defaults.schoolName),
            academicYear = optCleanString(json, "academic_year", defaults.academicYear),
            taughtLevels = optStringList(json, "taught_levels", defaults.taughtLevels),
            completedResources = optStringList(json, "completed_resources", defaults.completedResources),
            tenureChecklist = optStringList(json, "tenure_checklist", defaults.tenureChecklist),
            subscriptionStatus = optCleanString(json, "subscription_status", defaults.subscriptionStatus),
            subscriptionPlan = optCleanString(json, "subscription_plan", defaults.subscriptionPlan),
            activatedCode = optCleanString(json, "activated_code", defaults.activatedCode),
            activatedAt = AppTimestamp.fromIsoOrNull(json.optString("activated_at", "")),
            expiresAt = AppTimestamp.fromIsoOrNull(json.optString("expires_at", "")),
            trialStartedAt = AppTimestamp.fromIsoOrNull(json.optString("trial_started_at", "")),
            createdAt = AppTimestamp.fromIsoOrNull(json.optString("created_at", "")),
            updatedAt = AppTimestamp.fromIsoOrNull(json.optString("updated_at", ""))
        )
    }

    fun decodePaymentConfig(json: JSONObject): PaymentConfig {
        val defaults = PaymentConfig()
        return defaults.copy(
            id = optCleanString(json, "id", defaults.id),
            accountHolder = optCleanString(json, "account_holder", defaults.accountHolder),
            ccpAccount = optCleanString(json, "ccp_account", defaults.ccpAccount),
            baridiMobRip = optCleanString(json, "baridi_mob_rip", defaults.baridiMobRip),
            supportContact = optCleanString(json, "support_contact", defaults.supportContact),
            updatedAt = AppTimestamp.fromIsoOrNull(json.optString("updated_at", ""))
        )
    }

    fun decodeSubscriptionRequest(json: JSONObject): SubscriptionRequest {
        val defaults = SubscriptionRequest()
        return defaults.copy(
            id = optCleanString(json, "id", defaults.id),
            userId = optCleanString(json, "user_id", defaults.userId),
            teacherName = optCleanString(json, "teacher_name", defaults.teacherName),
            teacherEmail = optCleanString(json, "teacher_email", defaults.teacherEmail),
            planId = optCleanString(json, "plan_id", defaults.planId),
            amountDzd = if (json.isNull("amount_dzd")) defaults.amountDzd else json.optLong("amount_dzd", defaults.amountDzd),
            paymentMethod = optCleanString(json, "payment_method", defaults.paymentMethod),
            receiptRef = optCleanString(json, "receipt_ref", defaults.receiptRef),
            receiptImageBase64 = optCleanString(json, "receipt_image_base64", defaults.receiptImageBase64),
            payerName = optCleanString(json, "payer_name", defaults.payerName),
            note = optCleanString(json, "note", defaults.note),
            status = optCleanString(json, "status", defaults.status),
            adminNote = optCleanString(json, "admin_note", defaults.adminNote),
            createdAt = AppTimestamp.fromIsoOrNull(json.optString("created_at", "")),
            updatedAt = AppTimestamp.fromIsoOrNull(json.optString("updated_at", ""))
        )
    }

    fun decodeActivationCode(json: JSONObject): ActivationCode {
        val defaults = ActivationCode()
        val code = optCleanString(json, "code", defaults.code)
        return defaults.copy(
            id = code,
            code = code,
            planId = optCleanString(json, "plan_id", defaults.planId),
            durationDays = if (json.isNull("duration_days")) defaults.durationDays else json.optLong("duration_days", defaults.durationDays),
            disabled = !json.isNull("disabled") && json.optBoolean("disabled", defaults.disabled),
            redeemed = !json.isNull("redeemed") && json.optBoolean("redeemed", defaults.redeemed),
            redeemedByUid = optCleanString(json, "redeemed_by_uid", defaults.redeemedByUid),
            redeemedByName = optCleanString(json, "redeemed_by_name", defaults.redeemedByName),
            redeemedByEmail = optCleanString(json, "redeemed_by_email", defaults.redeemedByEmail),
            redeemedAt = AppTimestamp.fromIsoOrNull(json.optString("redeemed_at", "")),
            note = optCleanString(json, "note", defaults.note),
            createdBy = optCleanString(json, "created_by", defaults.createdBy),
            createdAt = AppTimestamp.fromIsoOrNull(json.optString("created_at", "")),
            updatedAt = AppTimestamp.fromIsoOrNull(json.optString("updated_at", ""))
        )
    }

    private fun optCleanString(json: JSONObject, key: String, fallback: String): String {
        if (json.isNull(key)) return fallback
        val raw = json.optString(key, fallback)
        return if (raw == "null") fallback else raw
    }

    private fun optStringList(json: JSONObject, key: String, fallback: List<String>): List<String> {
        val arr: JSONArray = json.optJSONArray(key) ?: return fallback
        return (0 until arr.length()).mapNotNull { idx ->
            val v = arr.optString(idx, "")
            if (v.isBlank() || v == "null") null else v
        }
    }
}
