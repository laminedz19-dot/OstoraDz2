package com.example.data

import com.google.firebase.Timestamp
import org.json.JSONObject
import java.time.OffsetDateTime
import java.util.UUID

/** A row in the proposed education_records table. */
data class EducationRecordRow(
    val id: String,
    val userId: String,
    val kind: String,
    val payload: JSONObject,
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        require(id.isNotBlank()) { "A record ID is required" }
        require(userId.isNotBlank()) { "A user ID is required" }
        put("id", id)
        put("user_id", userId)
        put("kind", kind)
        put("payload", JSONObject(payload.toString()).put("id", id).put("userId", userId))
    }

    fun decode(): Any {
        val normalizedPayload = JSONObject(payload.toString())
            .put("id", id)
            .put("userId", userId)
        val createdTs = parseTimestamp(createdAt)
        val updatedTs = parseTimestamp(updatedAt)

        return when (kind) {
            KIND_LESSON_NOTE -> EducationRecordJson.decodeLessonNote(normalizedPayload)
                .copy(createdAt = createdTs, updatedAt = updatedTs)
            KIND_CUSTOM_EXERCISE -> EducationRecordJson.decodeCustomExercise(normalizedPayload)
                .copy(createdAt = createdTs, updatedAt = updatedTs)
            KIND_ASSESSMENT_DOC -> EducationRecordJson.decodeAssessmentDoc(normalizedPayload)
                .copy(createdAt = createdTs, updatedAt = updatedTs)
            KIND_PEDAGOGICAL_LOG -> EducationRecordJson.decodePedagogicalLog(normalizedPayload)
                .copy(createdAt = createdTs, updatedAt = updatedTs)
            KIND_STUDENT_GRADE -> EducationRecordJson.decodeStudentGrade(normalizedPayload)
                .copy(createdAt = createdTs, updatedAt = updatedTs)
            KIND_TIMETABLE_SLOT -> EducationRecordJson.decodeTimetableSlot(normalizedPayload)
                .copy(createdAt = createdTs, updatedAt = updatedTs)
            KIND_ATTENDANCE_RECORD -> EducationRecordJson.decodeAttendanceRecord(normalizedPayload)
                .copy(createdAt = createdTs, updatedAt = updatedTs)
            else -> error("Unknown education record kind: $kind")
        }
    }

    companion object {
        const val KIND_LESSON_NOTE = "LessonNote"
        const val KIND_CUSTOM_EXERCISE = "CustomExercise"
        const val KIND_ASSESSMENT_DOC = "AssessmentDoc"
        const val KIND_PEDAGOGICAL_LOG = "PedagogicalLog"
        const val KIND_STUDENT_GRADE = "StudentGrade"
        const val KIND_TIMETABLE_SLOT = "TimetableSlot"
        const val KIND_ATTENDANCE_RECORD = "AttendanceRecord"

        fun fromJson(json: JSONObject): EducationRecordRow = EducationRecordRow(
            id = json.getString("id"),
            userId = json.getString("user_id"),
            kind = json.getString("kind"),
            payload = json.getJSONObject("payload"),
            createdAt = json.optString("created_at", "").takeIf { it.isNotBlank() && it != "null" },
            updatedAt = json.optString("updated_at", "").takeIf { it.isNotBlank() && it != "null" }
        )

        fun from(value: LessonNote): EducationRecordRow = EducationRecordRow(
            id = value.id.ifBlank { UUID.randomUUID().toString() },
            userId = value.userId,
            kind = KIND_LESSON_NOTE,
            payload = EducationRecordJson.encodeLessonNote(value)
        )

        fun from(value: CustomExercise): EducationRecordRow = EducationRecordRow(
            id = value.id.ifBlank { UUID.randomUUID().toString() },
            userId = value.userId,
            kind = KIND_CUSTOM_EXERCISE,
            payload = EducationRecordJson.encodeCustomExercise(value)
        )

        fun from(value: AssessmentDoc): EducationRecordRow = EducationRecordRow(
            id = value.id.ifBlank { UUID.randomUUID().toString() },
            userId = value.userId,
            kind = KIND_ASSESSMENT_DOC,
            payload = EducationRecordJson.encodeAssessmentDoc(value)
        )

        fun from(value: PedagogicalLog): EducationRecordRow = EducationRecordRow(
            id = value.id.ifBlank { UUID.randomUUID().toString() },
            userId = value.userId,
            kind = KIND_PEDAGOGICAL_LOG,
            payload = EducationRecordJson.encodePedagogicalLog(value)
        )

        fun from(value: StudentGrade): EducationRecordRow = EducationRecordRow(
            id = value.id.ifBlank { UUID.randomUUID().toString() },
            userId = value.userId,
            kind = KIND_STUDENT_GRADE,
            payload = EducationRecordJson.encodeStudentGrade(value)
        )

        fun from(value: TimetableSlot): EducationRecordRow = EducationRecordRow(
            id = value.id.ifBlank { UUID.randomUUID().toString() },
            userId = value.userId,
            kind = KIND_TIMETABLE_SLOT,
            payload = EducationRecordJson.encodeTimetableSlot(value)
        )

        fun from(value: AttendanceRecord): EducationRecordRow = EducationRecordRow(
            id = value.id.ifBlank { UUID.randomUUID().toString() },
            userId = value.userId,
            kind = KIND_ATTENDANCE_RECORD,
            payload = EducationRecordJson.encodeAttendanceRecord(value)
        )

        internal fun parseTimestamp(raw: String?): Timestamp? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed == "null") return null
            return runCatching {
                val instant = OffsetDateTime.parse(trimmed).toInstant()
                Timestamp(instant.epochSecond, instant.nano)
            }.getOrNull()
        }
    }
}
