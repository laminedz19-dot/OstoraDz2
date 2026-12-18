package com.example.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/** Data operations for the proposed education_records table. */
class SupabaseEducationRecords(private val client: SupabaseClient) {
    suspend fun list(userId: String, kind: String): List<EducationRecordRow> {
        require(userId.isNotBlank() && kind.isNotBlank())
        val result = client.from(TABLE).select {
            filter {
                eq("user_id", userId)
                eq("kind", kind)
            }
        }
        val rows = JSONArray(result.data)
        return (0 until rows.length()).map { EducationRecordRow.fromJson(rows.getJSONObject(it)) }
    }

    suspend fun save(row: EducationRecordRow): String {
        val body = row.toJson().put("updated_at", Instant.now().toString())
        val payload = Json.parseToJsonElement(body.toString()) as JsonObject
        client.from(TABLE).upsert(payload)
        return row.id
    }

    suspend fun delete(userId: String, id: String) {
        require(userId.isNotBlank() && id.isNotBlank())
        client.from(TABLE).delete {
            filter {
                eq("user_id", userId)
                eq("id", id)
            }
        }
    }

    private companion object {
        const val TABLE = "education_records"
    }
}
