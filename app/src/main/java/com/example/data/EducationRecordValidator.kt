package com.example.data

/**
 * Preserves the client-side validation and field normalization rules previously
 * enforced before Firestore writes so Supabase records satisfy identical constraints.
 */
object EducationRecordValidator {
    fun requireUserId(userId: String): String {
        val clean = userId.trim()
        require(clean.isNotEmpty()) { "يجب تسجيل الدخول أولاً." }
        return clean
    }

    fun validateLessonNote(note: LessonNote, userId: String): LessonNote {
        val cleanUserId = requireUserId(userId)
        val cleanDomain = note.domain.trim().ifBlank { "أنشطة عددية" }.take(80)
        val cleanSequence = note.sequenceTitle.trim().take(150)
        val cleanResource = note.resourceTitle.trim().take(180)
        require(cleanSequence.isNotEmpty()) { "يرجى إدخال عنوان المقطع التعليمي" }
        require(cleanResource.isNotEmpty()) { "يرجى إدخال عنوان المورد المعرفي" }

        return note.copy(
            id = note.id.trim(),
            userId = cleanUserId,
            level = MathLevel.fromCode(note.level).code,
            term = AcademicTerm.fromCode(note.term).code,
            domain = cleanDomain,
            sequenceTitle = cleanSequence,
            resourceTitle = cleanResource,
            noteNumber = note.noteNumber.trim().take(24),
            templateStyle = NoteTemplateStyle.fromCode(note.templateStyle).code,
            durationMinutes = note.durationMinutes.coerceIn(15L, 240L),
            targetCompetency = note.targetCompetency.trim().take(500),
            warmUpStage = note.warmUpStage.trim().take(2000),
            warmUpEval = note.warmUpEval.trim().take(1200),
            discoveryStage = note.discoveryStage.trim().take(4000),
            discoveryEval = note.discoveryEval.trim().take(1500),
            summaryStage = note.summaryStage.trim().take(4000),
            summaryEval = note.summaryEval.trim().take(1500),
            applicationStage = note.applicationStage.trim().take(4000),
            applicationEval = note.applicationEval.trim().take(1500),
            expectedDifficulties = note.expectedDifficulties.trim().take(2000),
            teachingTools = note.teachingTools.trim().take(1000),
            pedagogicalNotes = note.pedagogicalNotes.trim().take(1500)
        )
    }

    fun validateAssessmentDoc(assessment: AssessmentDoc, userId: String): AssessmentDoc {
        val cleanUserId = requireUserId(userId)
        val cleanTitle = assessment.title.trim().take(160)
        require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان الموضوع" }

        val cleanExercises = assessment.exercises
            .filter { it.statement.isNotBlank() }
            .take(12)
            .map { item ->
                item.copy(
                    title = item.title.trim(),
                    points = item.points.coerceIn(1L, 20L),
                    statement = item.statement.trim(),
                    solution = item.solution.trim()
                )
            }
        require(cleanExercises.isNotEmpty()) { "يرجى إضافة تمرين واحد على الأقل" }

        val computedPoints = cleanExercises.sumOf { it.points }.coerceIn(1L, 40L)
        return assessment.copy(
            id = assessment.id.trim(),
            userId = cleanUserId,
            title = cleanTitle,
            docType = AssessmentType.fromCode(assessment.docType).code,
            level = MathLevel.fromCode(assessment.level).code,
            term = AcademicTerm.fromCode(assessment.term).code,
            durationLabel = assessment.durationLabel.trim().ifBlank { "1 ساعة" }.take(40),
            totalPoints = computedPoints,
            exercises = cleanExercises
        )
    }

    fun validateCustomExercise(exercise: CustomExercise, userId: String): CustomExercise {
        val cleanUserId = requireUserId(userId)
        val cleanTitle = exercise.title.trim().take(120)
        val cleanStatement = exercise.statement.trim().take(4000)
        require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان التمرين" }
        require(cleanStatement.isNotEmpty()) { "يرجى إدخال نص التمرين" }

        return exercise.copy(
            id = exercise.id.trim(),
            userId = cleanUserId,
            level = MathLevel.fromCode(exercise.level).code,
            term = AcademicTerm.fromCode(exercise.term).code,
            domain = exercise.domain.trim().ifBlank { "أنشطة عددية" }.take(80),
            difficulty = ExerciseDifficulty.fromCode(exercise.difficulty).code,
            title = cleanTitle,
            points = exercise.points.coerceIn(1L, 20L),
            statement = cleanStatement,
            solution = exercise.solution.trim().take(4000)
        )
    }

    fun validatePedagogicalLog(log: PedagogicalLog, userId: String): PedagogicalLog {
        val cleanUserId = requireUserId(userId)
        val cleanClass = log.classGroup.trim().take(40)
        val cleanDate = log.sessionDate.trim().take(30)
        val cleanTitle = log.lessonTitle.trim().take(200)
        require(cleanClass.isNotEmpty()) { "يرجى إدخال رمز القسم (مثلاً 4م1)" }
        require(cleanDate.isNotEmpty()) { "يرجى تحديد تاريخ الحصة" }
        require(cleanTitle.isNotEmpty()) { "يرجى إدخال عنوان الدرس أو النشاط" }

        return log.copy(
            id = log.id.trim(),
            userId = cleanUserId,
            classGroup = cleanClass,
            level = MathLevel.fromCode(log.level).code,
            sessionDate = cleanDate,
            activityType = LogActivityType.fromCode(log.activityType).code,
            lessonTitle = cleanTitle,
            homeworkNote = log.homeworkNote.trim().take(500),
            observation = log.observation.trim().take(1000)
        )
    }

    fun validateStudentGrade(grade: StudentGrade, userId: String): StudentGrade {
        val cleanUserId = requireUserId(userId)
        val cleanClass = grade.classGroup.trim().take(40)
        val cleanName = grade.studentName.trim().take(100)
        require(cleanClass.isNotEmpty()) { "يرجى إدخال رمز القسم (مثلاً 4م1)" }
        require(cleanName.isNotEmpty()) { "يرجى إدخال اسم ولقب التلميذ" }

        return grade.copy(
            id = grade.id.trim(),
            userId = cleanUserId,
            classGroup = cleanClass,
            level = MathLevel.fromCode(grade.level).code,
            term = AcademicTerm.fromCode(grade.term).code,
            studentName = cleanName,
            continuousEval = sanitizeScore(grade.continuousEval),
            testScore = sanitizeScore(grade.testScore),
            examScore = sanitizeScore(grade.examScore),
            observation = grade.observation.trim().take(300)
        )
    }

    fun normalizeStudentGradesBatch(grades: List<StudentGrade>, userId: String): List<StudentGrade> {
        val cleanUserId = requireUserId(userId)
        return grades.take(120).mapNotNull { grade ->
            val cleanName = grade.studentName.trim().take(100)
            if (cleanName.isEmpty()) {
                null
            } else {
                val cleanClass = grade.classGroup.trim().ifBlank { "4م1" }.take(40)
                grade.copy(
                    id = grade.id.trim(),
                    userId = cleanUserId,
                    classGroup = cleanClass,
                    level = MathLevel.fromCode(grade.level).code,
                    term = AcademicTerm.fromCode(grade.term).code,
                    studentName = cleanName,
                    continuousEval = sanitizeScore(grade.continuousEval),
                    testScore = sanitizeScore(grade.testScore),
                    examScore = sanitizeScore(grade.examScore),
                    observation = grade.observation.trim().take(300)
                )
            }
        }
    }

    fun validateTimetableSlot(slot: TimetableSlot, userId: String): TimetableSlot {
        val cleanUserId = requireUserId(userId)
        val cleanClass = slot.classGroup.trim().take(40)
        val cleanStart = slot.startTime.trim().take(15)
        val cleanEnd = slot.endTime.trim().take(15)
        require(cleanClass.isNotEmpty()) { "يرجى إدخال رمز القسم (مثلاً 4م1)" }
        require(cleanStart.isNotEmpty() && cleanEnd.isNotEmpty()) { "يرجى تحديد وقت الحصة" }

        return slot.copy(
            id = slot.id.trim(),
            userId = cleanUserId,
            dayOfWeek = slot.dayOfWeek.coerceIn(0L, 4L),
            startTime = cleanStart,
            endTime = cleanEnd,
            classGroup = cleanClass,
            level = MathLevel.fromCode(slot.level).code,
            room = slot.room.trim().take(40),
            linkedNoteId = slot.linkedNoteId.trim().take(128),
            linkedNoteTitle = slot.linkedNoteTitle.trim().take(180)
        )
    }

    fun validateAttendanceRecord(record: AttendanceRecord, userId: String): AttendanceRecord {
        val cleanUserId = requireUserId(userId)
        val cleanClass = record.classGroup.trim().take(40)
        val cleanName = record.studentName.trim().take(100)
        require(cleanClass.isNotEmpty()) { "يرجى إدخال رمز القسم (مثلاً 4م1)" }
        require(cleanName.isNotEmpty()) { "يرجى إدخال اسم ولقب التلميذ" }

        return record.copy(
            id = record.id.trim(),
            userId = cleanUserId,
            classGroup = cleanClass,
            level = MathLevel.fromCode(record.level).code,
            term = AcademicTerm.fromCode(record.term).code,
            studentName = cleanName,
            absencesCount = record.absencesCount.coerceIn(0L, 60L),
            latesCount = record.latesCount.coerceIn(0L, 60L),
            participationPoints = record.participationPoints.coerceIn(0L, 20L),
            behaviorScore = record.behaviorScore.coerceIn(0L, 20L),
            lastSessionDate = record.lastSessionDate.trim().take(30),
            note = record.note.trim().take(300)
        )
    }

    private fun sanitizeScore(value: Double): Double =
        if (value.isNaN() || value.isInfinite()) 0.0 else value.coerceIn(0.0, 20.0)
}
