package com.example.data

import org.json.JSONArray
import org.json.JSONObject

/** JSON representation of educational records. Server timestamps are managed separately. */
object EducationRecordJson {
    fun encodeExerciseItem(value: ExerciseItem): JSONObject = JSONObject().apply {
        put("title", value.title)
        put("points", value.points)
        put("statement", value.statement)
        put("solution", value.solution)
    }

    fun decodeExerciseItem(json: JSONObject): ExerciseItem {
        val defaults = ExerciseItem()
        return defaults.copy(
            title = if (json.isNull("title")) defaults.title else json.optString("title", defaults.title),
            points = if (json.isNull("points")) defaults.points else json.optLong("points", defaults.points),
            statement = if (json.isNull("statement")) defaults.statement else json.optString("statement", defaults.statement),
            solution = if (json.isNull("solution")) defaults.solution else json.optString("solution", defaults.solution)
        )
    }

    fun encodeLessonNote(value: LessonNote): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("userId", value.userId)
        put("level", value.level)
        put("term", value.term)
        put("domain", value.domain)
        put("sequenceTitle", value.sequenceTitle)
        put("resourceTitle", value.resourceTitle)
        put("noteNumber", value.noteNumber)
        put("templateStyle", value.templateStyle)
        put("durationMinutes", value.durationMinutes)
        put("targetCompetency", value.targetCompetency)
        put("warmUpStage", value.warmUpStage)
        put("warmUpEval", value.warmUpEval)
        put("discoveryStage", value.discoveryStage)
        put("discoveryEval", value.discoveryEval)
        put("summaryStage", value.summaryStage)
        put("summaryEval", value.summaryEval)
        put("applicationStage", value.applicationStage)
        put("applicationEval", value.applicationEval)
        put("expectedDifficulties", value.expectedDifficulties)
        put("teachingTools", value.teachingTools)
        put("pedagogicalNotes", value.pedagogicalNotes)
    }

    fun decodeLessonNote(json: JSONObject): LessonNote {
        val defaults = LessonNote()
        return defaults.copy(
            id = if (json.isNull("id")) defaults.id else json.optString("id", defaults.id),
            userId = if (json.isNull("userId")) defaults.userId else json.optString("userId", defaults.userId),
            level = if (json.isNull("level")) defaults.level else json.optString("level", defaults.level),
            term = if (json.isNull("term")) defaults.term else json.optString("term", defaults.term),
            domain = if (json.isNull("domain")) defaults.domain else json.optString("domain", defaults.domain),
            sequenceTitle = if (json.isNull("sequenceTitle")) defaults.sequenceTitle else json.optString("sequenceTitle", defaults.sequenceTitle),
            resourceTitle = if (json.isNull("resourceTitle")) defaults.resourceTitle else json.optString("resourceTitle", defaults.resourceTitle),
            noteNumber = if (json.isNull("noteNumber")) defaults.noteNumber else json.optString("noteNumber", defaults.noteNumber),
            templateStyle = if (json.isNull("templateStyle")) defaults.templateStyle else json.optString("templateStyle", defaults.templateStyle),
            durationMinutes = if (json.isNull("durationMinutes")) defaults.durationMinutes else json.optLong("durationMinutes", defaults.durationMinutes),
            targetCompetency = if (json.isNull("targetCompetency")) defaults.targetCompetency else json.optString("targetCompetency", defaults.targetCompetency),
            warmUpStage = if (json.isNull("warmUpStage")) defaults.warmUpStage else json.optString("warmUpStage", defaults.warmUpStage),
            warmUpEval = if (json.isNull("warmUpEval")) defaults.warmUpEval else json.optString("warmUpEval", defaults.warmUpEval),
            discoveryStage = if (json.isNull("discoveryStage")) defaults.discoveryStage else json.optString("discoveryStage", defaults.discoveryStage),
            discoveryEval = if (json.isNull("discoveryEval")) defaults.discoveryEval else json.optString("discoveryEval", defaults.discoveryEval),
            summaryStage = if (json.isNull("summaryStage")) defaults.summaryStage else json.optString("summaryStage", defaults.summaryStage),
            summaryEval = if (json.isNull("summaryEval")) defaults.summaryEval else json.optString("summaryEval", defaults.summaryEval),
            applicationStage = if (json.isNull("applicationStage")) defaults.applicationStage else json.optString("applicationStage", defaults.applicationStage),
            applicationEval = if (json.isNull("applicationEval")) defaults.applicationEval else json.optString("applicationEval", defaults.applicationEval),
            expectedDifficulties = if (json.isNull("expectedDifficulties")) defaults.expectedDifficulties else json.optString("expectedDifficulties", defaults.expectedDifficulties),
            teachingTools = if (json.isNull("teachingTools")) defaults.teachingTools else json.optString("teachingTools", defaults.teachingTools),
            pedagogicalNotes = if (json.isNull("pedagogicalNotes")) defaults.pedagogicalNotes else json.optString("pedagogicalNotes", defaults.pedagogicalNotes)
        )
    }

    fun encodeCustomExercise(value: CustomExercise): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("userId", value.userId)
        put("level", value.level)
        put("term", value.term)
        put("domain", value.domain)
        put("difficulty", value.difficulty)
        put("title", value.title)
        put("points", value.points)
        put("statement", value.statement)
        put("solution", value.solution)
    }

    fun decodeCustomExercise(json: JSONObject): CustomExercise {
        val defaults = CustomExercise()
        return defaults.copy(
            id = if (json.isNull("id")) defaults.id else json.optString("id", defaults.id),
            userId = if (json.isNull("userId")) defaults.userId else json.optString("userId", defaults.userId),
            level = if (json.isNull("level")) defaults.level else json.optString("level", defaults.level),
            term = if (json.isNull("term")) defaults.term else json.optString("term", defaults.term),
            domain = if (json.isNull("domain")) defaults.domain else json.optString("domain", defaults.domain),
            difficulty = if (json.isNull("difficulty")) defaults.difficulty else json.optString("difficulty", defaults.difficulty),
            title = if (json.isNull("title")) defaults.title else json.optString("title", defaults.title),
            points = if (json.isNull("points")) defaults.points else json.optLong("points", defaults.points),
            statement = if (json.isNull("statement")) defaults.statement else json.optString("statement", defaults.statement),
            solution = if (json.isNull("solution")) defaults.solution else json.optString("solution", defaults.solution)
        )
    }

    fun encodeAssessmentDoc(value: AssessmentDoc): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("userId", value.userId)
        put("title", value.title)
        put("docType", value.docType)
        put("level", value.level)
        put("term", value.term)
        put("durationLabel", value.durationLabel)
        put("totalPoints", value.totalPoints)
        put("exercises", JSONArray().apply { value.exercises.forEach { put(encodeExerciseItem(it)) } })
    }

    fun decodeAssessmentDoc(json: JSONObject): AssessmentDoc {
        val defaults = AssessmentDoc()
        return defaults.copy(
            id = if (json.isNull("id")) defaults.id else json.optString("id", defaults.id),
            userId = if (json.isNull("userId")) defaults.userId else json.optString("userId", defaults.userId),
            title = if (json.isNull("title")) defaults.title else json.optString("title", defaults.title),
            docType = if (json.isNull("docType")) defaults.docType else json.optString("docType", defaults.docType),
            level = if (json.isNull("level")) defaults.level else json.optString("level", defaults.level),
            term = if (json.isNull("term")) defaults.term else json.optString("term", defaults.term),
            durationLabel = if (json.isNull("durationLabel")) defaults.durationLabel else json.optString("durationLabel", defaults.durationLabel),
            totalPoints = if (json.isNull("totalPoints")) defaults.totalPoints else json.optLong("totalPoints", defaults.totalPoints),
            exercises = json.optJSONArray("exercises")?.let { array ->
                (0 until array.length()).mapNotNull { index -> array.optJSONObject(index)?.let(::decodeExerciseItem) }
            } ?: defaults.exercises
        )
    }

    fun encodePedagogicalLog(value: PedagogicalLog): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("userId", value.userId)
        put("classGroup", value.classGroup)
        put("level", value.level)
        put("sessionDate", value.sessionDate)
        put("activityType", value.activityType)
        put("lessonTitle", value.lessonTitle)
        put("homeworkNote", value.homeworkNote)
        put("observation", value.observation)
    }

    fun decodePedagogicalLog(json: JSONObject): PedagogicalLog {
        val defaults = PedagogicalLog()
        return defaults.copy(
            id = if (json.isNull("id")) defaults.id else json.optString("id", defaults.id),
            userId = if (json.isNull("userId")) defaults.userId else json.optString("userId", defaults.userId),
            classGroup = if (json.isNull("classGroup")) defaults.classGroup else json.optString("classGroup", defaults.classGroup),
            level = if (json.isNull("level")) defaults.level else json.optString("level", defaults.level),
            sessionDate = if (json.isNull("sessionDate")) defaults.sessionDate else json.optString("sessionDate", defaults.sessionDate),
            activityType = if (json.isNull("activityType")) defaults.activityType else json.optString("activityType", defaults.activityType),
            lessonTitle = if (json.isNull("lessonTitle")) defaults.lessonTitle else json.optString("lessonTitle", defaults.lessonTitle),
            homeworkNote = if (json.isNull("homeworkNote")) defaults.homeworkNote else json.optString("homeworkNote", defaults.homeworkNote),
            observation = if (json.isNull("observation")) defaults.observation else json.optString("observation", defaults.observation)
        )
    }

    fun encodeStudentGrade(value: StudentGrade): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("userId", value.userId)
        put("classGroup", value.classGroup)
        put("level", value.level)
        put("term", value.term)
        put("studentName", value.studentName)
        put("continuousEval", value.continuousEval)
        put("testScore", value.testScore)
        put("examScore", value.examScore)
        put("observation", value.observation)
    }

    fun decodeStudentGrade(json: JSONObject): StudentGrade {
        val defaults = StudentGrade()
        return defaults.copy(
            id = if (json.isNull("id")) defaults.id else json.optString("id", defaults.id),
            userId = if (json.isNull("userId")) defaults.userId else json.optString("userId", defaults.userId),
            classGroup = if (json.isNull("classGroup")) defaults.classGroup else json.optString("classGroup", defaults.classGroup),
            level = if (json.isNull("level")) defaults.level else json.optString("level", defaults.level),
            term = if (json.isNull("term")) defaults.term else json.optString("term", defaults.term),
            studentName = if (json.isNull("studentName")) defaults.studentName else json.optString("studentName", defaults.studentName),
            continuousEval = optFiniteDouble(json, "continuousEval", defaults.continuousEval),
            testScore = optFiniteDouble(json, "testScore", defaults.testScore),
            examScore = optFiniteDouble(json, "examScore", defaults.examScore),
            observation = if (json.isNull("observation")) defaults.observation else json.optString("observation", defaults.observation)
        )
    }

    fun encodeTimetableSlot(value: TimetableSlot): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("userId", value.userId)
        put("dayOfWeek", value.dayOfWeek)
        put("startTime", value.startTime)
        put("endTime", value.endTime)
        put("classGroup", value.classGroup)
        put("level", value.level)
        put("room", value.room)
        put("linkedNoteId", value.linkedNoteId)
        put("linkedNoteTitle", value.linkedNoteTitle)
    }

    fun decodeTimetableSlot(json: JSONObject): TimetableSlot {
        val defaults = TimetableSlot()
        return defaults.copy(
            id = if (json.isNull("id")) defaults.id else json.optString("id", defaults.id),
            userId = if (json.isNull("userId")) defaults.userId else json.optString("userId", defaults.userId),
            dayOfWeek = if (json.isNull("dayOfWeek")) defaults.dayOfWeek else json.optLong("dayOfWeek", defaults.dayOfWeek),
            startTime = if (json.isNull("startTime")) defaults.startTime else json.optString("startTime", defaults.startTime),
            endTime = if (json.isNull("endTime")) defaults.endTime else json.optString("endTime", defaults.endTime),
            classGroup = if (json.isNull("classGroup")) defaults.classGroup else json.optString("classGroup", defaults.classGroup),
            level = if (json.isNull("level")) defaults.level else json.optString("level", defaults.level),
            room = if (json.isNull("room")) defaults.room else json.optString("room", defaults.room),
            linkedNoteId = if (json.isNull("linkedNoteId")) defaults.linkedNoteId else json.optString("linkedNoteId", defaults.linkedNoteId),
            linkedNoteTitle = if (json.isNull("linkedNoteTitle")) defaults.linkedNoteTitle else json.optString("linkedNoteTitle", defaults.linkedNoteTitle)
        )
    }

    fun encodeAttendanceRecord(value: AttendanceRecord): JSONObject = JSONObject().apply {
        put("id", value.id)
        put("userId", value.userId)
        put("classGroup", value.classGroup)
        put("level", value.level)
        put("term", value.term)
        put("studentName", value.studentName)
        put("absencesCount", value.absencesCount)
        put("latesCount", value.latesCount)
        put("participationPoints", value.participationPoints)
        put("behaviorScore", value.behaviorScore)
        put("lastSessionDate", value.lastSessionDate)
        put("note", value.note)
    }

    fun decodeAttendanceRecord(json: JSONObject): AttendanceRecord {
        val defaults = AttendanceRecord()
        return defaults.copy(
            id = if (json.isNull("id")) defaults.id else json.optString("id", defaults.id),
            userId = if (json.isNull("userId")) defaults.userId else json.optString("userId", defaults.userId),
            classGroup = if (json.isNull("classGroup")) defaults.classGroup else json.optString("classGroup", defaults.classGroup),
            level = if (json.isNull("level")) defaults.level else json.optString("level", defaults.level),
            term = if (json.isNull("term")) defaults.term else json.optString("term", defaults.term),
            studentName = if (json.isNull("studentName")) defaults.studentName else json.optString("studentName", defaults.studentName),
            absencesCount = if (json.isNull("absencesCount")) defaults.absencesCount else json.optLong("absencesCount", defaults.absencesCount),
            latesCount = if (json.isNull("latesCount")) defaults.latesCount else json.optLong("latesCount", defaults.latesCount),
            participationPoints = if (json.isNull("participationPoints")) defaults.participationPoints else json.optLong("participationPoints", defaults.participationPoints),
            behaviorScore = if (json.isNull("behaviorScore")) defaults.behaviorScore else json.optLong("behaviorScore", defaults.behaviorScore),
            lastSessionDate = if (json.isNull("lastSessionDate")) defaults.lastSessionDate else json.optString("lastSessionDate", defaults.lastSessionDate),
            note = if (json.isNull("note")) defaults.note else json.optString("note", defaults.note)
        )
    }

    private fun optFiniteDouble(json: JSONObject, key: String, fallback: Double): Double {
        if (json.isNull(key)) return fallback
        val parsed = json.optDouble(key, fallback)
        return if (parsed.isNaN() || parsed.isInfinite()) fallback else parsed
    }
}
