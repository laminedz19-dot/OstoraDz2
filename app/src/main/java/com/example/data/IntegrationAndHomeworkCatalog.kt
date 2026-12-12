package com.example.data

data class RubricCriterion(
    val criterionName: String,
    val indicator: String,
    val points: String
)

data class IntegrationSituationTemplate(
    val id: String,
    val level: MathLevel,
    val term: AcademicTerm,
    val sequenceTitle: String,
    val title: String,
    val contextStatement: String,
    val instructions: String,
    val rubric: List<RubricCriterion>,
    val modelSolution: String
) {
    fun toAssessmentDoc(): AssessmentDoc {
        val rubricBlock = buildString {
            appendLine("شبكة التقويم ومعايير التصحيح (8 نقاط):")
            rubric.forEach { r ->
                appendLine("• ${r.criterionName} (${r.points}): ${r.indicator}")
            }
        }
        return AssessmentDoc(
            title = "وضعية إدماجية: $title (${level.shortLabel})",
            docType = AssessmentType.EXAM.code,
            level = level.code,
            term = term.code,
            durationLabel = "45 دقيقة",
            totalPoints = 8L,
            exercises = listOf(
                ExerciseItem(
                    title = "الوضعية الإدماجية — $sequenceTitle",
                    points = 8L,
                    statement = "$contextStatement\n\nالتعليمات:\n$instructions\n\n$rubricBlock",
                    solution = "$modelSolution\n\n$rubricBlock"
                )
            )
        )
    }
}

enum class HomeworkDifficulty(val arabicLabel: String) {
    BASIC("تطبيق مباشر"),
    INTERMEDIATE("تعمّق وتدريب"),
    CHALLENGE("تحضير للاختبار / الشهادة")
}

data class HomeworkExerciseEntry(
    val id: String,
    val level: MathLevel,
    val domain: String,
    val difficulty: HomeworkDifficulty,
    val item: ExerciseItem
)

object IntegrationAndHomeworkCatalog {

    val integrationSituations: List<IntegrationSituationTemplate> = listOf(
        // ==================== 1AM ====================
        IntegrationSituationTemplate(
            id = "int_1am_1",
            level = MathLevel.AM1,
            term = AcademicTerm.T1,
            sequenceTitle = "الأعداد الطبيعية والعشرية والعمليات",
            title = "ميزانية تجهيز مكتبة المتوسطة",
            contextStatement = "خصصت إدارة متوسطة مبلغ 45000 DA لتجهيز المكتبة بكتب علمية وطاولات مطالعة. اشترت الإدارة 35 كتاب رياضيات بسعر 420.50 DA للكتاب الواحد، و4 طاولات بسعر 6850 DA للطاولة الواحدة.",
            instructions = "1) احسب ثمن الكتب ثم ثمن الطاولات.\n2) هل يكفي المبلغ المخصص لشراء 6 كراسي إضافية بسعر 950 DA للكرسي؟ برّر إجابتك.",
            rubric = listOf(
                RubricCriterion("الوجاهة", "ترجمة الوضعية إلى عمليات ضرب وجمع وطرح سليمة", "2 ن"),
                RubricCriterion("الاستعمال السليم للأدوات", "إنجاز العمليات على الأعداد العشرية والطبيعية بدقة", "3 ن"),
                RubricCriterion("الانسجام", "تسلسل منطقي للخطوات والمقارنة مع المبلغ المتاح", "2 ن"),
                RubricCriterion("الإتقان", "تنظيم الورقة وذكر الوحدات (DA) بوضوح", "1 ن")
            ),
            modelSolution = "1) ثمن الكتب: 35 × 420.50 = 14717.50 DA.\nثمن الطاولات: 4 × 6850 = 27400 DA.\nالمجموع: 14717.50 + 27400 = 42117.50 DA.\n2) المبلغ المتبقي: 45000 - 42117.50 = 2882.50 DA.\nثمن 6 كراسي: 6 × 950 = 5700 DA.\nبما أن 2882.50 < 5700 فإن المبلغ لا يكفي (ينقص 2817.50 DA)."
        ),
        IntegrationSituationTemplate(
            id = "int_1am_2",
            level = MathLevel.AM1,
            term = AcademicTerm.T2,
            sequenceTitle = "السطوح المستوية (المحيطات والمساحات)",
            title = "تهيئة ساحة رياضية خضراء",
            contextStatement = "يملك فلاح قطعة أرض مستطيلة الشكل طولها 40 m وعرضها 25 m. خصص منها جزءاً على شكل مثلث قائم طولا ضلعيه القائمين 12 m و 15 m لبناء مخزن، وزرع الباقي عشباً طبيعياً.",
            instructions = "1) احسب المساحة الكلية لقطعة الأرض ومساحة المخزن.\n2) استنتج المساحة المزروعة عشباً.\n3) أراد الفلاح إحاطة القطعة بسياج سعر المتر الواحد 350 DA مع ترك مدخل طوله 4 m. احسب تكلفة السياج.",
            rubric = listOf(
                RubricCriterion("الوجاهة", "التمييز بين مفهومي المساحة والمحيط", "2 ن"),
                RubricCriterion("الاستعمال السليم للأدوات", "تطبيق قواعد مساحة المستطيل والمثلث القائم والمحيط", "3 ن"),
                RubricCriterion("الانسجام", "طرح طول المدخل قبل حساب التكلفة", "2 ن"),
                RubricCriterion("الإتقان", "وضوح الحسابات والوحدات (m ، m² ، DA)", "1 ن")
            ),
            modelSolution = "1) مساحة الأرض: 40 × 25 = 1000 m².\nمساحة المخزن: (12 × 15) ÷ 2 = 90 m².\n2) المساحة المزروعة: 1000 - 90 = 910 m².\n3) محيط الأرض: (40 + 25) × 2 = 130 m.\nطول السياج: 130 - 4 = 126 m.\nالتكلفة: 126 × 350 = 44100 DA."
        ),

        // ==================== 2AM ====================
        IntegrationSituationTemplate(
            id = "int_2am_1",
            level = MathLevel.AM2,
            term = AcademicTerm.T2,
            sequenceTitle = "التناسبية والنسبة المئوية",
            title = "حملة تخفيضات معرض الكتاب بالجزائر",
            contextStatement = "خلال المعرض الدولي للكتاب، عرضت دار نشر تخفيضاً بنسبة 20% على موسوعة علمية سعرها الأصلي 3500 DA، وتخفيضاً بنسبة 15% على قاموس رياضيات سعره الأصلي 1800 DA.",
            instructions = "1) احسب السعر الجديد لكل من الموسوعة والقاموس بعد التخفيض.\n2) اشترى تلميذ الكتابين معاً، احسب المبلغ الإجمالي الذي دفعه والنسبة المئوية للتخفيض الإجمالي (بالتدوير إلى الوحدة).",
            rubric = listOf(
                RubricCriterion("الوجاهة", "تطبيق مفهوم النسبة المئوية لحساب التخفيض", "2 ن"),
                RubricCriterion("الاستعمال السليم للأدوات", "حساب مقدار التخفيض والسعر الجديد بدقة", "3 ن"),
                RubricCriterion("الانسجام", "استنتاج النسبة الإجمالية من المجموع الأصلي ومجموع التخفيضات", "2 ن"),
                RubricCriterion("الإتقان", "الدقة في التدوير وتنظيم الإجابة", "1 ن")
            ),
            modelSolution = "1) تخفيض الموسوعة: 3500 × 20 / 100 = 700 DA، سعرها الجديد: 2800 DA.\nتخفيض القاموس: 1800 × 15 / 100 = 270 DA، سعره الجديد: 1530 DA.\n2) المبلغ المدفوع: 2800 + 1530 = 4330 DA (الأصلي 5300 DA، التخفيض الإجمالي 970 DA).\nالنسبة الإجمالية: (970 / 5300) × 100 ≈ 18.3% ≈ 18%."
        ),
        IntegrationSituationTemplate(
            id = "int_2am_2",
            level = MathLevel.AM2,
            term = AcademicTerm.T3,
            sequenceTitle = "الزوايا والتوازي ومتوازي الأضلاع",
            title = "تصميم ممرّين متوازيين في حديقة عمومية",
            contextStatement = "صمم مهندس ممرين مستقيمين متوازيين (d1) و (d2) يقطعهما ممر ثالث (Δ) في النقطتين A و B بحيث يقيس الزاوية الحادة عند A مقدار 55°.\n[FIG:PARALLEL|d1,d2,Δ,A,B|(d1)//(d2),α=55°|1]",
            instructions = "1) أوجد قيس الزاوية المنفرجة المجاورة للزاوية الحادة عند A مع التبرير.\n2) استنتج قيس الزاوية المتبادلة داخلياً مع الزاوية 55° عند النقطة B.\n3) إذا أضفنا ممراً رابعاً يوازي (Δ)، ما طبيعة الرباعي المتشكل بين الممرات الأربعة؟ علّل.",
            rubric = listOf(
                RubricCriterion("الوجاهة", "توظيف خواص الزوايا المتكاملة والمتبادلة داخلياً", "2 ن"),
                RubricCriterion("الاستعمال السليم للأدوات", "صحة الحسابات والتعليل الهندسي الدقيق", "3 ن"),
                RubricCriterion("الانسجام", "استنتاج طبيعة الرباعي (متوازي أضلاع) من توازي كل ضلعين متقابلين", "2 ن"),
                RubricCriterion("الإتقان", "الترميز الهندسي السليم ووضوح البرهان", "1 ن")
            ),
            modelSolution = "1) الزاويتان متكاملتان: 180° - 55° = 125°.\n2) بما أن (d1)//(d2) و(Δ) قاطع لهما فإن الزاويتين المتبادلتين داخلياً متقايستان وقيسها 55°.\n3) الرباعي متوازي أضلاع لأن كل ضلعين متقابلين فيه حاملاتهما متوازيان."
        ),

        // ==================== 3AM ====================
        IntegrationSituationTemplate(
            id = "int_3am_1",
            level = MathLevel.AM3,
            term = AcademicTerm.T2,
            sequenceTitle = "خاصية فيثاغورس والمثلث القائم",
            title = "تثبيت عمود إنارة بالطاقة الشمسية",
            contextStatement = "أراد تقني تثبيت عمود إنارة عمودي AB ارتفاعه 8 m على أرض أفقية، فربط قمته A بكابل معدني مشدود إلى نقطة C على الأرض تبعد عن قاعدة العمود B بمسافة 6 m.\n[FIG:RIGHT_TRI|A,B,C|AB=8m,BC=6m,AC=?|1]",
            instructions = "1) احسب طول الكابل المعدني AC.\n2) للتأكد من عمودية العمود، قاس التقني نقطة M على العمود حيث BM = 4 m ونقطة N على الأرض حيث BN = 3 m فوجد MN = 5 m. هل العمود عمودي فعلاً على الأرض؟ برّر.",
            rubric = listOf(
                RubricCriterion("الوجاهة", "اختيار خاصية فيثاغورس المباشرة ثم العكسية في موضعهما", "2 ن"),
                RubricCriterion("الاستعمال السليم للأدوات", "تطبيق علاقة المربعات والجذر التربيعي بدقة", "3 ن"),
                RubricCriterion("الانسجام", "صياغة شروط البرهان (مثلث قائم، التحقق من المساواة)", "2 ن"),
                RubricCriterion("الإتقان", "تنظيم البرهان الهندسي وسلامة الوحدات", "1 ن")
            ),
            modelSolution = "1) المثلث ABC قائم في B، حسب فيثاغورس:\nAC² = AB² + BC² = 8² + 6² = 64 + 36 = 100 ⇒ AC = √100 = 10 m.\n2) في المثلث MBN:\nMN² = 5² = 25 و BM² + BN² = 4² + 3² = 16 + 9 = 25.\nبما أن MN² = BM² + BN² فحسب الخاصية العكسية لفيثاغورس المثلث قائم في B ومنه العمود عمودي."
        ),
        IntegrationSituationTemplate(
            id = "int_3am_2",
            level = MathLevel.AM3,
            term = AcademicTerm.T3,
            sequenceTitle = "المعادلات وترييض مشكل",
            title = "توزيع تذاكر رحلة مدرسية",
            contextStatement = "نظمت متوسطة رحلة علمية شارك فيها 45 فرداً (تلاميذ وأساتذة مؤطرون). حُدد سعر التذكرة بـ 300 DA للتلميذ و 500 DA للأستاذ، فبلغ مجموع المداخيل 14700 DA.",
            instructions = "1) بوضع x عدد الأساتذة المشاركين، عبّر بدلالة x عن عدد التلاميذ.\n2) شكّل معادلة تسمح بإيجاد عدد الأساتذة ثم حلّها.\n3) استنتج عدد التلاميذ المشاركين في الرحلة.",
            rubric = listOf(
                RubricCriterion("الوجاهة", "اختيار المجهول وترييض نص المشكل بمعادلة خطية صحيحة", "2 ن"),
                RubricCriterion("الاستعمال السليم للأدوات", "النشر والتبسيط وحل المعادلة من الدرجة الأولى", "3 ن"),
                RubricCriterion("الانسجام", "التحقق من منطقية الحل واستنتاج عدد التلاميذ", "2 ن"),
                RubricCriterion("الإتقان", "وضوح خطوات الترييض والإجابة اللغوية", "1 ن")
            ),
            modelSolution = "1) عدد التلاميذ هو (45 - x).\n2) المعادلة: 500x + 300(45 - x) = 14700\n500x + 13500 - 300x = 14700 ⇒ 200x = 1200 ⇒ x = 6.\n3) عدد الأساتذة 6، وعدد التلاميذ: 45 - 6 = 39 تلميذاً."
        ),

        // ==================== 4AM ====================
        IntegrationSituationTemplate(
            id = "int_4am_1",
            level = MathLevel.AM4,
            term = AcademicTerm.T3,
            sequenceTitle = "الدوال الخطية والتآلفية (تحضير BEM)",
            title = "اختيار أفضل تسعيرة لنادي المطالعة الرقمية",
            contextStatement = "يقترح نادٍ ثقافي على تلاميذ الرابعة متوسط صيغتين للاستفادة من قاعة المطالعة الرقمية:\n• الصيغة (A): دفع 150 DA لكل حصة بدون اشتراك.\n• الصيغة (B): دفع اشتراك شهري قدره 600 DA بالإضافة إلى 100 DA لكل حصة.\n[FIG:FUNC_GRAPH|O,I,J,(d1),(d2)|f(x)=1.5x,g(x)=x+6|1]",
            instructions = "1) عبّر عن التكلفة بدلالة عدد الحصص x في الصيغة (A) بالدالة f(x) وفي الصيغة (B) بالدالة g(x).\n2) حل المعادلة f(x) = g(x) ثم فسّر النتيجة بيانياً وحسابياً.\n3) ما هي الصيغة الأفضل لتلميذ يرتاد القاعة 15 حصة شهرياً؟ علّل.",
            rubric = listOf(
                RubricCriterion("الوجاهة", "النمذجة بدالة خطية ودالة تآلفية ملائمتين للعرضين", "2 ن"),
                RubricCriterion("الاستعمال السليم للأدوات", "حل المعادلة والمقارنة الصحيحة عند x = 15", "3 ن"),
                RubricCriterion("الانسجام", "التفسير السليم لنقطة التقاطع وتقديم القرار الأنسب", "2 ن"),
                RubricCriterion("الإتقان", "دقة الترميز (f(x), g(x)) وتنظيم الورقة", "1 ن")
            ),
            modelSolution = "1) f(x) = 150x (دالة خطية) ، g(x) = 100x + 600 (دالة تآلفية).\n2) 150x = 100x + 600 ⇒ 50x = 600 ⇒ x = 12.\nالتفسير: تتساوى التسعيرتان عند 12 حصة بمبلغ 1800 DA (نقطة تقاطع التمثيلين البيانيين).\n3) من أجل x = 15: f(15) = 2250 DA و g(15) = 2100 DA ⇒ الصيغة (B) هي الأفضل."
        ),
        IntegrationSituationTemplate(
            id = "int_4am_2",
            level = MathLevel.AM4,
            term = AcademicTerm.T1,
            sequenceTitle = "القاسم المشترك الأكبر PGCD وتقاسم قطعة أرض",
            title = "تشجير محيط قطعة أرض مستطيلة بأشجار الزيتون",
            contextStatement = "يملك فلاح قطعة أرض مستطيلة الشكل طولها 168 m وعرضها 120 m. أراد غرس أشجار زيتون على محيطها بحيث تكون المسافة بين كل شجرتين متتاليتين متساوية وأكبر ما يمكن، مع وضع شجرة في كل ركن من أركان القطعة.",
            instructions = "1) احسب المسافة الفاصلة بين كل شجرتين متتاليتين.\n2) احسب عدد أشجار الزيتون اللازمة لغرس المحيط بالكامل.\n3) إذا كان ثمن الشجيرة الواحدة 450 DA وتكلفة الغرس الإجمالية 5400 DA، احسب التكلفة الكلية للمشروع.",
            rubric = listOf(
                RubricCriterion("الوجاهة", "إدراك أن المسافة القصوى هي PGCD(168 ; 120)", "2 ن"),
                RubricCriterion("الاستعمال السليم للأدوات", "تطبيق خوارزمية إقليدس وحساب عدد الأشجار على المحيط", "3 ن"),
                RubricCriterion("الانسجام", "حساب التكلفة الإجمالية بجمع ثمن الشجيرات وتكلفة الغرس", "2 ن"),
                RubricCriterion("الإتقان", "عرض خوارزمية إقليدس بوضوح وسلامة الوحدات", "1 ن")
            ),
            modelSolution = "1) خوارزمية إقليدس: 168 = 120×1 + 48 ؛ 120 = 48×2 + 24 ؛ 48 = 24×2 + 0.\nإذن PGCD(168 ; 120) = 24 ⇒ المسافة بين كل شجرتين هي 24 m.\n2) المحيط: P = (168 + 120) × 2 = 576 m.\nعدد الأشجار: 576 ÷ 24 = 24 شجرة.\n3) التكلفة الكلية: 24 × 450 + 5400 = 10800 + 5400 = 16200 DA."
        )
    )

    val homeworkExerciseBank: List<HomeworkExerciseEntry> = listOf(
        // ==================== 1AM ====================
        HomeworkExerciseEntry(
            id = "hw_1am_1",
            level = MathLevel.AM1,
            domain = "أنشطة عددية",
            difficulty = HomeworkDifficulty.BASIC,
            item = ExerciseItem(
                title = "الكتابة العشرية والكسور العشرية",
                points = 5L,
                statement = "1) اكتب الأعداد التالية على شكل كسر عشري: 4.75 ؛ 0.08 ؛ 12.5.\n2) رتب تصاعدياً الأعداد: 3.14 ؛ 3.4 ؛ 3.095 ؛ 3.142.",
                solution = "1) 4.75 = 475/100 ؛ 0.08 = 8/100 ؛ 12.5 = 125/10.\n2) الترتيب التصاعدي: 3.095 < 3.14 < 3.142 < 3.4."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_1am_2",
            level = MathLevel.AM1,
            domain = "أنشطة عددية",
            difficulty = HomeworkDifficulty.INTERMEDIATE,
            item = ExerciseItem(
                title = "القسمة الإقليدية وقابلية القسمة",
                points = 5L,
                statement = "1) أنجز القسمة الإقليدية للعدد 247 على 12 ثم اكتب المساواة المعبّرة عنها.\n2) من بين الأعداد: 120 ، 345 ، 712 ، 900 ، عيّن الأعداد التي تقبل القسمة على 2 و3 و5 معاً.",
                solution = "1) 247 = 12 × 20 + 7 (الحاصل 20 والباقي 7).\n2) الأعداد التي تقبل على 2 و3 و5 معاً هي: 120 و 900."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_1am_3",
            level = MathLevel.AM1,
            domain = "أنشطة هندسية",
            difficulty = HomeworkDifficulty.BASIC,
            item = ExerciseItem(
                title = "التوازي والتعامد والزوايا",
                points = 5L,
                statement = "ارسم مستقيماً (d) وعيّن نقطة A لا تنتمي إليه.\n1) أنشئ المستقيم (d1) العمودي على (d) ويشمل A.\n2) أنشئ المستقيم (d2) العمودي على (d1) ويشمل A.\n3) ما هي الوضعية النسبية للمستقيمين (d) و (d2)؟ علّل.",
                solution = "بما أن (d) ⊥ (d1) و (d2) ⊥ (d1) فإن المستقيمين (d) و (d2) متوازيان (المستقيمان العموديان على نفس المستقيم متوازيان)."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_1am_4",
            level = MathLevel.AM1,
            domain = "أنشطة هندسية",
            difficulty = HomeworkDifficulty.CHALLENGE,
            item = ExerciseItem(
                title = "حساب مساحة شكل مركّب",
                points = 5L,
                statement = "حديقة مكونة من مربع طول ضلعه 10 m ملتصق بنصف قرص قطره 10 m.\nاحسب المساحة الكلية للحديقة (خذ π ≈ 3.14).",
                solution = "مساحة المربع: 10 × 10 = 100 m².\nنصف القطر R = 5 m ⇒ مساحة نصف القرص = (3.14 × 5 × 5) ÷ 2 = 39.25 m².\nالمساحة الكلية: 139.25 m²."
            )
        ),

        // ==================== 2AM ====================
        HomeworkExerciseEntry(
            id = "hw_2am_1",
            level = MathLevel.AM2,
            domain = "أنشطة عددية",
            difficulty = HomeworkDifficulty.BASIC,
            item = ExerciseItem(
                title = "أولويات العمليات على الأعداد",
                points = 5L,
                statement = "احسب العبارات التالية مع إبراز مراحل الحساب:\nA = 24 - 6 × 3 + 5\nB = [18 + 2 × (7 - 3)] ÷ 2",
                solution = "A = 24 - 18 + 5 = 6 + 5 = 11.\nB = [18 + 2 × 4] ÷ 2 = [18 + 8] ÷ 2 = 26 ÷ 2 = 13."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_2am_2",
            level = MathLevel.AM2,
            domain = "أنشطة عددية",
            difficulty = HomeworkDifficulty.INTERMEDIATE,
            item = ExerciseItem(
                title = "الجمع الجبري للأعداد النسبية",
                points = 5L,
                statement = "احسب المجموع الجبري ثم رتب النتائج تنازلياً:\nC = (-7) + (+12) - (-4) - (+9)\nD = (+15) - (+20) + (-3) - (-10)",
                solution = "C = -7 + 12 + 4 - 9 = 0.\nD = 15 - 20 - 3 + 10 = +2.\nالترتيب التنازلي: D > C."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_2am_3",
            level = MathLevel.AM2,
            domain = "أنشطة هندسية",
            difficulty = HomeworkDifficulty.INTERMEDIATE,
            item = ExerciseItem(
                title = "التناظر المركزي ومتوازي الأضلاع",
                points = 5L,
                statement = "ABC مثلث و O منتصف [BC]. أنشئ D نظيرة A بالنسبة إلى O.\n1) ما طبيعة الرباعي ABDC؟ برّر.\n2) قارن بين الطولين AB و CD.",
                solution = "1) القطران [BC] و [AD] متناصفان في O إذن ABDC متوازي أضلاع.\n2) كل ضلعين متقابلين في متوازي الأضلاع متقايسان ومنه AB = CD."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_2am_4",
            level = MathLevel.AM2,
            domain = "تنظيم معطيات ودوال",
            difficulty = HomeworkDifficulty.CHALLENGE,
            item = ExerciseItem(
                title = "المقياس والخرائط والتناسبية",
                points = 5L,
                statement = "على خريطة بمقياس 1/200000، المسافة بين مدينتين هي 7.5 cm.\n1) احسب المسافة الحقيقية بين المدينتين بالكيلومتر.\n2) ما هي المسافة على نفس الخريطة لطريق طوله الحقيقي 28 km؟",
                solution = "1) المسافة الحقيقية: 7.5 × 200000 = 1500000 cm = 15 km.\n2) 28 km = 2800000 cm ⇒ على الخريطة: 2800000 ÷ 200000 = 14 cm."
            )
        ),

        // ==================== 3AM ====================
        HomeworkExerciseEntry(
            id = "hw_3am_1",
            level = MathLevel.AM3,
            domain = "أنشطة عددية",
            difficulty = HomeworkDifficulty.BASIC,
            item = ExerciseItem(
                title = "العمليات على الأعداد الناطقة",
                points = 5L,
                statement = "احسب واختزل الناتج إلى أقصى حد:\nE = (-5/6) + (7/4)\nF = (3/5) - (2/5) × (15/4)",
                solution = "E = (-10 + 21)/12 = 11/12.\nF = 3/5 - 30/20 = 3/5 - 3/2 = (6 - 15)/10 = -9/10."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_3am_2",
            level = MathLevel.AM3,
            domain = "أنشطة عددية",
            difficulty = HomeworkDifficulty.INTERMEDIATE,
            item = ExerciseItem(
                title = "قوى العدد 10 والكتابة العلمية",
                points = 5L,
                statement = "اكتب العدد التالي كتابة علمية ثم احصره بين قوتين متتاليتين للعدد 10:\nG = (4.5 × 10⁵ × 2 × 10⁻²) / (3 × 10⁴)",
                solution = "G = (9 × 10³) / (3 × 10⁴) = 3 × 10⁻¹.\nالحصر: 10⁻¹ ≤ G < 10⁰."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_3am_3",
            level = MathLevel.AM3,
            domain = "أنشطة هندسية",
            difficulty = HomeworkDifficulty.INTERMEDIATE,
            item = ExerciseItem(
                title = "جيب تمام زاوية حادة cos وفيثاغورس",
                points = 5L,
                statement = "EFG مثلث قائم في E حيث EF = 6 cm و FG = 10 cm.\n1) احسب الطول EG.\n2) احسب cos(EFG) ثم استنتج قيس الزاوية EFG بالتدوير إلى الوحدة.",
                solution = "1) EG² = 10² - 6² = 64 ⇒ EG = 8 cm.\n2) cos(EFG) = EF/FG = 6/10 = 0.6 ⇒ قيس الزاوية ≈ 53°."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_3am_4",
            level = MathLevel.AM3,
            domain = "أنشطة عددية",
            difficulty = HomeworkDifficulty.CHALLENGE,
            item = ExerciseItem(
                title = "الحساب الحرفي والنشر والتبسيط",
                points = 5L,
                statement = "لتكن العبارة: H = (2x - 3)(x + 4) - (x - 5).\n1) انشر وبسّط العبارة H.\n2) احسب قيمة H من أجل x = -2.",
                solution = "1) H = 2x² + 8x - 3x - 12 - x + 5 = 2x² + 4x - 7.\n2) من أجل x = -2: H = 2(4) + 4(-2) - 7 = 8 - 8 - 7 = -7."
            )
        ),

        // ==================== 4AM ====================
        HomeworkExerciseEntry(
            id = "hw_4am_1",
            level = MathLevel.AM4,
            domain = "أنشطة عددية",
            difficulty = HomeworkDifficulty.BASIC,
            item = ExerciseItem(
                title = "الجذور التربيعية وتبسيط العبارات",
                points = 5L,
                statement = "اكتب العبارة A على الشكل a√3 حيث a عدد صحيح:\nA = 2√75 - √48 + 3√12\nثم اجعل مقام الكسر 6 / √3 عدداً ناطقاً.",
                solution = "A = 2(5√3) - 4√3 + 3(2√3) = 10√3 - 4√3 + 6√3 = 12√3.\nتنطيق المقام: (6√3)/3 = 2√3."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_4am_2",
            level = MathLevel.AM4,
            domain = "أنشطة عددية",
            difficulty = HomeworkDifficulty.INTERMEDIATE,
            item = ExerciseItem(
                title = "المتطابقات الشهيرة والتحليل وحل معادلة",
                points = 5L,
                statement = "لتكن العبارة: E = (3x - 2)² - 16.\n1) انشر وبسّط العبارة E.\n2) حلّل E إلى جداء عاملين من الدرجة الأولى.\n3) حل المعادلة (3x - 6)(3x + 2) = 0.",
                solution = "1) E = 9x² - 12x + 4 - 16 = 9x² - 12x - 12.\n2) E = (3x - 2 - 4)(3x - 2 + 4) = (3x - 6)(3x + 2).\n3) للمعادلة حلان: x = 2 أو x = -2/3."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_4am_3",
            level = MathLevel.AM4,
            domain = "أنشطة هندسية",
            difficulty = HomeworkDifficulty.CHALLENGE,
            item = ExerciseItem(
                title = "خاصية طالس والنسب المثلثية (BEM)",
                points = 5L,
                statement = "في الشكل المقابل (MN)//(BC)، حيث AM = 4 cm، AB = 10 cm، AC = 15 cm، BC = 12 cm.\n[FIG:THALES|A,B,C,M,N|(MN)//(BC),AM=4,AB=10|1]\nاحسب الطولين AN و MN.",
                solution = "حسب خاصية طالس: AM/AB = AN/AC = MN/BC ⇒ 4/10 = AN/15 = MN/12.\nومنه: AN = (4 × 15)/10 = 6 cm ، و MN = (4 × 12)/10 = 4.8 cm."
            )
        ),
        HomeworkExerciseEntry(
            id = "hw_4am_4",
            level = MathLevel.AM4,
            domain = "تنظيم معطيات ودوال",
            difficulty = HomeworkDifficulty.CHALLENGE,
            item = ExerciseItem(
                title = "الدالة التآلفية والتمثيل البياني (BEM)",
                points = 5L,
                statement = "f دالة تآلفية بحيث f(1) = 1 و f(3) = 5.\n[FIG:FUNC_GRAPH|O,I,J,(df)|f(x)=2x-1|1]\n1) عيّن العبارة الجبرية للدالة f.\n2) احسب العدد الذي صورته 9 بالدالة f.",
                solution = "1) a = (5 - 1)/(3 - 1) = 4/2 = 2. ومن f(1) = 1 نجد 2(1) + b = 1 ⇒ b = -1.\nإذن f(x) = 2x - 1.\n2) 2x - 1 = 9 ⇒ 2x = 10 ⇒ x = 5."
            )
        )
    )

    fun buildHomeworkSeries(
        level: MathLevel,
        term: AcademicTerm,
        seriesTitle: String,
        selectedEntries: List<HomeworkExerciseEntry>,
        docType: AssessmentType = AssessmentType.HOMEWORK
    ): AssessmentDoc {
        val exercises = selectedEntries.mapIndexed { idx, entry ->
            entry.item.copy(title = "التمرين ${idx + 1}: ${entry.item.title}")
        }
        val totalPts = exercises.sumOf { it.points }.coerceIn(1L, 40L)
        return AssessmentDoc(
            title = seriesTitle.ifBlank { "سلسلة تمارين منزلية — ${level.arabicLabel}" },
            docType = docType.code,
            level = level.code,
            term = term.code,
            durationLabel = if (docType == AssessmentType.HOMEWORK) "واجب منزلي" else "حصة دعم / عطلة",
            totalPoints = totalPts,
            exercises = exercises
        )
    }
}
