package com.example.data

import com.google.firebase.Timestamp
import com.squareup.moshi.FromJson
import com.squareup.moshi.Moshi
import com.squareup.moshi.ToJson
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** HTTP transport for a configured Supabase REST endpoint. */
class SupabaseRestTransport(
    private val restUrl: String,
    private val headers: () -> Map<String, String>,
    private val client: OkHttpClient = OkHttpClient()
) {
    suspend fun request(method: String, resource: String, body: String?, representation: Boolean = false): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(restUrl.trimEnd('/') + "/" + resource)
                .header("Accept", "application/json")
            headers().forEach { (name, value) -> builder.header(name, value) }
            val payload = body?.toRequestBody("application/json".toMediaType())
            if (body != null) builder.header("Prefer", if (representation) "return=representation" else "return=minimal")
            client.newCall(builder.method(method, payload).build()).execute().use { response ->
                check(response.isSuccessful) { "Supabase request failed (${response.code})" }
                response.body?.string().orEmpty()
            }
        }
}

private fun timestampFormat() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}

internal class AcademicTimestampAdapter {
    @ToJson fun encode(value: Timestamp): String = timestampFormat().format(value.toDate())
    @FromJson fun decode(value: String): Timestamp {
        // PostgreSQL may return microseconds. The existing Android models use millisecond dates.
        val utc = value.replace("+00:00", "Z")
        val withMillis = if (utc.matches(Regex(".*:\\d{2}Z"))) utc.replace("Z", ".000Z") else utc
        val normalized = withMillis.replace(Regex("(\\.\\d{3})\\d+(?=Z|[+-])"), "$1")
        return Timestamp(requireNotNull(timestampFormat().parse(normalized)) { "Invalid timestamp" })
    }
}

/**
 * Academic records stored through Supabase REST. The caller supplies a configured transport
 * and the destination user identifier. This class does not manage sessions.
 */
class SupabaseAcademicStore(private val transport: SupabaseRestTransport) {
    private val moshi = Moshi.Builder()
        .add(AcademicTimestampAdapter())
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private fun encoded(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    private fun filter(userId: String, collection: String) =
        "user_id=eq.${encoded(userId)}&collection=eq.${encoded(collection)}"

    private suspend fun rows(userId: String, collection: String): List<JSONObject> {
        val result = mutableListOf<JSONObject>()
        var offset = 0
        while (true) {
            val page = JSONArray(transport.request(
                "GET", "academic_records?select=document_id,data&${filter(userId, collection)}&order=document_id&limit=500&offset=$offset", null
            ))
            for (i in 0 until page.length()) result.add(page.getJSONObject(i))
            if (page.length() < 500) break
            offset += page.length()
        }
        return result
    }

    fun <T> observe(userId: String, collection: String, type: Class<T>): Flow<List<T>> = flow {
        val adapter = moshi.adapter(type)
        while (true) {
            val values = rows(userId, collection).mapNotNull { row ->
                val data = row.getJSONObject("data")
                data.put("id", row.getString("document_id"))
                data.put("userId", userId)
                adapter.fromJson(data.toString())
            }
            emit(values)
            delay(15_000)
        }
    }.distinctUntilChanged()

    suspend fun save(userId: String, collection: String, id: String, fields: Map<String, Any?>, update: Boolean) {
        val now = timestampFormat().format(Date())
        val data = if (update) {
            val response = JSONArray(transport.request(
                "GET", "academic_records?select=data&${filter(userId, collection)}&document_id=eq.${encoded(id)}", null
            ))
            require(response.length() == 1) { "Record not found" }
            response.getJSONObject(0).getJSONObject("data")
        } else JSONObject().put("createdAt", now)
        val additions = JSONObject(fields)
        for (key in additions.keys()) data.put(key, additions.get(key))
        data.put("id", id).put("userId", userId).put("updatedAt", now)
        if (update) {
            transport.request("PATCH", "academic_records?${filter(userId, collection)}&document_id=eq.${encoded(id)}",
                JSONObject().put("data", data).toString())
        } else {
            transport.request("POST", "academic_records", JSONObject()
                .put("user_id", userId).put("collection", collection)
                .put("document_id", id).put("data", data).toString())
        }
    }

    suspend fun delete(userId: String, collection: String, id: String) {
        transport.request("DELETE", "academic_records?${filter(userId, collection)}&document_id=eq.${encoded(id)}", null)
    }
}
