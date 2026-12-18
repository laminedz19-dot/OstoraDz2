package com.example.data

data class CurriculumResource(
    val key: String,
    val title: String,
    val term: AcademicTerm,
    val domain: String
)

data class CurriculumSequence(
    val id: String,
    val level: MathLevel,
    val title: String,
    val resources: List<CurriculumResource>
)

data class StarterNoteTemplate(
    val id: String,
    val badge: String,
    val level: MathLevel,
    val term: AcademicTerm,
    val domain: String,
    val sequenceTitle: String,
    val resourceTitle: String,
    val templateStyle: NoteTemplateStyle,
    val durationMinutes: Long,
    val targetCompetency: String,
    val warmUpStage: String,
    val discoveryStage: String,
    val summaryStage: String,
    val applicationStage: String,
    val pedagogicalNotes: String,
    val expectedDifficulties: String = "",
    val warmUpEval: String = "",
    val discoveryEval: String = "",
    val summaryEval: String = "",
    val applicationEval: String = ""
)

data class ExerciseBankEntry(
    val id: String,
    val level: MathLevel,
    val term: AcademicTerm,
    val topic: String,
    val item: ExerciseItem
)

data class TenureChecklistItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val category: String
)

data class TenureGuideArticle(
    val id: String,
    val title: String,
    val badge: String,
    val summary: String,
    val bullets: List<String>
)

object AlgerianCurriculumCatalog {

    val domains: List<String> = listOf(
        "أنشطة عددية",
        "أنشطة هندسية",
        "تنظيم معطيات ودوال"
    )

    val algerianWilayas: List<String> = listOf(
        "الجزائر وسط", "الجزائر شرق", "الجزائر غرب", "وهران", "قسنطينة",
        "سطيف", "البليدة", "عنابة", "تيزي وزو", "بجاية", "باتنة", "تلمسان",
        "الشلف", "ورقلة", "بسكرة", "المسيلة", "الجلفة", "سكيكدة", "جيجل", "برج بوعريريج"
    )

    val sequencesByLevel: Map<MathLevel, List<CurriculumSequence>> = mapOf(
        MathLevel.AM1 to listOf(
            CurriculumSequence(
                id = "1AM_S1",
                level = MathLevel.AM1,
                title = "المقطع 01: الأعداد الطبيعية والأعداد العشرية",
                resources = listOf(
                    CurriculumResource("1AM_S1_R1", "جمع وطرح وضرب أعداد طبيعية", AcademicTerm.T1, "أنشطة عددية"),
                    CurriculumResource("1AM_S1_R2", "الكسور العشرية والكتابة العشرية", AcademicTerm.T1, "أنشطة عددية"),
                    CurriculumResource("1AM_S1_R3", "مقارنة وترتيب أعداد عشرية", AcademicTerm.T1, "أنشطة عددية"),
                    CurriculumResource("1AM_S1_R4", "القيم المقربة والمدور إلى الوحدة", AcademicTerm.T1, "أنشطة عددية")
                )
            ),
            CurriculumSequence(
                id = "1AM_S2",
                level = MathLevel.AM1,
                title = "المقطع 02: التوازي والتعامد والسطوح المستوية",
                resources = listOf(
                    CurriculumResource("1AM_S2_R1", "استقامية نقط، قطعة مستقيم، نصف مستقيم", AcademicTerm.T1, "أنشطة هندسية"),
                    CurriculumResource("1AM_S2_R2", "تقاطع وتعامل وتوازي مستقيمين", AcademicTerm.T1, "أنشطة هندسية"),
                    CurriculumResource("1AM_S2_R3", "الدائرة، المثلثات الخاصة والرباعيات", AcademicTerm.T2, "أنشطة هندسية"),
                    CurriculumResource("1AM_S2_R4", "محيط ومساحة سطح مستوٍ", AcademicTerm.T2, "أنشطة هندسية")
                )
            ),
            CurriculumSequence(
                id = "1AM_S3",
                level = MathLevel.AM1,
                title = "المقطع 03: الحساب على المدد، الزوايا والتناظر المحوري",
                resources = listOf(
                    CurriculumResource("1AM_S3_R1", "القسمة الإقليدية والقسمة العشرية", AcademicTerm.T2, "أنشطة عددية"),
                    CurriculumResource("1AM_S3_R2", "تسمية وقياس وإنشاء زاوية ومنصفها", AcademicTerm.T2, "أنشطة هندسية"),
                    CurriculumResource("1AM_S3_R3", "التناظر المحوري وخواصه ومحور قطعة", AcademicTerm.T3, "أنشطة هندسية"),
                    CurriculumResource("1AM_S3_R4", "التناسبية والنسبة المئوية وتنظيم معطيات", AcademicTerm.T3, "تنظيم معطيات ودوال")
                )
            )
        ),
        MathLevel.AM2 to listOf(
            CurriculumSequence(
                id = "2AM_S1",
                level = MathLevel.AM2,
                title = "المقطع 01: العمليات على الأعداد الطبيعية والعشرية والكسور",
                resources = listOf(
                    CurriculumResource("2AM_S1_R1", "إجراء سلسلة عمليات بدون أقواس وبأقواس", AcademicTerm.T1, "أنشطة عددية"),
                    CurriculumResource("2AM_S1_R2", "توزيع الضرب على الجمع والطرح", AcademicTerm.T1, "أنشطة عددية"),
                    CurriculumResource("2AM_S1_R3", "جمع وطرح وضرب كسور ذات مقامات مضاعفة", AcademicTerm.T1, "أنشطة عددية")
                )
            ),
            CurriculumSequence(
                id = "2AM_S2",
                level = MathLevel.AM2,
                title = "المقطع 02: إنشاء أشكال هندسية بسيطة والتناظر المركزي",
                resources = listOf(
                    CurriculumResource("2AM_S2_R1", "إنشاء محور قطعة ومنصف زاوية بالمدور", AcademicTerm.T1, "أنشطة هندسية"),
                    CurriculumResource("2AM_S2_R2", "نظير نقطة وقطعة ومستقيم بالنسبة لنقطة", AcademicTerm.T2, "أنشطة هندسية"),
                    CurriculumResource("2AM_S2_R3", "الأعداد النسبية: التعليم والمقارنة والجمع والطرح", AcademicTerm.T2, "أنشطة عددية")
                )
            ),
            CurriculumSequence(
                id = "2AM_S3",
                level = MathLevel.AM2,
                title = "المقطع 03: الزوايا، متوازي الأضلاع والموشور القائم",
                resources = listOf(
                    CurriculumResource("2AM_S3_R1", "الزوايا المتبادلة داخلياً والمتماثلة ومجموع زوايا مثلث", AcademicTerm.T2, "أنشطة هندسية"),
                    CurriculumResource("2AM_S3_R2", "متوازي الأضلاع ومتوازيات الأضلاع الخاصة", AcademicTerm.T3, "أنشطة هندسية"),
                    CurriculumResource("2AM_S3_R3", "التناسبية والمقياس والموشور القائم وأسطوانة الدوران", AcademicTerm.T3, "تنظيم معطيات ودوال")
                )
            )
        ),
        MathLevel.AM3 to listOf(
            CurriculumSequence(
                id = "3AM_S1",
                level = MathLevel.AM3,
                title = "المقطع 01: الأعداد النسبية والأعداد الناطقة",
                resources = listOf(
                    CurriculumResource("3AM_S1_R1", "جداء وحاصل قسمة عددين نسبيين", AcademicTerm.T1, "أنشطة عددية"),
                    CurriculumResource("3AM_S1_R2", "العمليات الأربع على الأعداد الناطقة", AcademicTerm.T1, "أنشطة عددية"),
                    CurriculumResource("3AM_S1_R3", "حالات تقايس المثلثات ومستقيم المنتصفين", AcademicTerm.T1, "أنشطة هندسية")
                )
            ),
            CurriculumSequence(
                id = "3AM_S2",
                level = MathLevel.AM3,
                title = "المقطع 02: القوى ذات أسس صحيحة نسبية والحساب الحرفي",
                resources = listOf(
                    CurriculumResource("3AM_S2_R1", "قوى العدد 10 والكتابة العلمية ورتبة قدر", AcademicTerm.T2, "أنشطة عددية"),
                    CurriculumResource("3AM_S2_R2", "تبسيط ونشر عبارات جبرية وحل معادلات", AcademicTerm.T2, "أنشطة عددية"),
                    CurriculumResource("3AM_S2_R3", "المثلث القائم والدائرة المحيطة به وخاصية فيثاغورس", AcademicTerm.T2, "أنشطة هندسية")
                )
            ),
            CurriculumSequence(
                id = "3AM_S3",
                level = MathLevel.AM3,
                title = "المقطع 03: جيب تمام زاوية حادة، الانسحاب وتنظيم المعطيات",
                resources = listOf(
                    CurriculumResource("3AM_S3_R1", "جيب تمام زاوية حادة (cos) وحساب أطوال وزوايا", AcademicTerm.T3, "أنشطة هندسية"),
                    CurriculumResource("3AM_S3_R2", "الانسحاب وصورة شكل بانسحاب", AcademicTerm.T3, "أنشطة هندسية"),
                    CurriculumResource("3AM_S3_R3", "الهرم ومخروط الدوران وتنظيم المعطيات الإحصائية", AcademicTerm.T3, "تنظيم معطيات ودوال")
                )
            )
        ),
        MathLevel.AM4 to listOf(
            CurriculumSequence(
                id = "4AM_S1",
                level = MathLevel.AM4,
                title = "المقطع 01: الأعداد الطبيعية، الناطقة والحساب على الجذور",
                resources = listOf(
                    CurriculumResource("4AM_S1_R1", "قواسم عدد طبيعي وحساب PGCD بخوارزمية إقليدس", AcademicTerm.T1, "أنشطة عددية"),
                    CurriculumResource("4AM_S1_R2", "العددان الأوليان فيما بينهما واختزال الكسور", AcademicTerm.T1, "أنشطة عددية"),
                    CurriculumResource("4AM_S1_R3", "الجذر التربيعي لعدد موجب وحل المعادلة x² = b", AcademicTerm.T1, "أنشطة عددية"),
                    CurriculumResource("4AM_S1_R4", "العمليات على الجذور التربيعية وتبسيطها", AcademicTerm.T1, "أنشطة عددية")
                )
            ),
            CurriculumSequence(
                id = "4AM_S2",
                level = MathLevel.AM4,
                title = "المقطع 02: خاصية طالس والنسب المثلثية في مثلث قائم",
                resources = listOf(
                    CurriculumResource("4AM_S2_R1", "خاصية طالس المباشرة لحساب الأطوال", AcademicTerm.T1, "أنشطة هندسية"),
                    CurriculumResource("4AM_S2_R2", "الخاصية العكسية لطالس لإثبات التوازي", AcademicTerm.T1, "أنشطة هندسية"),
                    CurriculumResource("4AM_S2_R3", "النسب المثلثية (sin, cos, tan) والعلاقات بينها", AcademicTerm.T2, "أنشطة هندسية")
                )
            ),
            CurriculumSequence(
                id = "4AM_S3",
                level = MathLevel.AM4,
                title = "المقطع 03: الحساب الحرفي، المعادلات، الأشعة والمعالم",
                resources = listOf(
                    CurriculumResource("4AM_S3_R1", "المتطابقات الشهيرة: النشر والتحليل", AcademicTerm.T2, "أنشطة عددية"),
                    CurriculumResource("4AM_S3_R2", "حل معادلة الجداء المعدوم والمتراجحات من الدرجة 1", AcademicTerm.T2, "أنشطة عددية"),
                    CurriculumResource("4AM_S3_R3", "الأشعة والانسحاب والمعالم وحساب المسافة", AcademicTerm.T2, "أنشطة هندسية")
                )
            ),
            CurriculumSequence(
                id = "4AM_S4",
                level = MathLevel.AM4,
                title = "المقطع 04: الدوال الخطية والتآلفية، جملة معادلتين والإحصاء",
                resources = listOf(
                    CurriculumResource("4AM_S4_R1", "الدالة الخطية والدالة التآلفية وتمثيلهما البياني", AcademicTerm.T3, "تنظيم معطيات ودوال"),
                    CurriculumResource("4AM_S4_R2", "حل جملة معادلتين من الدرجة الأولى بمجهولين", AcademicTerm.T3, "أنشطة عددية"),
                    CurriculumResource("4AM_S4_R3", "الدوران، الزوايا المحيطية والمركزية والمجسمات", AcademicTerm.T3, "أنشطة هندسية"),
                    CurriculumResource("4AM_S4_R4", "الإحصاء: التكرار المجمع، الوسيط والمدى", AcademicTerm.T3, "تنظيم معطيات ودوال")
                )
            )
        )
    )

    fun allResourcesForLevel(level: MathLevel): List<CurriculumResource> =
        sequencesByLevel[level].orEmpty().flatMap { it.resources }

    fun allResourcesCount(): Int =
        sequencesByLevel.values.flatten().sumOf { it.resources.size }

    val starterNoteTemplates: List<StarterNoteTemplate> = BestLessonNotesLibrary.notes

    val exerciseBank: List<ExerciseBankEntry> = listOf(
        ExerciseBankEntry(
            id = "ex_4am_1",
            level = MathLevel.AM4,
            term = AcademicTerm.T1,
            topic = "القاسم المشترك الأكبر PGCD",
            item = ExerciseItem(
                title = "التمرين الأول (PGCD والكسور)",
                points = 5L,
                statement = "1) احسب القاسم المشترك الأكبر للعددين 696 و 406.\n2) اكتب الكسر 406/696 على شكل كسر غير قابل للاختزال.\n3) احسب العدد P حيث: P = 406/696 + 3/7 × 5/2.",
                solution = "1) باستعمال خوارزمية إقليدس: PGCD(696 ; 406) = 58.\n2) 406/696 = (406÷58)/(696÷58) = 7/12.\n3) P = 7/12 + 15/14 = 49/84 + 90/84 = 139/84."
            )
        ),
        ExerciseBankEntry(
            id = "ex_4am_2",
            level = MathLevel.AM4,
            term = AcademicTerm.T1,
            topic = "الحساب على الجذور",
            item = ExerciseItem(
                title = "التمرين الثاني (الجذور التربيعية)",
                points = 5L,
                statement = "ليكن العددان A و B حيث:\nA = √80 + 2√45 - 3√20\nB = (√5 + 2)(√5 - 2)\n1) اكتب A على الشكل a√5 حيث a عدد طبيعي.\n2) بيّن أن B عدد طبيعي ثم اجعل مقام النسبة A/√5 عدداً ناطقاً.",
                solution = "1) A = 4√5 + 6√5 - 6√5 = 4√5.\n2) B = (√5)² - 2² = 5 - 4 = 1.\nالنسبة: A/√5 = 4√5 / √5 = 4."
            )
        ),
        ExerciseBankEntry(
            id = "ex_4am_3",
            level = MathLevel.AM4,
            term = AcademicTerm.T1,
            topic = "خاصية طالس والعكسية",
            item = ExerciseItem(
                title = "التمرين الثالث (خاصية طالس)",
                points = 4L,
                statement = "ABC مثلث حيث AB = 6 cm، AC = 9 cm، BC = 7.5 cm.\nنقطة M من [AB] حيث AM = 4 cm، ونقطة N من [AC] حيث AN = 6 cm.\n1) أثبت أن المستقيمين (MN) و (BC) متوازيان.\n2) استنتج الطول MN.",
                solution = "1) AM/AB = 4/6 = 2/3 و AN/AC = 6/9 = 2/3. النقط A, M, B و A, N, C بنفس الترتيب، إذن حسب الخاصية العكسية لطالس (MN) // (BC).\n2) MN/BC = 2/3 ومنه MN = 7.5 × 2/3 = 5 cm."
            )
        ),
        ExerciseBankEntry(
            id = "ex_4am_4",
            level = MathLevel.AM4,
            term = AcademicTerm.T2,
            topic = "وضعية إدماجية (المتطابقات والدوال)",
            item = ExerciseItem(
                title = "الوضعية الإدماجية",
                points = 6L,
                statement = "يقترح نادي رياضي صيغتين للاشتراك الشهري:\n• الصيغة الأولى: 400 دج لكل حصة تدريب.\n• الصيغة الثانية: اشتراك ثابت قدره 1200 دج زائد 250 دج لكل حصة.\n1) احسب كلفة 6 حصص بكلتا الصيغتين.\n2) عبّر بدلالة عدد الحصص x عن كلفتي الصيغتين f(x) و g(x).\n3) أوجد عدد الحصص الذي تتساوى فيه الصيغتان.",
                solution = "1) الصيغة 1: 6×400 = 2400 دج. الصيغة 2: 1200 + 6×250 = 2700 دج.\n2) f(x) = 400x و g(x) = 250x + 1200.\n3) 400x = 250x + 1200 ⇒ 150x = 1200 ⇒ x = 8 حصص."
            )
        ),
        ExerciseBankEntry(
            id = "ex_3am_1",
            level = MathLevel.AM3,
            term = AcademicTerm.T1,
            topic = "الأعداد الناطقة",
            item = ExerciseItem(
                title = "التمرين الأول (الأعداد الناطقة)",
                points = 6L,
                statement = "احسب العبارات التالية مع إعطاء الناتج على شكل كسر غير قابل للاختزال:\nA = (-5/6) + (7/4)\nB = (-3/5) × (10/9) - (1/3)\nC = (-4/7) ÷ (8/21)",
                solution = "A = (-10 + 21)/12 = 11/12.\nB = -2/3 - 1/3 = -1.\nC = (-4/7) × (21/8) = -3/2."
            )
        ),
        ExerciseBankEntry(
            id = "ex_3am_2",
            level = MathLevel.AM3,
            term = AcademicTerm.T2,
            topic = "قوى العدد 10 والكتابة العلمية",
            item = ExerciseItem(
                title = "التمرين الثاني (القوى والكتابة العلمية)",
                points = 6L,
                statement = "نعتبر العدد: E = (4.5 × 10⁻³ × 8 × 10⁷) / (1.2 × 10²).\n1) أعط الكتابة العلمية للعدد E.\n2) احصر العدد E بين قوتين متتاليتين للعدد 10.\n3) أعط رتبة قدر للعدد E.",
                solution = "1) E = (36 / 1.2) × 10⁴⁻² = 30 × 10² = 3 × 10³.\n2) 10³ ≤ E < 10⁴.\n3) رتبة قدر العدد E هي 3 × 10³."
            )
        ),
        ExerciseBankEntry(
            id = "ex_2am_1",
            level = MathLevel.AM2,
            term = AcademicTerm.T1,
            topic = "سلاسل العمليات والكسور",
            item = ExerciseItem(
                title = "التمرين الأول (أولوية العمليات)",
                points = 6L,
                statement = "1) احسب العبارات الآتية مع إبراز خطوات الحساب:\nA = 32 - 4 × 5 + 12 ÷ 3\nB = 5 × [14 - (3 + 2 × 4)]\n2) احسب واختزل: C = 5/6 + 7/18.",
                solution = "1) A = 32 - 20 + 4 = 16.\nB = 5 × [14 - 11] = 15.\n2) C = 15/18 + 7/18 = 22/18 = 11/9."
            )
        ),
        ExerciseBankEntry(
            id = "ex_1am_1",
            level = MathLevel.AM1,
            term = AcademicTerm.T1,
            topic = "الأعداد العشرية والكسور العشرية",
            item = ExerciseItem(
                title = "التمرين الأول (الأعداد العشرية)",
                points = 6L,
                statement = "1) اكتب الأعداد الآتية على شكل كسور عشرية: 4,25 ؛ 0,08 ؛ 12,3.\n2) قارن بين كل عددين: 15,4 و 15,39 ؛ 8,07 و 8,7.\n3) أعط المدور إلى الوحدة للعدد 24,68.",
                solution = "1) 425/100 ؛ 8/100 ؛ 123/10.\n2) 15,4 > 15,39 ؛ 8,07 < 8,7.\n3) المدور إلى الوحدة هو 25."
            )
        )
    )

    val tenureChecklistItems: List<TenureChecklistItem> = listOf(
        TenureChecklistItem(
            key = "TENURE_1",
            title = "دفتر النصوص (مضبوط وممضي بانتظام)",
            subtitle = "تدوين عناوين الموارد المعرفية، التاريخ، الواجبات المنزلية والملخصات لكل قسم",
            category = "الوثائق الإلزامية"
        ),
        TenureChecklistItem(
            key = "TENURE_2",
            title = "الكراس اليومي لتحضير الدروس",
            subtitle = "تنظيم الحصص اليومية وتوقيتها وتقدم كل فوج مقارنة بالتدرج السنوي",
            category = "الوثائق الإلزامية"
        ),
        TenureChecklistItem(
            key = "TENURE_3",
            title = "حافظة المذكرات البيداغوجية للمقطع",
            subtitle = "مذكرات مهيكلة للوضعيات الانطلاقية، الموارد المعرفية، الإدماج والمعالجة",
            category = "الوثائق الإلزامية"
        ),
        TenureChecklistItem(
            key = "TENURE_4",
            title = "التدرج السنوي الرسمي للتعلمات",
            subtitle = "مكيف حسب الرزنامة المدرسية مع التأشير على الموارد المنجزة",
            category = "التخطيط"
        ),
        TenureChecklistItem(
            key = "TENURE_5",
            title = "دفتر التنقيط والتقويم المستمر",
            subtitle = "نتائج التقويم التشخيصي، الفروض المحروسة، الواجبات وملاحظات المشاركة",
            category = "التقويم"
        ),
        TenureChecklistItem(
            key = "TENURE_6",
            title = "ملف الفروض والاختبارات مع التصحيح النموذجي",
            subtitle = "نسخ من المواضيع المصممة مع سلم التنقيط وشبكة تحليل النتائج",
            category = "التقويم"
        ),
        TenureChecklistItem(
            key = "TENURE_7",
            title = "مذكرة حصة الترسيم (3 نسخ للجنة)",
            subtitle = "نسخة للأستاذ، نسخة للسيد المفتش، ونسخة للأستاذ المكوّن / المدير",
            category = "يوم الترسيم"
        ),
        TenureChecklistItem(
            key = "TENURE_8",
            title = "تجهيز الوسائل الهندسية والسبورة",
            subtitle = "أدوات هندسية سبورية (مدور، كوس، مسطرة، منقلة) وأوراق عمل للتلاميذ",
            category = "يوم الترسيم"
        )
    )

    val tenureGuides: List<TenureGuideArticle> = listOf(
        TenureGuideArticle(
            id = "guide_cahier",
            title = "دليل ملء دفتر النصوص بدقة",
            badge = "وثيقة رسمية",
            summary = "دفتر النصوص هو مرآة عمل الأستاذ أمام المفتش والمدير، ويجب أن يعكس التسلسل البيداغوجي الحقيقي.",
            bullets = listOf(
                "ابدأ كل صفحة بتسجيل التاريخ، المقطع التعليمي، والميدان (أنشطة عددية أو هندسية).",
                "دوّن عنوان المورد المعرفي بوضوح مطابق للتدرج الوزاري السنوي.",
                "سجّل أرقام التمارين المنجزة في القسم والواجبات المنزلية المسندة بدقة.",
                "لا تنسَ تدوين تواريخ الفروض المحروسة، التصحيح الجماعي، وحصص المعالجة البيداغوجية."
            )
        ),
        TenureGuideArticle(
            id = "guide_lesson_flow",
            title = "هيكلة درس الترسيم الناجح (60 دقيقة)",
            badge = "تسيير الحصة",
            summary = "توزيع الوقت وتفعيل دور التلميذ كبانٍ للمعرفة هما مفتاح التقييم الممتاز أمام لجنة الترسيم.",
            bullets = listOf(
                "التهيئة والانطلاق (8–10 د): استحضار المكتسبات القبلية بسؤال سريع أو حساب ذهني.",
                "الوضعية التعلمية (20 د): توزيع ورقة النشاط، عمل فردي ثم ثنائي، وتجوال الأستاذ لتشخيص الصعوبات دون إعطاء الحل.",
                "المناقشة والحوصلة (15 د): بناء القاعدة جماعياً من إجابات التلاميذ وتدوينها بوضوح على السبورة.",
                "الاستثمار والتقويم الفوري (15 د): تمرين تطبيقي قصير يقيس تحقق الكفاءة المستهدفة فعلياً."
            )
        ),
        TenureGuideArticle(
            id = "guide_committee",
            title = "شبكة تقييم لجنة الترسيم ونصائح ذهبية",
            badge = "يوم اللجنة",
            summary = "تركّز اللجنة في تقييمها على ثلاثة محاور: التحضير البيداغوجي، تسيير القسم، والمناقشة الشفوية.",
            bullets = listOf(
                "قسّم السبورة بانتظام إلى ثلاثة أعمدة: التاريخ والعنوان، النشاط والبحث، ثم الحوصلة والأمثلة.",
                "استعمل المصطلحات الرياضية السليمة والرموز الدقيقة (قطعة مستقيم، مستقيم، يوازي، يعامد).",
                "احرص على إشراك التلاميذ المتعثرين وتشجيع المحاولة الخاطئة كمصدر للتعلم.",
                "في المناقشة الشفوية مع اللجنة: كن هادئاً، استمع للملاحظات بإيجابية، واشرح اختياراتك البيداغوجية بثقة."
            )
        )
    )
}
