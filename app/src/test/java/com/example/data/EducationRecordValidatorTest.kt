package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EducationRecordValidatorTest {
    @Test
    fun `blank userId is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.requireUserId("   ")
        }
    }

    @Test
    fun `lesson note validation preserves required fields and clamping`() {
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validateLessonNote(
                LessonNote(sequenceTitle = "  ", resourceTitle = "درس"),
                "teacher-1"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validateLessonNote(
                LessonNote(sequenceTitle = "مقطع", resourceTitle = ""),
                "teacher-1"
            )
        }

        val normalized = EducationRecordValidator.validateLessonNote(
            LessonNote(
                level = "INVALID",
                term = "INVALID",
                domain = "  ",
                sequenceTitle = "  " + "س".repeat(160),
                resourceTitle = "  " + "م".repeat(200),
                templateStyle = "UNKNOWN",
                durationMinutes = 999L
            ),
            " teacher-1 "
        )

        assertEquals("teacher-1", normalized.userId)
        assertEquals(MathLevel.AM1.code, normalized.level)
        assertEquals(AcademicTerm.T1.code, normalized.term)
        assertEquals("أنشطة عددية", normalized.domain)
        assertEquals(150, normalized.sequenceTitle.length)
        assertEquals(180, normalized.resourceTitle.length)
        assertEquals(NoteTemplateStyle.STANDARD.code, normalized.templateStyle)
        assertEquals(240L, normalized.durationMinutes)
    }

    @Test
    fun `assessment validation enforces exercises and computes capped total points`() {
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validateAssessmentDoc(
                AssessmentDoc(title = "", exercises = listOf(ExerciseItem(statement = "سؤال"))),
                "teacher-1"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validateAssessmentDoc(
                AssessmentDoc(title = "فرض", exercises = listOf(ExerciseItem(statement = "   "))),
                "teacher-1"
            )
        }

        val manyExercises = (1..15).map { idx ->
            ExerciseItem(title = " T$idx ", points = 10L, statement = " نص $idx ")
        }
        val normalized = EducationRecordValidator.validateAssessmentDoc(
            AssessmentDoc(
                title = "  فرض الفصل الأول  ",
                docType = "INVALID",
                durationLabel = "  ",
                exercises = manyExercises
            ),
            "teacher-1"
        )

        assertEquals(AssessmentType.TEST.code, normalized.docType)
        assertEquals("1 ساعة", normalized.durationLabel)
        assertEquals(12, normalized.exercises.size)
        assertEquals(40L, normalized.totalPoints)
    }

    @Test
    fun `custom exercise validation enforces title, statement, and bounds`() {
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validateCustomExercise(
                CustomExercise(title = "", statement = "احسب"),
                "teacher-1"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validateCustomExercise(
                CustomExercise(title = "تمرين", statement = "   "),
                "teacher-1"
            )
        }

        val normalized = EducationRecordValidator.validateCustomExercise(
            CustomExercise(
                title = " تمرين 1 ",
                statement = " احسب المجموع ",
                difficulty = "BAD",
                points = 50L,
                domain = ""
            ),
            "teacher-1"
        )
        assertEquals(ExerciseDifficulty.MEDIUM.code, normalized.difficulty)
        assertEquals(20L, normalized.points)
        assertEquals("أنشطة عددية", normalized.domain)
    }

    @Test
    fun `pedagogical log validation requires class, date, and title`() {
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validatePedagogicalLog(
                PedagogicalLog(classGroup = "", sessionDate = "2026-12-18", lessonTitle = "درس"),
                "teacher-1"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validatePedagogicalLog(
                PedagogicalLog(classGroup = "4م1", sessionDate = "", lessonTitle = "درس"),
                "teacher-1"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validatePedagogicalLog(
                PedagogicalLog(classGroup = "4م1", sessionDate = "2026-12-18", lessonTitle = ""),
                "teacher-1"
            )
        }
    }

    @Test
    fun `student grade validation and batch normalization clamp scores and skip blanks`() {
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validateStudentGrade(
                StudentGrade(classGroup = "", studentName = "أحمد"),
                "teacher-1"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validateStudentGrade(
                StudentGrade(classGroup = "4م1", studentName = "  "),
                "teacher-1"
            )
        }

        val single = EducationRecordValidator.validateStudentGrade(
            StudentGrade(
                classGroup = " 4م1 ",
                studentName = " سارة ",
                continuousEval = -5.0,
                testScore = 25.0,
                examScore = Double.NaN
            ),
            "teacher-1"
        )
        assertEquals(0.0, single.continuousEval, 0.001)
        assertEquals(20.0, single.testScore, 0.001)
        assertEquals(0.0, single.examScore, 0.001)

        val batch = EducationRecordValidator.normalizeStudentGradesBatch(
            listOf(
                StudentGrade(classGroup = "", studentName = "  علي  ", examScore = 18.5),
                StudentGrade(classGroup = "4م1", studentName = "   ")
            ),
            "teacher-1"
        )
        assertEquals(1, batch.size)
        assertEquals("4م1", batch.first().classGroup)
        assertEquals("علي", batch.first().studentName)
        assertEquals(18.5, batch.first().examScore, 0.001)
    }

    @Test
    fun `timetable slot and attendance record validation clamp ranges`() {
        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validateTimetableSlot(
                TimetableSlot(classGroup = "4م1", startTime = "", endTime = "09:00"),
                "teacher-1"
            )
        }
        val slot = EducationRecordValidator.validateTimetableSlot(
            TimetableSlot(classGroup = " 4م2 ", startTime = " 08:00 ", endTime = " 09:00 ", dayOfWeek = 9L),
            "teacher-1"
        )
        assertEquals(4L, slot.dayOfWeek)

        assertThrows(IllegalArgumentException::class.java) {
            EducationRecordValidator.validateAttendanceRecord(
                AttendanceRecord(classGroup = "4م1", studentName = ""),
                "teacher-1"
            )
        }
        val attendance = EducationRecordValidator.validateAttendanceRecord(
            AttendanceRecord(
                classGroup = "4م1",
                studentName = " أمين ",
                absencesCount = 100L,
                latesCount = -2L,
                participationPoints = 30L,
                behaviorScore = -1L
            ),
            "teacher-1"
        )
        assertEquals(60L, attendance.absencesCount)
        assertEquals(0L, attendance.latesCount)
        assertEquals(20L, attendance.participationPoints)
        assertEquals(0L, attendance.behaviorScore)
    }
}
