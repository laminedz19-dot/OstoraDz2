package com.example.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EducationRecordsRepositoryTest {

    private class FakeEducationRecordsDataSource : EducationRecordsDataSource {
        private val rowsByKey = LinkedHashMap<Pair<String, String>, EducationRecordRow>()
        private var clockSeconds = 1_797_600_000L

        override suspend fun list(userId: String, kind: String): List<EducationRecordRow> =
            rowsByKey.values.filter { it.userId == userId && it.kind == kind }

        override suspend fun save(row: EducationRecordRow): String {
            clockSeconds += 10L
            val nowIso = Instant.ofEpochSecond(clockSeconds).toString()
            val key = row.userId to row.id
            val prior = rowsByKey[key]
            rowsByKey[key] = row.copy(
                createdAt = prior?.createdAt ?: nowIso,
                updatedAt = nowIso
            )
            return row.id
        }

        override suspend fun saveBatch(rows: List<EducationRecordRow>): Int {
            rows.forEach { save(it) }
            return rows.size
        }

        override suspend fun delete(userId: String, id: String) {
            rowsByKey.remove(userId to id)
        }
    }

    @Test
    fun `crud operations work for all seven educational record kinds with sorting and isolation`() = runTest {
        val repo = EducationRecordsRepository(FakeEducationRecordsDataSource())
        val uid = "teacher-1"

        // 1. LessonNote (sorted newest updated first)
        val n1 = repo.saveLessonNote(uid, LessonNote(sequenceTitle = "مقطع 1", resourceTitle = "درس قديم")).getOrThrow()
        val n2 = repo.saveLessonNote(uid, LessonNote(sequenceTitle = "مقطع 2", resourceTitle = "درس حديث")).getOrThrow()
        assertEquals(listOf("درس حديث", "درس قديم"), repo.observeLessonNotes(uid).first().map { it.resourceTitle })
        repo.saveLessonNote(uid, LessonNote(id = n1, sequenceTitle = "مقطع 1", resourceTitle = "درس قديم محدث")).getOrThrow()
        assertEquals(listOf("درس قديم محدث", "درس حديث"), repo.observeLessonNotes(uid).first().map { it.resourceTitle })
        repo.deleteLessonNote(uid, n2).getOrThrow()
        assertEquals(1, repo.observeLessonNotes(uid).first().size)

        // 2. CustomExercise
        val exId = repo.saveCustomExercise(uid, CustomExercise(title = "تمرين القاسم", statement = "احسب PGCD")).getOrThrow()
        assertEquals(1, repo.observeCustomExercises(uid).first().size)
        repo.deleteCustomExercise(uid, exId).getOrThrow()
        assertEquals(0, repo.observeCustomExercises(uid).first().size)

        // 3. AssessmentDoc
        val assessId = repo.saveAssessment(
            uid,
            AssessmentDoc(title = "فرض 1", exercises = listOf(ExerciseItem(title = "ت1", points = 6L, statement = "برهن")))
        ).getOrThrow()
        assertEquals(6L, repo.observeAssessments(uid).first().single().totalPoints)
        repo.deleteAssessment(uid, assessId).getOrThrow()
        assertEquals(0, repo.observeAssessments(uid).first().size)

        // 4. PedagogicalLog (sorted descending by sessionDate)
        val l1 = repo.savePedagogicalLog(uid, PedagogicalLog(classGroup = "4م1", sessionDate = "2026-12-01", lessonTitle = "درس 1")).getOrThrow()
        repo.savePedagogicalLog(uid, PedagogicalLog(classGroup = "4م1", sessionDate = "2026-12-10", lessonTitle = "درس 2")).getOrThrow()
        assertEquals(listOf("2026-12-10", "2026-12-01"), repo.observePedagogicalLogs(uid).first().map { it.sessionDate })
        repo.deletePedagogicalLog(uid, l1).getOrThrow()
        assertEquals(1, repo.observePedagogicalLogs(uid).first().size)

        // 5. StudentGrade + batch (sorted by classGroup then studentName)
        val batchCount = repo.saveStudentGradesBatch(
            uid,
            listOf(
                StudentGrade(classGroup = "4م2", studentName = "ياسين", examScore = 15.0),
                StudentGrade(classGroup = "4م1", studentName = "آية", examScore = 17.0),
                StudentGrade(classGroup = "4م1", studentName = "   ")
            )
        ).getOrThrow()
        assertEquals(2, batchCount)
        val grades = repo.observeStudentGrades(uid).first()
        assertEquals(listOf("آية", "ياسين"), grades.map { it.studentName })
        repo.deleteStudentGrade(uid, grades.first().id).getOrThrow()
        assertEquals(1, repo.observeStudentGrades(uid).first().size)

        // 6. TimetableSlot (sorted by dayOfWeek then startTime)
        val s1 = repo.saveTimetableSlot(uid, TimetableSlot(dayOfWeek = 2L, startTime = "10:00", endTime = "11:00", classGroup = "4م1")).getOrThrow()
        repo.saveTimetableSlot(uid, TimetableSlot(dayOfWeek = 0L, startTime = "08:00", endTime = "09:00", classGroup = "4م2")).getOrThrow()
        assertEquals(listOf(0L, 2L), repo.observeTimetableSlots(uid).first().map { it.dayOfWeek })
        repo.deleteTimetableSlot(uid, s1).getOrThrow()
        assertEquals(1, repo.observeTimetableSlots(uid).first().size)

        // 7. AttendanceRecord (sorted by classGroup then studentName)
        val a1 = repo.saveAttendanceRecord(uid, AttendanceRecord(classGroup = "4م1", studentName = "زكرياء", absencesCount = 2L)).getOrThrow()
        repo.saveAttendanceRecord(uid, AttendanceRecord(classGroup = "4م1", studentName = "إيمان", absencesCount = 0L)).getOrThrow()
        assertEquals(listOf("إيمان", "زكرياء"), repo.observeAttendanceRecords(uid).first().map { it.studentName })
        // User isolation check
        assertEquals(0, repo.observeAttendanceRecords("other-teacher").first().size)
        repo.deleteAttendanceRecord(uid, a1).getOrThrow()
        assertEquals(1, repo.observeAttendanceRecords(uid).first().size)
    }

    @Test
    fun `unconfigured supabase repository reads empty and fails writes gracefully`() = runTest {
        val repo = EducationRecordsRepository(dataSource = null)
        assertEquals(emptyList<LessonNote>(), repo.observeLessonNotes("teacher-1").first())

        val saveResult = repo.saveLessonNote(
            "teacher-1",
            LessonNote(sequenceTitle = "مقطع", resourceTitle = "درس")
        )
        assertTrue(saveResult.isFailure)
        assertEquals(
            EducationRecordsRepository.UNCONFIGURED_MESSAGE,
            saveResult.exceptionOrNull()?.message
        )
    }

    @Test
    fun `supabase client provider checks placeholder values safely`() {
        assertFalse(SupabaseClientProvider.isConfigured("not-configured", "not-configured"))
        assertFalse(SupabaseClientProvider.isConfigured("ftp://invalid", "abc"))
        assertTrue(SupabaseClientProvider.isConfigured("https://example.supabase.co", "sb_publishable_123"))
        assertNull(SupabaseClientProvider.createOrNull("not-configured", "not-configured"))
    }
}
