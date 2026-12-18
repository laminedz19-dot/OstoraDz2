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
 * Reads a profile from Supabase and updates ordinary profile fields.
 * The destination profile must already exist.
 */
class SupabaseProfileStore(
    private val transport: SupabaseRestTransport,
    private val destinationId: (String) -> String
) {
    private val adapter = Moshi.Builder()
        .add(AcademicTimestampAdapter())
        .addLast(KotlinJsonAdapterFactory())
        .build()
        .adapter(TeacherProfile::class.java)

    private fun filter(legacyId: String): String {
        val id = destinationId(legacyId)
        require(id.isNotBlank()) { "Missing destination profile ID" }
        return "id=eq." + URLEncoder.encode(id, "UTF-8").replace("+", "%20")
    }

    suspend fun get(legacyId: String): TeacherProfile? {
        val rows = JSONArray(transport.request("GET", "profiles?select=*&${filter(legacyId)}", null))
        if (rows.length() == 0) return null
        require(rows.length() == 1) { "Unexpected profile count" }
        val row = rows.getJSONObject(0)
        val fields = JSONObject().put("id", legacyId).put("userId", legacyId)
        val names = mapOf(
            "full_name" to "fullName", "wilaya" to "wilaya", "school_name" to "schoolName",
            "academic_year" to "academicYear", "taught_levels" to "taughtLevels",
            "completed_resources" to "completedResources", "tenure_checklist" to "tenureChecklist",
            "subscription_status" to "subscriptionStatus", "subscription_plan" to "subscriptionPlan",
            "activated_code" to "activatedCode", "activated_at" to "activatedAt",
            "expires_at" to "expiresAt", "trial_started_at" to "trialStartedAt",
            "created_at" to "createdAt", "updated_at" to "updatedAt"
        )
        names.forEach { (column, field) ->
            if (row.has(column)) fields.put(field, row.get(column))
        }
        return adapter.fromJson(fields.toString())
    }

    fun observe(legacyId: String): Flow<TeacherProfile?> = flow {
        while (true) {
            emit(get(legacyId))
            delay(15_000)
        }
    }.distinctUntilChanged()

    private suspend fun update(legacyId: String, fields: JSONObject) {
        val rows = JSONArray(transport.request(
            "PATCH", "profiles?${filter(legacyId)}", fields.toString(), representation = true
        ))
        require(rows.length() == 1) { "Profile not found" }
    }

    suspend fun saveHeader(
        legacyId: String, fullName: String, wilaya: String, schoolName: String,
        academicYear: String, taughtLevels: List<String>
    ) = update(legacyId, JSONObject()
        .put("full_name", fullName).put("wilaya", wilaya).put("school_name", schoolName)
        .put("academic_year", academicYear).put("taught_levels", JSONArray(taughtLevels)))

    suspend fun updateCompletedResources(legacyId: String, values: List<String>) =
        update(legacyId, JSONObject().put("completed_resources", JSONArray(values)))

    suspend fun updateTenureChecklist(legacyId: String, values: List<String>) =
        update(legacyId, JSONObject().put("tenure_checklist", JSONArray(values)))
}
