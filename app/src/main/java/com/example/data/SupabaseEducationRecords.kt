package com.example.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.json.JSONArray
import java.time.Instant

/** Persistence contract for the education_records table so repositories remain testable. */
interface EducationRecordsDataSource {
    suspend fun list(userId: String, kind: String): List<EducationRecordRow>
    suspend fun save(row: EducationRecordRow): String
    suspend fun saveBatch(rows: List<EducationRecordRow>): Int
    suspend fun delete(userId: String, id: String)
}

/** Data operations for the proposed education_records table. */
class SupabaseEducationRecords(private val client: SupabaseClient) : EducationRecordsDataSource {
    override suspend fun list(userId: String, kind: String): List<EducationRecordRow> {
        require(userId.isNotBlank() && kind.isNotBlank())
        val result = client.from(TABLE).select {
            filter {
                eq("user_id", userId)
                eq("kind", kind)
            }
            order("updated_at", Order.DESCENDING)
        }
        val rows = JSONArray(result.data)
        return (0 until rows.length()).map { EducationRecordRow.fromJson(rows.getJSONObject(it)) }
    }

    override suspend fun save(row: EducationRecordRow): String {
        val now = Instant.now().toString()
        val body = row.toJson().put("updated_at", now)
        val payload = Json.parseToJsonElement(body.toString()) as JsonObject
        client.from(TABLE).upsert(payload)
        return row.id
    }

    override suspend fun saveBatch(rows: List<EducationRecordRow>): Int {
        if (rows.isEmpty()) return 0
        val now = Instant.now().toString()
        var saved = 0
        rows.chunked(BATCH_SIZE).forEach { chunk ->
            val payloads = chunk.map { row ->
                val body = row.toJson().put("updated_at", now)
                Json.parseToJsonElement(body.toString()) as JsonObject
            }
            client.from(TABLE).upsert(payloads)
            saved += payloads.size
        }
        return saved
    }

    override suspend fun delete(userId: String, id: String) {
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
        const val BATCH_SIZE = 40
    }
}
