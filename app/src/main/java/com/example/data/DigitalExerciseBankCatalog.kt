package com.example.data

enum class ExerciseBankDomain(
    val code: String,
    val shortLabel: String,
    val fullLabel: String
) {
    NUMBERS("NUMBERS", "أعداد", "أنشطة عددية وجبر"),
    GEOMETRY("GEOMETRY", "هندسة", "أنشطة هندسية"),
    FUNCTIONS("FUNCTIONS", "دوال ومعطيات", "دوال وتنظيم معطيات");

    companion object {
        fun fromCode(raw: String): ExerciseBankDomain =
            entries.firstOrNull { it.code == raw } ?: NUMBERS

        fun classify(rawDomain: String, topicAndText: String): ExerciseBankDomain {
            val d = rawDomain.trim()
            val t = topicAndText.lowercase()
            return when {
                d.contains("هندس") -> GEOMETRY
                d.contains("دوال") || d.contains("معطيات") || d.contains("دلال") || d.contains("تناسب") || d.contains("إحصاء") -> FUNCTIONS
                d.contains("عدد") || d.contains("حساب") || d.contains("جبر") -> NUMBERS
                t.contains("طالس") || t.contains("فيثاغورس") || t.contains("مثلث") || t.contains("دائرة") ||
                    t.contains("زاوية") || t.contains("مستقيم") || t.contains("توازي") || t.contains("تعامد") ||
                    t.contains("أشعة") || t.contains("انسحاب") || t.contains("تناظر") || t.contains("مساحة") ||
                    t.contains("cos") || t.contains("sin") || t.contains("tan") || t.contains("مربع") ||
                    t.contains("رباعي") || t.contains("موشور") || t.contains("أسطوانة") -> GEOMETRY
                t.contains("دالة") || t.contains("دوال") || t.contains("خطية") || t.contains("تآلفية") ||
                    t.contains("تناسب") || t.contains("مقياس") || t.contains("نسبة مئوية") || t.contains("إحصاء") ||
                    t.contains("وسيط") || t.contains("متوسط") || t.contains("تكرار") || t.contains("مخطط") ||
                    t.contains("f(x)") || t.contains("g(x)") || t.contains("تمثيل بياني") -> FUNCTIONS
                else -> NUMBERS
            }
        }
    }
}

enum class ExerciseBankSource(val arabicLabel: String) {
    ALL("الكل"),
    BUILTIN("بنك المنهاج"),
    CUSTOM("تماريني المخصصة")
}

data class UnifiedBankExercise(
    val id: String,
    val level: MathLevel,
    val term: AcademicTerm,
    val domain: ExerciseBankDomain,
    val difficulty: ExerciseDifficulty,
    val title: String,
    val topicTag: String,
    val item: ExerciseItem,
    val isCustom: Boolean,
    val customSource: CustomExercise? = null
)

object DigitalExerciseBankCatalog {

    val quickSearchKeywords: List<String> = listOf(
        "PGCD", "جذور", "كسور", "متطابقات", "طالس", "فيثاغورس", "cos", "دالة", "تناسبية", "إحصاء", "أشعة"
    )

    private val supplementalBankExercises: List<UnifiedBankExercise> = listOf(
        // 1AM Functions & Data
        UnifiedBankExercise(
            id = "dig_1am_fn_1",
            level = MathLevel.AM1,
            term = AcademicTerm.T2,
            domain = ExerciseBankDomain.FUNCTIONS,
            difficulty = ExerciseDifficulty.EASY,
            title = "جدول تناسبية ومقياس رسم",
            topicTag = "التناسبية",
            item = ExerciseItem(
                title = "التناسبية ومعامل التناسبية",
                points = 5L,
                statement = "يباع 3 kg من البرتقال بـ 450 دج.\n1) احسب معامل التناسبية.\n2) احسب ثمن 5 kg ثم ثمن 8 kg من نفس البرتقال.\n3) ما هي الكتلة التي يمكن شراؤها بمبلغ 1050 دج؟",
                solution = "1) معامل التناسبية: 450 ÷ 3 = 150 دج/kg.\n2) ثمن 5 kg: 5 × 150 = 750 دج. ثمن 8 kg: 8 × 150 = 1200 دج.\n3) الكتلة: 1050 ÷ 150 = 7 kg."
            ),
            isCustom = false
        ),
        UnifiedBankExercise(
            id = "dig_1am_fn_2",
            level = MathLevel.AM1,
            term = AcademicTerm.T3,
            domain = ExerciseBankDomain.FUNCTIONS,
            difficulty = ExerciseDifficulty.MEDIUM,
            title = "قراءة جدول وتنظيم معطيات",
            topicTag = "تنظيم معطيات",
            item = ExerciseItem(
                title = "تنظيم معطيات إحصائية",
                points = 4L,
                statement = "سُئل 20 تلميذاً عن رياضتهم المفضلة فكانت النتائج:\n• كرة القدم: 9 تلاميذ.\n• كرة السلة: 5 تلاميذ.\n• السباحة: 4 تلاميذ.\n• ألعاب القوى: الباقي.\n1) احسب عدد تلاميذ ألعاب القوى.\n2) احسب النسبة المئوية للتلاميذ الذين يفضلون كرة القدم.",
                solution = "1) عدد تلاميذ ألعاب القوى: 20 - (9 + 5 + 4) = 2 تلميذان.\n2) النسبة المئوية لكرة القدم: (9 ÷ 20) × 100 = 45%."
            ),
            isCustom = false
        ),
        // 2AM Functions & Data
        UnifiedBankExercise(
            id = "dig_2am_fn_1",
            level = MathLevel.AM2,
            term = AcademicTerm.T3,
            domain = ExerciseBankDomain.FUNCTIONS,
            difficulty = ExerciseDifficulty.MEDIUM,
            title = "النسبة المئوية والتخفيض",
            topicTag = "نسبة مئوية وتناسبية",
            item = ExerciseItem(
                title = "النسبة المئوية في الحياة اليومية",
                points = 5L,
                statement = "ثمن دراجة هوائية هو 18000 دج. خفّض صاحب المحل ثمنها بنسبة 15%.\n1) احسب قيمة التخفيض.\n2) احسب الثمن الجديد للدراجة بعد التخفيض.",
                solution = "1) قيمة التخفيض: (18000 × 15) ÷ 100 = 2700 دج.\n2) الثمن الجديد: 18000 - 2700 = 15300 دج."
            ),
            isCustom = false
        ),
        // 3AM Functions & Data
        UnifiedBankExercise(
            id = "dig_3am_fn_1",
            level = MathLevel.AM3,
            term = AcademicTerm.T3,
            domain = ExerciseBankDomain.FUNCTIONS,
            difficulty = ExerciseDifficulty.MEDIUM,
            title = "التكرار النسبي والمتوسط المتوازن",
            topicTag = "إحصاء ومتوسط متوازن",
            item = ExerciseItem(
                title = "السلسلة الإحصائية والمتوسط المتوازن",
                points = 6L,
                statement = "تحصل قسم في فرض الرياضيات على النتائج الآتية:\n• العلامة 8 (التكرار: 4)\n• العلامة 11 (التكرار: 6)\n• العلامة 14 (التكرار: 8)\n• العلامة 17 (التكرار: 2)\n1) احسب التكرار الكلي للقسم.\n2) احسب المتوسط المتوازن لهذا الفرض.",
                solution = "1) التكرار الكلي: 4 + 6 + 8 + 2 = 20 تلميذاً.\n2) المتوسط: (8×4 + 11×6 + 14×8 + 17×2) ÷ 20 = (32 + 66 + 112 + 34) ÷ 20 = 244 ÷ 20 = 12.2 / 20."
            ),
            isCustom = false
        ),
        UnifiedBankExercise(
            id = "dig_3am_fn_2",
            level = MathLevel.AM3,
            term = AcademicTerm.T2,
            domain = ExerciseBankDomain.FUNCTIONS,
            difficulty = ExerciseDifficulty.EASY,
            title = "السرعة المتوسطة والتناسبية",
            topicTag = "الحركة المنتظمة",
            item = ExerciseItem(
                title = "الحركة المنتظمة والسرعة المتوسطة",
                points = 5L,
                statement = "تقطع سيارة مسافة 270 km في مدة 3 ساعات بسرعة منتظمة.\n1) احسب سرعتها المتوسطة بـ km/h.\n2) ما المسافة التي تقطعها في 2 h 30 min بنفس السرعة؟",
                solution = "1) v = d/t = 270 ÷ 3 = 90 km/h.\n2) 2 h 30 min = 2.5 h ⇒ d = 90 × 2.5 = 225 km."
            ),
            isCustom = false
        ),
        // 4AM Functions, Geometry & Numbers extras
        UnifiedBankExercise(
            id = "dig_4am_fn_1",
            level = MathLevel.AM4,
            term = AcademicTerm.T2,
            domain = ExerciseBankDomain.FUNCTIONS,
            difficulty = ExerciseDifficulty.MEDIUM,
            title = "الدالة الخطية وحساب الصور والسوابق",
            topicTag = "الدالة الخطية",
            item = ExerciseItem(
                title = "الدالة الخطية",
                points = 5L,
                statement = "f دالة خطية تمثيلها البياني يشمل النقطة A(2 ; -6).\n1) عيّن العبارة الجبرية للدالة f.\n2) احسب f(-3) ثم أوجد العدد x الذي صورته 15 بالدالة f.",
                solution = "1) a = f(2)/2 = -6/2 = -3 ⇒ f(x) = -3x.\n2) f(-3) = -3(-3) = 9.\nالسابقة: -3x = 15 ⇒ x = -5."
            ),
            isCustom = false
        ),
        UnifiedBankExercise(
            id = "dig_4am_geo_1",
            level = MathLevel.AM4,
            term = AcademicTerm.T2,
            domain = ExerciseBankDomain.GEOMETRY,
            difficulty = ExerciseDifficulty.HARD,
            title = "الأشعة والانسحاب والمعلم المتعامد",
            topicTag = "الأشعة والمعالم",
            item = ExerciseItem(
                title = "الأشعة في معلم متعامد ومتجانس",
                points = 6L,
                statement = "في معلم متعامد ومتجانس (O; I, J)، علّم النقط: A(1 ; 2)، B(5 ; 4)، C(3 ; -2).\n1) احسب مركبتي الشعاع AB→.\n2) احسب الطول AB.\n3) أوجد إحداثيي منتصف القطعة [BC].",
                solution = "1) AB→ = (5 - 1 ; 4 - 2) = (4 ; 2).\n2) AB = √(4² + 2²) = √20 = 2√5.\n3) M منتصف [BC]: xM = (5 + 3)/2 = 4 ، yM = (4 - 2)/2 = 1 ⇒ M(4 ; 1)."
            ),
            isCustom = false
        ),
        UnifiedBankExercise(
            id = "dig_4am_num_1",
            level = MathLevel.AM4,
            term = AcademicTerm.T3,
            domain = ExerciseBankDomain.NUMBERS,
            difficulty = ExerciseDifficulty.MEDIUM,
            title = "جملة معادلتين من الدرجة الأولى",
            topicTag = "جملة معادلتين",
            item = ExerciseItem(
                title = "حل جملة معادلتين وترييض مسألة",
                points = 6L,
                statement = "1) حل الجملة التالية:\n  x + y = 25\n  2x + 4y = 70\n2) في مزرعة 25 حيواناً بين دجاج وأرانب، مجموع أرجلها 70. كم عدد الدجاج والأرانب؟",
                solution = "1) من (1): x = 25 - y. بالتعويض في (2): 2(25 - y) + 4y = 70 ⇒ 50 + 2y = 70 ⇒ y = 10 ومنه x = 15.\n2) عدد الدجاج هو 15 وعدد الأرانب هو 10."
            ),
            isCustom = false
        )
    )

    fun buildUnifiedList(customExercises: List<CustomExercise>): List<UnifiedBankExercise> {
        val result = mutableListOf<UnifiedBankExercise>()

        // 1. Teacher's custom exercises first so they stay top-of-mind
        customExercises.forEach { ce ->
            result += UnifiedBankExercise(
                id = "custom_${ce.id}",
                level = MathLevel.fromCode(ce.level),
                term = AcademicTerm.fromCode(ce.term),
                domain = ExerciseBankDomain.classify(ce.domain, "${ce.title} ${ce.statement}"),
                difficulty = ExerciseDifficulty.fromCode(ce.difficulty),
                title = ce.title.ifBlank { "تمرين مخصص" },
                topicTag = ce.domain.ifBlank { "تمرين مخصص" },
                item = ce.toExerciseItem(),
                isCustom = true,
                customSource = ce
            )
        }

        // 2. Core AlgerianCurriculumCatalog.exerciseBank
        AlgerianCurriculumCatalog.exerciseBank.forEach { entry ->
            result += UnifiedBankExercise(
                id = "cur_${entry.id}",
                level = entry.level,
                term = entry.term,
                domain = ExerciseBankDomain.classify("", "${entry.topic} ${entry.item.title} ${entry.item.statement}"),
                difficulty = ExerciseDifficulty.MEDIUM,
                title = entry.item.title.ifBlank { entry.topic },
                topicTag = entry.topic,
                item = entry.item,
                isCustom = false
            )
        }

        // 3. IntegrationAndHomeworkCatalog.homeworkExerciseBank
        IntegrationAndHomeworkCatalog.homeworkExerciseBank.forEach { hw ->
            val diff = when (hw.difficulty) {
                HomeworkDifficulty.BASIC -> ExerciseDifficulty.EASY
                HomeworkDifficulty.INTERMEDIATE -> ExerciseDifficulty.MEDIUM
                HomeworkDifficulty.CHALLENGE -> ExerciseDifficulty.HARD
            }
            val termGuess = when (hw.level) {
                MathLevel.AM1 -> if (hw.domain.contains("هندس")) AcademicTerm.T1 else AcademicTerm.T1
                MathLevel.AM2 -> if (hw.domain.contains("دوال")) AcademicTerm.T3 else AcademicTerm.T1
                MathLevel.AM3 -> if (hw.domain.contains("هندس")) AcademicTerm.T2 else AcademicTerm.T1
                MathLevel.AM4 -> if (hw.domain.contains("دوال")) AcademicTerm.T2 else AcademicTerm.T1
            }
            result += UnifiedBankExercise(
                id = "hw_${hw.id}",
                level = hw.level,
                term = termGuess,
                domain = ExerciseBankDomain.classify(hw.domain, "${hw.item.title} ${hw.item.statement}"),
                difficulty = diff,
                title = hw.item.title,
                topicTag = hw.domain,
                item = hw.item,
                isCustom = false
            )
        }

        // 4. Supplemental exercises balancing all 3 domains across 1AM–4AM
        result += supplementalBankExercises

        return result
    }

    fun filterExercises(
        all: List<UnifiedBankExercise>,
        selectedDomain: ExerciseBankDomain?,
        selectedLevel: MathLevel?,
        selectedSource: ExerciseBankSource,
        selectedDifficulty: ExerciseDifficulty?,
        searchQuery: String
    ): List<UnifiedBankExercise> {
        val tokens = searchQuery.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        return all.filter { ex ->
            val matchDomain = selectedDomain == null || ex.domain == selectedDomain
            val matchLevel = selectedLevel == null || ex.level == selectedLevel
            val matchSource = when (selectedSource) {
                ExerciseBankSource.ALL -> true
                ExerciseBankSource.BUILTIN -> !ex.isCustom
                ExerciseBankSource.CUSTOM -> ex.isCustom
            }
            val matchDiff = selectedDifficulty == null || ex.difficulty == selectedDifficulty
            val matchSearch = if (tokens.isEmpty()) {
                true
            } else {
                val haystack = "${ex.title} ${ex.topicTag} ${ex.item.statement} ${ex.item.solution} ${ex.level.arabicLabel} ${ex.level.shortLabel} ${ex.domain.fullLabel}".lowercase()
                tokens.all { token -> haystack.contains(token) }
            }
            matchDomain && matchLevel && matchSource && matchDiff && matchSearch
        }
    }
}
