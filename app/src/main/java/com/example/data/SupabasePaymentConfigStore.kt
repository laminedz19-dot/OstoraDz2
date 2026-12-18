package com.example.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject

/** Optional storage for the existing payment display settings. */
class SupabasePaymentConfigStore(private val transport: SupabaseRestTransport) {
    private val adapter = com.squareup.moshi.Moshi.Builder()
        .add(AcademicTimestampAdapter())
        .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
        .build().adapter(PaymentConfig::class.java)

    suspend fun get(): PaymentConfig {
        val rows = JSONArray(transport.request(
            "GET", "payment_config?select=*&id=eq.payment_config", null
        ))
        if (rows.length() == 0) return PaymentConfig()
        require(rows.length() == 1) { "Unexpected payment settings count" }
        val row = rows.getJSONObject(0)
        val fields = JSONObject().put("id", "payment_config")
        val names = mapOf(
            "account_holder" to "accountHolder", "ccp_account" to "ccpAccount",
            "baridi_mob_rip" to "baridiMobRip", "support_contact" to "supportContact",
            "updated_at" to "updatedAt"
        )
        names.forEach { (column, field) ->
            if (row.has(column)) fields.put(field, row.get(column))
        }
        return adapter.fromJson(fields.toString()) ?: PaymentConfig()
    }

    fun observe(): Flow<PaymentConfig> = flow {
        while (true) {
            emit(get())
            delay(15_000)
        }
    }.distinctUntilChanged()

    suspend fun save(holder: String, ccp: String, rip: String, contact: String) {
        val body = JSONObject().put("account_holder", holder).put("ccp_account", ccp)
            .put("baridi_mob_rip", rip).put("support_contact", contact)
        val rows = JSONArray(transport.request(
            "PATCH", "payment_config?id=eq.payment_config", body.toString(), representation = true
        ))
        require(rows.length() == 1) { "Payment settings not found" }
    }
}
