package com.example.data

import org.json.JSONObject

/** A row in the proposed education_records table. */
data class EducationRecordRow(
    val id: String,
    val userId: String,
    val kind: String,
    val payload: JSONObject
) {
    fun toJson(): JSONObject = JSONObject().apply {
        require(id.isNotBlank()) { "A record ID is required" }
        require(userId.isNotBlank()) { "A user ID is required" }
        put("id", id)
        put("user_id", userId)
        put("kind", kind)
        put("payload", JSONObject(payload.toString()).put("id", id).put("userId", userId))
    }

    fun decode(): Any = when (kind) {
        "LessonNote" -> EducationRecordJson.decodeLessonNote(payload)
        "CustomExercise" -> EducationRecordJson.decodeCustomExercise(payload)
        "AssessmentDoc" -> EducationRecordJson.decodeAssessmentDoc(payload)
        "PedagogicalLog" -> EducationRecordJson.decodePedagogicalLog(payload)
        "StudentGrade" -> EducationRecordJson.decodeStudentGrade(payload)
        "TimetableSlot" -> EducationRecordJson.decodeTimetableSlot(payload)
        "AttendanceRecord" -> EducationRecordJson.decodeAttendanceRecord(payload)
        else -> error("Unknown education record kind: $kind")
    }

    companion object {
        fun fromJson(json: JSONObject): EducationRecordRow = EducationRecordRow(
            id = json.getString("id"),
            userId = json.getString("user_id"),
            kind = json.getString("kind"),
            payload = json.getJSONObject("payload")
        )

        fun from(value: LessonNote): EducationRecordRow = EducationRecordRow(
            value.id.ifBlank { java.util.UUID.randomUUID().toString() }, value.userId, "LessonNote", EducationRecordJson.encodeLessonNote(value)
        )

        fun from(value: CustomExercise): EducationRecordRow = EducationRecordRow(
            value.id.ifBlank { java.util.UUID.randomUUID().toString() }, value.userId, "CustomExercise", EducationRecordJson.encodeCustomExercise(value)
        )

        fun from(value: AssessmentDoc): EducationRecordRow = EducationRecordRow(
            value.id.ifBlank { java.util.UUID.randomUUID().toString() }, value.userId, "AssessmentDoc", EducationRecordJson.encodeAssessmentDoc(value)
        )

        fun from(value: PedagogicalLog): EducationRecordRow = EducationRecordRow(
            value.id.ifBlank { java.util.UUID.randomUUID().toString() }, value.userId, "PedagogicalLog", EducationRecordJson.encodePedagogicalLog(value)
        )

        fun from(value: StudentGrade): EducationRecordRow = EducationRecordRow(
            value.id.ifBlank { java.util.UUID.randomUUID().toString() }, value.userId, "StudentGrade", EducationRecordJson.encodeStudentGrade(value)
        )

        fun from(value: TimetableSlot): EducationRecordRow = EducationRecordRow(
            value.id.ifBlank { java.util.UUID.randomUUID().toString() }, value.userId, "TimetableSlot", EducationRecordJson.encodeTimetableSlot(value)
        )

        fun from(value: AttendanceRecord): EducationRecordRow = EducationRecordRow(
            value.id.ifBlank { java.util.UUID.randomUUID().toString() }, value.userId, "AttendanceRecord", EducationRecordJson.encodeAttendanceRecord(value)
        )
    }
}
