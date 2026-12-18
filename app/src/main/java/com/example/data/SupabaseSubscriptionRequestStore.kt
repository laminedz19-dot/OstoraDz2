package com.example.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Read-only adapter for subscription request history. Submission and review remain
 * on the existing path until the complete workflow has been migrated.
 */
class SupabaseSubscriptionRequestStore(
    private val transport: SupabaseRestTransport,
    private val destinationId: (String) -> String,
    private val legacyId: (String) -> String
) {
    private val adapter = Moshi.Builder()
        .add(AcademicTimestampAdapter())
        .addLast(KotlinJsonAdapterFactory())
        .build().adapter(SubscriptionRequest::class.java)

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun decode(row: JSONObject): SubscriptionRequest {
        val mappedId = legacyId(row.getString("user_id"))
        require(mappedId.isNotBlank()) { "Missing legacy user ID" }
        val fields = JSONObject().put("id", row.getString("id")).put("userId", mappedId)
        val names = mapOf(
            "teacher_name" to "teacherName", "teacher_email" to "teacherEmail",
            "plan_id" to "planId", "amount_dzd" to "amountDzd",
            "payment_method" to "paymentMethod", "receipt_ref" to "receiptRef",
            "receipt_image_base64" to "receiptImageBase64", "payer_name" to "payerName",
            "note" to "note", "status" to "status", "admin_note" to "adminNote",
            "created_at" to "createdAt", "updated_at" to "updatedAt"
        )
        names.forEach { (column, field) ->
            if (row.has(column)) fields.put(field, row.get(column))
        }
        return requireNotNull(adapter.fromJson(fields.toString())) { "Invalid subscription request" }
    }

    private suspend fun list(legacyUser: String?): List<SubscriptionRequest> {
        val filter = if (legacyUser == null) "" else {
            val id = destinationId(legacyUser)
            require(id.isNotBlank()) { "Missing destination user ID" }
            "&user_id=eq.${encode(id)}"
        }
        val result = mutableListOf<SubscriptionRequest>()
        var offset = 0
        while (true) {
            val page = JSONArray(transport.request("GET",
                "subscription_requests?select=*&order=created_at.desc,id.desc&limit=500&offset=$offset$filter", null))
            for (i in 0 until page.length()) result.add(decode(page.getJSONObject(i)))
            if (page.length() < 500) break
            offset += page.length()
        }
        return result
    }

    private fun observe(legacyUser: String?): Flow<List<SubscriptionRequest>> = flow {
        while (true) {
            emit(list(legacyUser))
            delay(30_000)
        }
    }.distinctUntilChanged()

    fun observeMine(legacyUser: String) = observe(legacyUser)
    fun observeAll() = observe(null)
}
