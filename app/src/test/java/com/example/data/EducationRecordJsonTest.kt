package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
}
