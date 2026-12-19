package com.example.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EducationRecordJsonTest {
    @Test
    fun `records round trip through row JSON`() {
        run {
            val record = LessonNote(id = "record-1", userId = "teacher-1")
            val row = EducationRecordRow.from(record)
            val restored = EducationRecordRow.fromJson(row.toJson()).decode()
            assertEquals(record, restored)
        }
        run {
            val record = CustomExercise(id = "record-1", userId = "teacher-1")
            val row = EducationRecordRow.from(record)
            val restored = EducationRecordRow.fromJson(row.toJson()).decode()
            assertEquals(record, restored)
        }
        run {
            val record = AssessmentDoc(id = "record-1", userId = "teacher-1", exercises = listOf(ExerciseItem(title = "Exercise", points = 5)))
            val row = EducationRecordRow.from(record)
            val restored = EducationRecordRow.fromJson(row.toJson()).decode()
            assertEquals(record, restored)
        }
        run {
            val record = PedagogicalLog(id = "record-1", userId = "teacher-1")
            val row = EducationRecordRow.from(record)
            val restored = EducationRecordRow.fromJson(row.toJson()).decode()
            assertEquals(record, restored)
        }
        run {
            val record = StudentGrade(id = "record-1", userId = "teacher-1")
            val row = EducationRecordRow.from(record)
            val restored = EducationRecordRow.fromJson(row.toJson()).decode()
            assertEquals(record, restored)
        }
        run {
            val record = TimetableSlot(id = "record-1", userId = "teacher-1")
            val row = EducationRecordRow.from(record)
            val restored = EducationRecordRow.fromJson(row.toJson()).decode()
            assertEquals(record, restored)
        }
        run {
            val record = AttendanceRecord(id = "record-1", userId = "teacher-1")
            val row = EducationRecordRow.from(record)
            val restored = EducationRecordRow.fromJson(row.toJson()).decode()
            assertEquals(record, restored)
        }
    }

    @Test
    fun `new records get an id in the stored payload`() {
        val row = EducationRecordRow.from(LessonNote(userId = "teacher-1"))
        assertNotEquals("", row.id)
        val restored = EducationRecordRow.fromJson(row.toJson()).decode() as LessonNote
        assertEquals(row.id, restored.id)
        assertEquals(row.userId, restored.userId)
    }

    @Test
    fun `postgres iso timestamps map onto decoded models`() {
        val base = EducationRecordRow.from(LessonNote(id = "note-1", userId = "teacher-1")).toJson()
        base.put("created_at", "2026-12-18T10:00:00Z")
        base.put("updated_at", "2026-12-18T12:30:00+00:00")

        val decoded = EducationRecordRow.fromJson(base).decode() as LessonNote
        assertNotNull(decoded.createdAt)
        assertNotNull(decoded.updatedAt)
        assertEquals(1797588000L, decoded.createdAt?.seconds)
        assertEquals(1797597000L, decoded.updatedAt?.seconds)
    }

    @Test
    fun `unknown kind or missing required identifiers fail explicitly`() {
        val unknownRow = EducationRecordRow(
            id = "row-1",
            userId = "teacher-1",
            kind = "UnknownKind",
            payload = JSONObject()
        )
        assertThrows(IllegalStateException::class.java) {
            unknownRow.decode()
        }

        val blankUserRow = EducationRecordRow(
            id = "row-1",
            userId = "",
            kind = EducationRecordRow.KIND_LESSON_NOTE,
            payload = JSONObject()
        )
        assertThrows(IllegalArgumentException::class.java) {
            blankUserRow.toJson()
        }
    }
}
