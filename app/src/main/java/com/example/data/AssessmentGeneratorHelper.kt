package com.example.data

object AssessmentGeneratorHelper {

    data class GenerationConfig(
        val level: MathLevel,
        val term: AcademicTerm,
        val docType: AssessmentType,
        val exerciseCount: Int = 3,
        val includeIntegrationSituation: Boolean = true,
        val includeCustomExercises: Boolean = true,
        val includeBuiltInBank: Boolean = true,
        val preferredDifficulty: ExerciseDifficulty? = null,
        val titleOverride: String = ""
    )

    private val ordinalNames = listOf(
        "الأول", "الثاني", "الثالث", "الرابع", "الخامس",
        "السادس", "السابع", "الثامن", "التاسع", "العاشر"
    )

    fun generateCorrectedAssessment(
        config: GenerationConfig,
        customExercises: List<CustomExercise>,
        seed: Int = 0
    ): AssessmentDoc {
        val candidates = mutableListOf<ExerciseItem>()

        if (config.includeCustomExercises) {
            val matchingCustom = customExercises
                .filter { it.level == config.level.code }
                .sortedWith(
                    compareByDescending<CustomExercise> { it.term == config.term.code }
                        .thenByDescending { config.preferredDifficulty != null && it.difficulty == config.preferredDifficulty.code }
                        .thenByDescending { it.solution.isNotBlank() }
                )
            matchingCustom.forEach { ce ->
                candidates += ce.toExerciseItem()
            }
        }

        if (config.includeBuiltInBank) {
            val bankExact = AlgerianCurriculumCatalog.exerciseBank
                .filter { it.level == config.level }
                .sortedByDescending { it.term == config.term }
                .map { it.item }
            val hwExact = IntegrationAndHomeworkCatalog.homeworkExerciseBank
                .filter { it.level == config.level }
                .sortedByDescending { entry ->
                    when (config.preferredDifficulty) {
                        ExerciseDifficulty.EASY -> entry.difficulty == HomeworkDifficulty.BASIC
                        ExerciseDifficulty.MEDIUM -> entry.difficulty == HomeworkDifficulty.INTERMEDIATE
                        ExerciseDifficulty.HARD -> entry.difficulty == HomeworkDifficulty.CHALLENGE
                        null -> true
                    }
                }
                .map { it.item }
            candidates += bankExact
            candidates += hwExact
        }

        // Deduplicate by statement prefix
        val uniquePool = candidates
            .filter { it.statement.isNotBlank() }
            .distinctBy { it.statement.trim().take(80) }

        val rotatedPool = if (uniquePool.isNotEmpty() && seed != 0) {
            val shift = ((seed % uniquePool.size) + uniquePool.size) % uniquePool.size
            uniquePool.drop(shift) + uniquePool.take(shift)
        } else {
            uniquePool
        }

        val targetRegularCount = if (config.includeIntegrationSituation && config.exerciseCount >= 2) {
            (config.exerciseCount - 1).coerceIn(1, 8)
        } else {
            config.exerciseCount.coerceIn(1, 8)
        }

        val pickedRegular = rotatedPool.take(targetRegularCount).toMutableList()

        // If chosen level has too few exercises in enabled sources, top up gently with remaining built-in items
        if (pickedRegular.isEmpty()) {
            val fallback = AlgerianCurriculumCatalog.exerciseBank.firstOrNull { it.level == config.level }?.item
                ?: IntegrationAndHomeworkCatalog.homeworkExerciseBank.firstOrNull { it.level == config.level }?.item
                ?: AlgerianCurriculumCatalog.exerciseBank.first().item
            pickedRegular += fallback
        }

        val finalExercises = mutableListOf<ExerciseItem>()
        pickedRegular.forEachIndexed { idx, ex ->
            val ord = ordinalNames.getOrNull(idx) ?: "${idx + 1}"
            val cleanBaseTitle = ex.title
                .substringAfter("(", "")
                .substringBefore(")", "")
                .trim()
            val formattedTitle = if (cleanBaseTitle.isNotBlank()) {
                "التمرين $ord ($cleanBaseTitle)"
            } else {
                "التمرين $ord"
            }
            finalExercises += ex.copy(title = formattedTitle)
        }

        var hasIntegration = false
        if (config.includeIntegrationSituation) {
            val levelSituations = IntegrationAndHomeworkCatalog.integrationSituations
                .filter { it.level == config.level }
                .sortedByDescending { it.term == config.term }
            val sit = if (levelSituations.isNotEmpty()) {
                levelSituations[((seed % levelSituations.size) + levelSituations.size) % levelSituations.size]
            } else null

            if (sit != null) {
                val rubricBlock = buildString {
                    appendLine("شبكة التقويم ومعايير التصحيح:")
                    sit.rubric.forEach { r ->
                        appendLine("• ${r.criterionName}: ${r.indicator}")
                    }
                }.trim()
                finalExercises += ExerciseItem(
                    title = "الوضعية الإدماجية (${sit.title})",
                    points = 8L,
                    statement = "${sit.contextStatement}\n\nالتعليمات:\n${sit.instructions}\n\n$rubricBlock",
                    solution = "${sit.modelSolution}\n\n$rubricBlock"
                )
                hasIntegration = true
            }
        }

        // Balance points neatly to 20 points total
        val balanced = balancePointsToTwenty(finalExercises, hasIntegration)

        val defaultTitle = config.titleOverride.trim().ifBlank {
            "${config.docType.arabicLabel} في الرياضيات — ${config.term.arabicLabel} (${config.level.shortLabel})"
        }

        return AssessmentDoc(
            title = defaultTitle,
            docType = config.docType.code,
            level = config.level.code,
            term = config.term.code,
            durationLabel = config.docType.defaultDuration,
            totalPoints = balanced.sumOf { it.points }.coerceIn(1L, 40L),
            exercises = balanced
        )
    }

    private fun balancePointsToTwenty(
        exercises: List<ExerciseItem>,
        lastIsIntegration: Boolean
    ): List<ExerciseItem> {
        if (exercises.isEmpty()) return exercises
        if (exercises.size == 1) {
            return listOf(exercises.first().copy(points = 20L))
        }
        val integrationPts = if (lastIsIntegration) 8L else 0L
        val regularCount = if (lastIsIntegration) exercises.size - 1 else exercises.size
        val remainingPts = (20L - integrationPts).coerceAtLeast(regularCount.toLong())
        val base = remainingPts / regularCount
        val extra = (remainingPts % regularCount).toInt()

        return exercises.mapIndexed { idx, ex ->
            val pts = if (lastIsIntegration && idx == exercises.lastIndex) {
                integrationPts
            } else {
                base + if (idx < extra) 1L else 0L
            }
            ex.copy(points = pts.coerceIn(1L, 20L))
        }
    }
}
