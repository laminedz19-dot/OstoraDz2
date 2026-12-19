package com.example.data

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * Reactive repository for all seven educational record types backed by Supabase PostgREST.
 * Keeps client-side validation, sorting, and per-user cache consistency across UI tabs.
 */
class EducationRecordsRepository(
    private val dataSource: EducationRecordsDataSource?
) {
    private val streams = ConcurrentHashMap<Pair<String, String>, MutableStateFlow<List<EducationRecordRow>>>()

    private fun streamFor(userId: String, kind: String): MutableStateFlow<List<EducationRecordRow>> =
        streams.getOrPut(userId to kind) { MutableStateFlow(emptyList()) }

    private fun observeKind(userId: String, kind: String): Flow<List<EducationRecordRow>> = flow {
        val cleanUserId = EducationRecordValidator.requireUserId(userId)
        val source = dataSource
        if (source == null) {
            emit(emptyList())
            return@flow
        }
        val state = streamFor(cleanUserId, kind)
        val rows = source.list(cleanUserId, kind)
        state.value = rows
        emitAll(state)
    }

    suspend fun refresh(userId: String, kind: String): Result<Unit> {
        return try {
            val cleanUserId = EducationRecordValidator.requireUserId(userId)
            val source = dataSource ?: return Result.failure(IllegalStateException(UNCONFIGURED_MESSAGE))
            streamFor(cleanUserId, kind).value = source.list(cleanUserId, kind)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to refresh $kind: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    suspend fun refreshAll(userId: String) {
        if (dataSource == null) return
        val cleanUserId = runCatching { EducationRecordValidator.requireUserId(userId) }.getOrNull() ?: return
        ALL_KINDS.forEach { kind ->
            refresh(cleanUserId, kind)
        }
    }

    // --- LESSON NOTES ---

    fun observeLessonNotes(userId: String): Flow<List<LessonNote>> =
        observeKind(userId, EducationRecordRow.KIND_LESSON_NOTE).map { rows ->
            rows.mapNotNull { it.decode() as? LessonNote }
                .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
        }

    suspend fun saveLessonNote(userId: String, note: LessonNote): Result<String> =
        saveValidated(userId) { cleanUid ->
            val validated = EducationRecordValidator.validateLessonNote(note, cleanUid)
            EducationRecordRow.from(validated)
        }

    suspend fun deleteLessonNote(userId: String, noteId: String): Result<Unit> =
        deleteRecord(userId, EducationRecordRow.KIND_LESSON_NOTE, noteId, "معرف المذكرة غير صالح")

    // --- ASSESSMENTS ---

    fun observeAssessments(userId: String): Flow<List<AssessmentDoc>> =
        observeKind(userId, EducationRecordRow.KIND_ASSESSMENT_DOC).map { rows ->
            rows.mapNotNull { it.decode() as? AssessmentDoc }
                .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
        }

    suspend fun saveAssessment(userId: String, assessment: AssessmentDoc): Result<String> =
        saveValidated(userId) { cleanUid ->
            val validated = EducationRecordValidator.validateAssessmentDoc(assessment, cleanUid)
            EducationRecordRow.from(validated)
        }

    suspend fun deleteAssessment(userId: String, assessmentId: String): Result<Unit> =
        deleteRecord(userId, EducationRecordRow.KIND_ASSESSMENT_DOC, assessmentId, "معرف الموضوع غير صالح")

    // --- CUSTOM EXERCISES ---

    fun observeCustomExercises(userId: String): Flow<List<CustomExercise>> =
        observeKind(userId, EducationRecordRow.KIND_CUSTOM_EXERCISE).map { rows ->
            rows.mapNotNull { it.decode() as? CustomExercise }
                .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
        }

    suspend fun saveCustomExercise(userId: String, exercise: CustomExercise): Result<String> =
        saveValidated(userId) { cleanUid ->
            val validated = EducationRecordValidator.validateCustomExercise(exercise, cleanUid)
            EducationRecordRow.from(validated)
        }

    suspend fun deleteCustomExercise(userId: String, exerciseId: String): Result<Unit> =
        deleteRecord(userId, EducationRecordRow.KIND_CUSTOM_EXERCISE, exerciseId, "معرف التمرين غير صالح")

    // --- PEDAGOGICAL LOGS ---

    fun observePedagogicalLogs(userId: String): Flow<List<PedagogicalLog>> =
        observeKind(userId, EducationRecordRow.KIND_PEDAGOGICAL_LOG).map { rows ->
            rows.mapNotNull { it.decode() as? PedagogicalLog }
                .sortedByDescending { it.sessionDate }
        }

    suspend fun savePedagogicalLog(userId: String, log: PedagogicalLog): Result<String> =
        saveValidated(userId) { cleanUid ->
            val validated = EducationRecordValidator.validatePedagogicalLog(log, cleanUid)
            EducationRecordRow.from(validated)
        }

    suspend fun deletePedagogicalLog(userId: String, logId: String): Result<Unit> =
        deleteRecord(userId, EducationRecordRow.KIND_PEDAGOGICAL_LOG, logId, "معرف الحصة غير صالح")

    // --- STUDENT GRADES ---

    fun observeStudentGrades(userId: String): Flow<List<StudentGrade>> =
        observeKind(userId, EducationRecordRow.KIND_STUDENT_GRADE).map { rows ->
            rows.mapNotNull { it.decode() as? StudentGrade }
                .sortedWith(compareBy<StudentGrade> { it.classGroup }.thenBy { it.studentName })
        }

    suspend fun saveStudentGrade(userId: String, grade: StudentGrade): Result<String> =
        saveValidated(userId) { cleanUid ->
            val validated = EducationRecordValidator.validateStudentGrade(grade, cleanUid)
            EducationRecordRow.from(validated)
        }

    suspend fun saveStudentGradesBatch(userId: String, grades: List<StudentGrade>): Result<Int> {
        return try {
            val cleanUserId = EducationRecordValidator.requireUserId(userId)
            val source = dataSource ?: return Result.failure(IllegalStateException(UNCONFIGURED_MESSAGE))
            val normalized = EducationRecordValidator.normalizeStudentGradesBatch(grades, cleanUserId)
            if (normalized.isEmpty()) return Result.success(0)

            val rows = normalized.map(EducationRecordRow::from)
            val savedCount = source.saveBatch(rows)
            refreshOrFallback(cleanUserId, EducationRecordRow.KIND_STUDENT_GRADE, source) { current ->
                mergeRows(current, rows)
            }
            Result.success(savedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving student grades batch: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    suspend fun deleteStudentGrade(userId: String, gradeId: String): Result<Unit> =
        deleteRecord(userId, EducationRecordRow.KIND_STUDENT_GRADE, gradeId, "معرف النقطة غير صالح")

    // --- TIMETABLE SLOTS ---

    fun observeTimetableSlots(userId: String): Flow<List<TimetableSlot>> =
        observeKind(userId, EducationRecordRow.KIND_TIMETABLE_SLOT).map { rows ->
            rows.mapNotNull { it.decode() as? TimetableSlot }
                .sortedWith(compareBy<TimetableSlot> { it.dayOfWeek }.thenBy { it.startTime })
        }

    suspend fun saveTimetableSlot(userId: String, slot: TimetableSlot): Result<String> =
        saveValidated(userId) { cleanUid ->
            val validated = EducationRecordValidator.validateTimetableSlot(slot, cleanUid)
            EducationRecordRow.from(validated)
        }

    suspend fun deleteTimetableSlot(userId: String, slotId: String): Result<Unit> =
        deleteRecord(userId, EducationRecordRow.KIND_TIMETABLE_SLOT, slotId, "معرف الحصة غير صالح")

    // --- ATTENDANCE RECORDS ---

    fun observeAttendanceRecords(userId: String): Flow<List<AttendanceRecord>> =
        observeKind(userId, EducationRecordRow.KIND_ATTENDANCE_RECORD).map { rows ->
            rows.mapNotNull { it.decode() as? AttendanceRecord }
                .sortedWith(compareBy<AttendanceRecord> { it.classGroup }.thenBy { it.studentName })
        }

    suspend fun saveAttendanceRecord(userId: String, record: AttendanceRecord): Result<String> =
        saveValidated(userId) { cleanUid ->
            val validated = EducationRecordValidator.validateAttendanceRecord(record, cleanUid)
            EducationRecordRow.from(validated)
        }

    suspend fun deleteAttendanceRecord(userId: String, recordId: String): Result<Unit> =
        deleteRecord(userId, EducationRecordRow.KIND_ATTENDANCE_RECORD, recordId, "معرف السجل غير صالح")

    private suspend inline fun saveValidated(
        userId: String,
        buildRow: (String) -> EducationRecordRow
    ): Result<String> {
        return try {
            val cleanUserId = EducationRecordValidator.requireUserId(userId)
            val row = buildRow(cleanUserId)
            val source = dataSource ?: return Result.failure(IllegalStateException(UNCONFIGURED_MESSAGE))
            val savedId = source.save(row)
            refreshOrFallback(cleanUserId, row.kind, source) { current ->
                mergeRows(current, listOf(row))
            }
            Result.success(savedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving education record: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    private suspend fun deleteRecord(
        userId: String,
        kind: String,
        recordId: String,
        blankIdMessage: String
    ): Result<Unit> {
        return try {
            val cleanUserId = EducationRecordValidator.requireUserId(userId)
            require(recordId.isNotBlank()) { blankIdMessage }
            val source = dataSource ?: return Result.failure(IllegalStateException(UNCONFIGURED_MESSAGE))
            source.delete(cleanUserId, recordId)
            refreshOrFallback(cleanUserId, kind, source) { current ->
                current.filterNot { it.id == recordId }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed deleting $kind: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        }
    }

    private suspend fun refreshOrFallback(
        userId: String,
        kind: String,
        source: EducationRecordsDataSource,
        fallbackTransform: (List<EducationRecordRow>) -> List<EducationRecordRow>
    ) {
        val state = streamFor(userId, kind)
        val refreshed = runCatching { source.list(userId, kind) }
        state.value = refreshed.getOrElse { fallbackTransform(state.value) }
    }

    private fun mergeRows(
        existing: List<EducationRecordRow>,
        saved: List<EducationRecordRow>
    ): List<EducationRecordRow> {
        val nowIso = Instant.now().toString()
        val updatedById = LinkedHashMap<String, EducationRecordRow>(existing.size + saved.size)
        existing.forEach { updatedById[it.id] = it }
        saved.forEach { row ->
            val prior = updatedById[row.id]
            updatedById[row.id] = row.copy(
                createdAt = row.createdAt ?: prior?.createdAt ?: nowIso,
                updatedAt = row.updatedAt ?: nowIso
            )
        }
        return updatedById.values.toList()
    }

    companion object {
        private const val TAG = "EducationRecordsRepo"
        const val UNCONFIGURED_MESSAGE =
            "إعدادات Supabase غير مكتملة (SUPABASE_URL / SUPABASE_ANON_KEY)."

        private val ALL_KINDS = listOf(
            EducationRecordRow.KIND_LESSON_NOTE,
            EducationRecordRow.KIND_CUSTOM_EXERCISE,
            EducationRecordRow.KIND_ASSESSMENT_DOC,
            EducationRecordRow.KIND_PEDAGOGICAL_LOG,
            EducationRecordRow.KIND_STUDENT_GRADE,
            EducationRecordRow.KIND_TIMETABLE_SLOT,
            EducationRecordRow.KIND_ATTENDANCE_RECORD
        )
    }
}
