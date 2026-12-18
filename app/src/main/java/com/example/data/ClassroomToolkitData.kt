package com.example.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

data class SolverStepResult(
    val title: String,
    val finalAnswer: String,
    val steps: List<String>
)

object MathStepSolver {

    fun solvePgcdEuclidean(rawA: Long, rawB: Long): SolverStepResult {
        val a0 = abs(rawA)
        val b0 = abs(rawB)
        if (a0 == 0L || b0 == 0L) {
            return SolverStepResult(
                title = "خوارزمية إقليدس",
                finalAnswer = "يرجى إدخال عددين طبيعيين غير معدومين",
                steps = emptyList()
            )
        }
        var x = maxOf(a0, b0)
        var y = minOf(a0, b0)
        val steps = mutableListOf<String>()
        while (y != 0L) {
            val q = x / y
            val r = x % y
            steps.add("$x = $y × $q + $r")
            x = y
            y = r
        }
        val pgcd = x
        val ppcm = (a0 / pgcd) * b0
        val numRed = a0 / pgcd
        val denRed = b0 / pgcd
        steps.add("آخر باقي غير معدوم هو: $pgcd")
        steps.add("المضاعف المشترك الأصغر: PPCM($a0 ; $b0) = $ppcm")
        steps.add("الكسر غير القابل للاختزال: $a0/$b0 = $numRed/$denRed")
        return SolverStepResult(
            title = "PGCD($a0 ; $b0)",
            finalAnswer = "PGCD($a0 ; $b0) = $pgcd  •  الكسر المختزل: $numRed/$denRed",
            steps = steps
        )
    }

    fun simplifySquareRoot(rawN: Long): SolverStepResult {
        if (rawN < 0L) {
            return SolverStepResult("تبسيط الجذر التربيعي", "لا يوجد جذر تربيعي حقيقي لعدد سالب", emptyList())
        }
        if (rawN == 0L || rawN == 1L) {
            return SolverStepResult("√$rawN", "√$rawN = $rawN", listOf("الجذر التربيعي للعدد $rawN يساوي $rawN."))
        }
        var outside = 1L
        var remaining = rawN
        var factor = 2L
        while (factor * factor <= remaining) {
            while (remaining % (factor * factor) == 0L) {
                outside *= factor
                remaining /= (factor * factor)
            }
            factor++
        }
        val steps = mutableListOf<String>()
        val finalStr = when {
            remaining == 1L -> {
                steps.add("$rawN = $outside² (مربع تام)")
                steps.add("√$rawN = √($outside²) = $outside")
                "√$rawN = $outside"
            }
            outside == 1L -> {
                steps.add("العدد $rawN لا يقبل القسمة على أي مربع تام أكبر من 1.")
                steps.add("القيمة التقريبية: √$rawN ≈ ${String.format(Locale.US, "%.4f", sqrt(rawN.toDouble()))}")
                "√$rawN (مبسّط لأقصى حد)"
            }
            else -> {
                val sq = outside * outside
                steps.add("نبحث عن أكبر مربع تام يقسم $rawN: نجد $rawN = $sq × $remaining")
                steps.add("√$rawN = √($sq × $remaining) = √$sq × √$remaining = ${outside}√$remaining")
                steps.add("القيمة التقريبية: ≈ ${String.format(Locale.US, "%.4f", sqrt(rawN.toDouble()))}")
                "√$rawN = ${outside}√$remaining"
            }
        }
        return SolverStepResult("تبسيط √$rawN", finalStr, steps)
    }

    /** Solves a*x + b = c*x + d */
    fun solveLinearEquation(a: Double, b: Double, c: Double, d: Double): SolverStepResult {
        fun fmt(v: Double): String =
            if (v == v.toLong().toDouble()) v.toLong().toString()
            else String.format(Locale.US, "%.3f", v).trimEnd('0').trimEnd('.')

        val lhs = a - c
        val rhs = d - b
        val eqStr = "${fmt(a)}x + (${fmt(b)}) = ${fmt(c)}x + (${fmt(d)})"
        val steps = mutableListOf(
            "المعادلة الأصلية: $eqStr",
            "ننقل المجاهيل في طرف والمعاليم في الطرف الآخر: (${fmt(a)} - ${fmt(c)})x = ${fmt(d)} - (${fmt(b)})",
            "بعد التبسيط: ${fmt(lhs)}x = ${fmt(rhs)}"
        )
        return when {
            abs(lhs) < 1e-9 && abs(rhs) < 1e-9 -> SolverStepResult(
                title = "حل المعادلة",
                finalAnswer = "المعادلة تقبل ما لا نهاية من الحلول (كل عدد حقيقي حل لها)",
                steps = steps + "0 × x = 0 محققة دوماً."
            )
            abs(lhs) < 1e-9 -> SolverStepResult(
                title = "حل المعادلة",
                finalAnswer = "المعادلة مستحيلة (لا تقبل أي حل)",
                steps = steps + "0 × x = ${fmt(rhs)} مستحيلة."
            )
            else -> {
                val x = rhs / lhs
                steps.add("نقسم الطرفين على ${fmt(lhs)}: x = ${fmt(rhs)} / ${fmt(lhs)} = ${fmt(x)}")
                SolverStepResult(
                    title = "حل المعادلة",
                    finalAnswer = "الحل الوحيد للمعادلة هو: x = ${fmt(x)}",
                    steps = steps
                )
            }
        }
    }

    /** Finds affine function f(x) = ax + b passing through A(x1, y1) and B(x2, y2) */
    fun solveAffineFunction(x1: Double, y1: Double, x2: Double, y2: Double): SolverStepResult {
        fun fmt(v: Double): String =
            if (v == v.toLong().toDouble()) v.toLong().toString()
            else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')

        if (abs(x2 - x1) < 1e-9) {
            return SolverStepResult(
                title = "تعيين الدالة التآلفية",
                finalAnswer = "خطأ: يجب أن يكون x1 ≠ x2 لتعريف دالة تآلفية",
                steps = emptyList()
            )
        }
        val a = (y2 - y1) / (x2 - x1)
        val b = y1 - a * x1
        val bSign = if (b >= 0) "+ ${fmt(b)}" else "- ${fmt(abs(b))}"
        val expr = if (abs(b) < 1e-9) "f(x) = ${fmt(a)}x (دالة خطية)" else "f(x) = ${fmt(a)}x $bSign"
        val steps = listOf(
            "حساب المعامل a: a = (y2 - y1) / (x2 - x1) = (${fmt(y2)} - ${fmt(y1)}) / (${fmt(x2)} - ${fmt(x1)}) = ${fmt(a)}",
            "حساب المعامل b بالتعويض بالنقطة A(${fmt(x1)} ; ${fmt(y1)}): b = ${fmt(y1)} - (${fmt(a)}) × (${fmt(x1)}) = ${fmt(b)}",
            "ومنه العبارة الجبرية للدالة هي: $expr"
        )
        return SolverStepResult("الدالة التآلفية", expr, steps)
    }
}

data class RevisionSummarySheet(
    val id: String,
    val level: MathLevel,
    val term: AcademicTerm,
    val domain: String,
    val title: String,
    val keyRules: List<String>,
    val commonMistakes: List<String>,
    val workedExamples: List<String>
) {
    fun toLessonNote(): LessonNote = LessonNote(
        level = level.code,
        term = term.code,
        domain = domain,
        sequenceTitle = "ملخص مراجعة نهائية — ${level.arabicLabel}",
        resourceTitle = title,
        templateStyle = NoteTemplateStyle.STANDARD.code,
        durationMinutes = 60L,
        targetCompetency = "مراجعة مركّزة وتثبيت أهم القوانين وتجنّب الأخطاء الشائعة قبل الفرض أو الاختبار.",
        warmUpStage = "أهم القوانين والخواص الأساسية:\n" + keyRules.joinToString("\n") { "• $it" },
        warmUpEval = "• استرجع شفهياً وعلى الألواح نص القوانين الأساسية الواردة في الملخص.\n• متى نطبّق كل خاصية؟",
        discoveryStage = "أمثلة نموذجية محلولة:\n" + workedExamples.joinToString("\n") { "• $it" },
        discoveryEval = "• حدّد الخطوة المفتاحية في حل كل مثال نموذجي.\n• اقترح طريقة ثانية إن أمكنت.",
        summaryStage = "أخطاء شائعة يجب تجنّبها يوم الاختبار:\n" + commonMistakes.joinToString("\n") { "⚠ $it" },
        summaryEval = "• أعطِ مثالاً مضاداً يثبت خطأ كل اعتقاد شائع مذكور.\n• كيف تتحقق من صحة نتيجتك؟",
        applicationStage = "تطبيق سريع: أعد حل الأمثلة أعلاه دون النظر إلى الحل ثم قارن خطواتك.",
        applicationEval = "• حل التطبيق الفردي في مدة محددة مع احترام الدقة والتعليل والمنهجية.",
        pedagogicalNotes = "بطاقة مراجعة مركزة جاهزة للتوزيع على التلاميذ."
    )
}

data class TenureQuizQuestion(
    val id: String,
    val category: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class QuickFormulaCard(
    val level: MathLevel,
    val title: String,
    val formulas: List<String>
)

object RevisionAndTenureCatalog {

    val revisionSheets: List<RevisionSummarySheet> = listOf(
        // 1AM
        RevisionSummarySheet(
            id = "rev_1am_num",
            level = MathLevel.AM1,
            term = AcademicTerm.T1,
            domain = "أنشطة عددية",
            title = "ملخص الأعداد العشرية، الكسور، والقسمة الإقليدية",
            keyRules = listOf(
                "الضرب في 10 أو 100 أو 1000 يزيح الفاصلة نحو اليمين بمرتبة أو مرتبتين أو ثلاث.",
                "القسمة على 10 أو 100 أو 1000 تزيح الفاصلة نحو اليسار.",
                "في القسمة الإقليدية: المقسوم = القاسم × الحاصل + الباقي، مع الباقي < القاسم دوماً.",
                "يقبل عدد القسمة على 3 إذا كان مجموع أرقامه من مضاعفات 3، وعلى 9 إذا كان من مضاعفات 9."
            ),
            commonMistakes = listOf(
                "الاعتقاد أن 3.12 أكبر من 3.4 لأن 12 > 4 (الصحيح: نضيف صفراً 3.40 > 3.12).",
                "نسيان الشرط (الباقي أصغر تماماً من القاسم) في القسمة الإقليدية."
            ),
            workedExamples = listOf(
                "قارن 4.08 و 4.2: نكتب 4.2 = 4.20 إذن 4.08 < 4.20.",
                "القسمة الإقليدية لـ 157 على 12: 157 = 12 × 13 + 1 (الباقي 1 < 12)."
            )
        ),
        RevisionSummarySheet(
            id = "rev_1am_geo",
            level = MathLevel.AM1,
            term = AcademicTerm.T2,
            domain = "أنشطة هندسية",
            title = "ملخص المساحات والمحيطات والتناظر المحوري",
            keyRules = listOf(
                "محيط المستطيل = (الطول + العرض) × 2  |  مساحته = الطول × العرض.",
                "مساحة المثلث القائم = (جداء الضلعين القائمين) ÷ 2.",
                "محيط الدائرة = 2 × π × R = D × π  |  مساحة القرص = π × R × R.",
                "التناظر المحوري يحفظ الأطوال، الأقياس، المساحات، والاستقامية."
            ),
            commonMistakes = listOf(
                "الخلط بين نصف القطر R والقطر D عند حساب مساحة القرص.",
                "استعمال وحدات مختلفة (مثل m و cm) في نفس الحساب دون تحويل."
            ),
            workedExamples = listOf(
                "قرص قطره 10 cm ⇒ نصف قطره R = 5 cm ⇒ المساحة ≈ 3.14 × 5 × 5 = 78.5 cm²."
            )
        ),

        // 2AM
        RevisionSummarySheet(
            id = "rev_2am_num",
            level = MathLevel.AM2,
            term = AcademicTerm.T1,
            domain = "أنشطة عددية",
            title = "ملخص أولويات العمليات والأعداد النسبية والكسور",
            keyRules = listOf(
                "الأولوية للأقواس الداخلية أولاً، ثم الضرب والقسمة، ثم الجمع والطرح من اليسار إلى اليمين.",
                "توزيع الضرب على الجمع والطرح: k × (a + b) = k×a + k×b.",
                "لطرح عدد نسبي نضيف معاكسه: a - (-b) = a + b.",
                "لجمع كسرين بمقامين مختلفين نوحّد المقامات أولاً ثم نجمع البسطين."
            ),
            commonMistakes = listOf(
                "إنجاز الجمع قبل الضرب في عبارة مثل 5 + 3 × 2 (الناتج الصحيح 11 وليس 16).",
                "جمع المقامين عند جمع كسرين (المقام الموحد لا يُجمع أبداً)."
            ),
            workedExamples = listOf(
                "احسب: A = 20 - 4 × 3 + 2 = 20 - 12 + 2 = 10.",
                "احسب: B = (-5) - (-9) + (-3) = -5 + 9 - 3 = +1."
            )
        ),
        RevisionSummarySheet(
            id = "rev_2am_geo",
            level = MathLevel.AM2,
            term = AcademicTerm.T2,
            domain = "أنشطة هندسية",
            title = "ملخص الزوايا والتوازي ومتوازي الأضلاع",
            keyRules = listOf(
                "مجموع أقياس زوايا أي مثلث يساوي 180°.",
                "إذا قطع مستقيم مستقيمين متوازيين فإن كل زاويتين متبادلتين داخلياً (أو متماثلتين) متقايستان.",
                "متوازي الأضلاع: قطراه متناصفان، وكل ضلعين متقابلين متوازيان ومتقايسان، وكل زاويتين متقابلتين متقايستان.",
                "المتباينة المثلثية: لإنشاء مثلث يجب أن يكون طول أطول ضلع أصغر من مجموع طولي الضلعين الآخرين."
            ),
            commonMistakes = listOf(
                "الاستنتاج بالتبادل الداخلي دون التأكد أولاً من توفر شرط التوازي في المعطيات."
            ),
            workedExamples = listOf(
                "في متوازي أضلاع ABCD، إذا كانت الزاوية A = 65° فإن الزاوية C = 65° والزاوية B = 180° - 65° = 115°."
            )
        ),

        // 3AM
        RevisionSummarySheet(
            id = "rev_3am_num",
            level = MathLevel.AM3,
            term = AcademicTerm.T2,
            domain = "أنشطة عددية",
            title = "ملخص القوى والكتابة العلمية والحساب الحرفي",
            keyRules = listOf(
                "قواعد قوى 10: 10ᵐ × 10ⁿ = 10ᵐ⁺ⁿ ، 10ᵐ / 10ⁿ = 10ᵐ⁻ⁿ ، (10ᵐ)ⁿ = 10ᵐˣⁿ.",
                "الكتابة العلمية للعدد هي a × 10ⁿ حيث 1 ≤ a < 10 (رقم واحد غير معدوم قبل الفاصلة).",
                "قاعدة حذف الأقواس: إذا سبق القوس إشارة (-) نعكس جميع إشارات الحدود داخله.",
                "حل معادلة من الدرجة الأولى: عزل المجاهيل في طرف والمعاليم في طرف مع تغيير الإشارة عند النقل."
            ),
            commonMistakes = listOf(
                "كتابة 25 × 10³ ككتابة علمية (الصحيح 2.5 × 10⁴ لأن 25 ≥ 10).",
                "نسيان عكس إشارة الحد الثاني عند حذف قوس مسبوق بـ (-)، مثل -(x - 4) = -x + 4."
            ),
            workedExamples = listOf(
                "0.0042 = 4.2 × 10⁻³  |  الحصر: 10⁻³ ≤ 4.2 × 10⁻³ < 10⁻²."
            )
        ),
        RevisionSummarySheet(
            id = "rev_3am_geo",
            level = MathLevel.AM3,
            term = AcademicTerm.T2,
            domain = "أنشطة هندسية",
            title = "ملخص خاصية فيثاغورس والدائرة المحيطة و cos",
            keyRules = listOf(
                "فيثاغورس (في مثلث قائم في B): AC² = AB² + BC² (الوتر هو الضلع المقابل للزاوية القائمة).",
                "في مثلث قائم، طول المتوسط المتعلق بالوتر يساوي نصف طول الوتر.",
                "إذا كان أحد أضلاع مثلث قطراً لدائرة محيطة به فإن هذا المثلث قائم.",
                "جيب تمام زاوية حادة: cos(α) = طول الضلع المجاور ÷ طول الوتر (محصور دوماً بين 0 و 1)."
            ),
            commonMistakes = listOf(
                "جمع مربع الوتر مع مربع ضلع قائم عند البحث عن ضلع قائم (الصحيح: نطرح من مربع الوتر)."
            ),
            workedExamples = listOf(
                "ABC قائم في A حيث AB = 6 و BC = 10 ⇒ AC² = 10² - 6² = 64 ⇒ AC = 8 cm."
            )
        ),

        // 4AM (BEM)
        RevisionSummarySheet(
            id = "rev_4am_num",
            level = MathLevel.AM4,
            term = AcademicTerm.T2,
            domain = "أنشطة عددية",
            title = "مراجعة شهادة BEM: PGCD، الجذور، المتطابقات، والمعادلات",
            keyRules = listOf(
                "خوارزمية إقليدس: PGCD هو آخر باقي غير معدوم. يُستعمل لاختزال الكسور وحل مسائل التقاسم الأكبر.",
                "خواص الجذور: √(a×b) = √a × √b ، √(a/b) = √a / √b ، √(a²) = a (لـ a ≥ 0).",
                "المتطابقات الشهيرة: (a+b)² = a²+2ab+b² | (a-b)² = a²-2ab+b² | a²-b² = (a-b)(a+b).",
                "معادلة الجداء المعدوم: A×B = 0 معناه A = 0 أو B = 0.",
                "المتراجحات: عند الضرب أو القسمة على عدد سالب نعكس اتجاه المتراجحة فوراً!"
            ),
            commonMistakes = listOf(
                "الخطأ القاتل: √(a + b) ≠ √a + √b (لا يُوزّع الجذر أبداً على الجمع أو الطرح!).",
                "نسيان الحد الأوسط (2ab) في (a+b)² أو (a-b)².",
                "نسيان عكس اتجاه المتراجحة عند القسمة على عدد سالب مثل -3x ≥ 6 ⇒ x ≤ -2."
            ),
            workedExamples = listOf(
                "حلّل: E = (2x - 1)² - 9 = (2x - 1 - 3)(2x - 1 + 3) = (2x - 4)(2x + 2).",
                "بسّط: √75 - 2√12 = 5√3 - 4√3 = √3."
            )
        ),
        RevisionSummarySheet(
            id = "rev_4am_geo",
            level = MathLevel.AM4,
            term = AcademicTerm.T3,
            domain = "تنظيم معطيات ودوال",
            title = "مراجعة شهادة BEM: طالس، النسب المثلثية، الأشعة، والدوال",
            keyRules = listOf(
                "خاصية طالس: مع التوازي (MN)//(BC) نكتب AM/AB = AN/AC = MN/BC. والعكسية تُستعمل لإثبات التوازي (مع ذكر شرط استقامية النقط بنفس الترتيب).",
                "النسب المثلثية: cos = مجاور/وتر | sin = مقابل/وتر | tan = مقابل/مجاور | sin²x + cos²x = 1.",
                "الأشعة والمعالم: AB(xB-xA ; yB-yA) ، الطول AB = √[(xB-xA)² + (yB-yA)²] ، منتصف [AB] هو ((xA+xB)/2 ; (yA+yB)/2).",
                "الدالة الخطية f(x) = ax (يمر تمثيلها بالمبدأ O). الدالة التآلفية g(x) = ax + b (تقطع محور التراتيب في b)."
            ),
            commonMistakes = listOf(
                "نسيان ذكر شرط «النقط على استقامية وبنفس الترتيب» عند إثبات التوازي بعكسية طالس.",
                "قلب إحداثيتي البداية والنهاية في مركبتي الشعاع AB (الصحيح دائماً: النهاية ناقص البداية)."
            ),
            workedExamples = listOf(
                "A(1; 2) و B(4; 6) ⇒ الشعاع AB(3 ; 4) ⇒ الطول AB = √(3² + 4²) = √25 = 5."
            )
        )
    )

    val quickFormulas: List<QuickFormulaCard> = listOf(
        QuickFormulaCard(
            MathLevel.AM1,
            "أهم قوانين 1 متوسط",
            listOf(
                "مساحة المستطيل = L × l | المحيط = (L + l) × 2",
                "مساحة المثلث القائم = (a × b) ÷ 2",
                "محيط الدائرة = 2πR | مساحة القرص = πR²"
            )
        ),
        QuickFormulaCard(
            MathLevel.AM2,
            "أهم قوانين 2 متوسط",
            listOf(
                "مجموع زوايا المثلث = 180°",
                "مساحة متوازي الأضلاع = القاعدة × الارتفاع",
                "النسبة المئوية للجزء = (الجزء ÷ الكل) × 100"
            )
        ),
        QuickFormulaCard(
            MathLevel.AM3,
            "أهم قوانين 3 متوسط",
            listOf(
                "فيثاغورس: الوتر² = الضلع1² + الضلع2²",
                "cos(α) = المجاور ÷ الوتر",
                "حجم الهرم / المخروط = (مساحة القاعدة × الارتفاع) ÷ 3"
            )
        ),
        QuickFormulaCard(
            MathLevel.AM4,
            "أهم قوانين 4 متوسط (BEM)",
            listOf(
                "(a ± b)² = a² ± 2ab + b²  |  a² - b² = (a-b)(a+b)",
                "tan(α) = sin(α) / cos(α)  |  sin²(α) + cos²(α) = 1",
                "المسافة AB = √[(xB - xA)² + (yB - yA)²]",
                "معامل الدالة التآلفية: a = [f(x2) - f(x1)] / (x2 - x1)"
            )
        )
    )

    val tenureQuestions: List<TenureQuizQuestion> = listOf(
        TenureQuizQuestion(
            id = "tq_1",
            category = "بيداغوجيا الجيل الثاني",
            question = "ما هو الدور الأساسي لـ «الوضعية الانطلاقية الأم» في بداية المقطع التعلمي؟",
            options = listOf(
                "تقويم التلاميذ ومنحهم علامة عددية فورية",
                "إثارة فضول التلاميذ وتحديد الموارد المعرفية المستهدفة طيلة المقطع",
                "استبدال التمارين المنزلية في نهاية الفصل",
                "تقديم ملخص جاهز لجميع القوانين مباشرة"
            ),
            correctIndex = 1,
            explanation = "الوضعية الانطلاقية الأم تُطرح في بداية المقطع لإثارة الدافعية وتشخيص التصورات، وتُحلّ جزئياً كلما تم إرساء مورد معرفي جديد."
        ),
        TenureQuizQuestion(
            id = "tq_2",
            category = "التشريع المدرسي",
            question = "ما هي الوثيقة الرسمية التي يُدوّن فيها الأستاذ يومياً عنوان الدرس، الواجبات المنزلية، والملاحظات لكل فوج؟",
            options = listOf(
                "الكراس اليومي فقط",
                "دفتر النصوص (Cahier de textes)",
                "سجل الغيابات الإداري",
                "بطاقة الرغبات"
            ),
            correctIndex = 1,
            explanation = "دفتر النصوص وثيقة رسمية وبيداغوجية وإدارية ملزمة تُثبت التقدم في البرنامج وتُراقب من طرف المدير والمفتش."
        ),
        TenureQuizQuestion(
            id = "tq_3",
            category = "التقويم البيداغوجي",
            question = "ما هي الصيغة القانونية لحساب المعدل الفصلي لمادة الرياضيات في التعليم المتوسط بالجزائر؟",
            options = listOf(
                "(التقويم المستمر + الفرض + الاختبار) ÷ 3",
                "(التقويم المستمر + الفرض + الاختبار × 2) ÷ 4",
                "(الفرض × 2 + الاختبار × 3) ÷ 5",
                "(التقويم المستمر × 2 + الاختبار × 2) ÷ 4"
            ),
            correctIndex = 1,
            explanation = "يحسب المعدل الفصلي في المتوسط بجمع نقطة التقويم المستمر + نقطة الفرض + (نقطة الاختبار × 2) ثم القسمة على 4."
        ),
        TenureQuizQuestion(
            id = "tq_4",
            category = "بيداغوجيا الجيل الثاني",
            question = "أيّ من المعايير التالية يُعدّ معياراً أساسياً (حدّاً أدنى) في شبكة تقويم الوضعية الإدماجية؟",
            options = listOf(
                "الإتقان ونظافة الورقة فقط",
                "الوجاهة، الاستعمال السليم للأدوات الرياضية، والانسجام",
                "سرعة إنهاء التلميذ للورقة",
                "عدد الصفحات المكتوبة"
            ),
            correctIndex = 1,
            explanation = "المعايير الأساسية (الحد الأدنى) هي: الوجاهة (التفسير السليم)، الاستعمال السليم للأدوات الرياضية، والانسجام؛ أما الإتقان فمعيار إضافي."
        ),
        TenureQuizQuestion(
            id = "tq_5",
            category = "تسيير القسم",
            question = "عند ملاحظة تعثّر أغلبية القسم في مفهوم معين خلال حصة الإرساء، ما التصرف البيداغوجي السليم؟",
            options = listOf(
                "مواصلة الدرس بسرعة لإنهاء التدرج السنوي",
                "إيقاف الشرح وإجراء معالجة آنية بتبسيط الوضعية وإعطاء مثال ملموس",
                "تكليف التلاميذ بحفظ القاعدة في المنزل",
                "إلغاء الدرس بالكامل"
            ),
            correctIndex = 1,
            explanation = "التقويم التكويني يهدف لرصد الصعوبات آنياً وتعديل المسار البيداغوجي قبل الانتقال إلى مرحلة التطبيق."
        ),
        TenureQuizQuestion(
            id = "tq_6",
            category = "التشريع المدرسي",
            question = "من يرأس لجنة الترسيم (التثبيت) للأستاذ المتربص في التعليم المتوسط؟",
            options = listOf(
                "مدير المتوسطة",
                "مفتش التعليم المتوسط للمادة (الرياضيات)",
                "رئيس جمعية أولياء التلاميذ",
                "مستشار التربية"
            ),
            correctIndex = 1,
            explanation = "تتكون لجنة التثبيت من مفتش المادة رئيساً، ومدير المؤسسة وأستاذ مرسم في نفس المادة عضوين."
        ),
        TenureQuizQuestion(
            id = "tq_7",
            category = "التقويم البيداغوجي",
            question = "متى يُنجز التقويم التشخيصي وما الهدف منه؟",
            options = listOf(
                "في نهاية السنة لترتيب التلاميذ",
                "في بداية السنة أو المقطع لقياس المكتسبات القبلية وتخطيط المعالجة",
                "بعد الامتحان النهائي فقط",
                "للمتفوقين فقط"
            ),
            correctIndex = 1,
            explanation = "التقويم التشخيصي غير منقّط في المعدل الفصلي، ويهدف لتحديد النقائص القبلية ومعالجتها قبل بناء التعلمات الجديدة."
        ),
        TenureQuizQuestion(
            id = "tq_8",
            category = "التشريع المدرسي",
            question = "في حالة وقوع حادث مدرسي لتلميذ داخل القاعة أثناء حصة الرياضيات، ما هو الإجراء الأول الواجب على الأستاذ؟",
            options = listOf(
                "مغادرة القسم فوراً وترك التلاميذ بمفردهم",
                "إسعاف التلميذ أولياً وإبلاغ الإدارة فوراً عبر تلميذ ثم تحرير تقرير مفصل عن الحادث",
                "انتظار نهاية الحصة لإبلاغ المدير",
                "الاتصال بالولي دون إعلام الإدارة"
            ),
            correctIndex = 1,
            explanation = "يُمنع ترك التلاميذ دون حراسة؛ يُسعف المصاب وتُبلّغ الإدارة فوراً ويُحرّر تقرير كتابي يوضح ظروف الحادث بدقة."
        ),
        TenureQuizQuestion(
            id = "tq_9",
            category = "بيداغوجيا الجيل الثاني",
            question = "ما هو الترتيب المنهجي السليم لمراحل بناء درس رياضيات وفق الجيل الثاني؟",
            options = listOf(
                "الحوصلة ← التطبيق ← وضعية الانطلاق",
                "استحضار المكتسبات ← وضعية تعلمية (بحث واكتشاف) ← الحوصلة (المعرفة) ← إعادة الاستثمار",
                "التطبيق ← التقييم ← الشرح النظري",
                "إملاء الدرس ← حل فرض محروس"
            ),
            correctIndex = 1,
            explanation = "تعتمد المقاربة بالكفاءات على بناء المعرفة انطلاقاً من وضعية مشكلة يقود فيها التلميذ البحث بإشراف الأستاذ ثم الحوصلة والاستثمار."
        ),
        TenureQuizQuestion(
            id = "tq_10",
            category = "التشريع المدرسي",
            question = "كم يبلغ الحجم الساعي الأسبوعي القانوني لأستاذ التعليم المتوسط (مادة الرياضيات)؟",
            options = listOf(
                "18 ساعة أسبوعياً",
                "22 ساعة أسبوعياً",
                "26 ساعة أسبوعياً",
                "15 ساعة أسبوعياً"
            ),
            correctIndex = 1,
            explanation = "الحجم الساعي القانوني لأستاذ التعليم المتوسط هو 22 ساعة أسبوعياً، وتُحتسب الساعات الإضافية فوق هذا النصاب."
        )
    )
}
