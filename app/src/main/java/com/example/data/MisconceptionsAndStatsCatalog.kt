package com.example.data

import kotlin.math.roundToInt

enum class StatChartStyle(val code: String, val arabicLabel: String) {
    BAR("BAR", "أعمدة بيانية"),
    PIE("PIE", "مخطط دائري (أقراص)"),
    POLYGON("POLYGON", "مضلع تكراري");

    companion object {
        fun fromCode(raw: String): StatChartStyle =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: BAR
    }
}

data class StatEntry(
    val label: String,
    val count: Int,
    val numericMidpoint: Double? = null
)

data class StatRowComputation(
    val label: String,
    val count: Int,
    val relativeFreqPercent: Double,
    val cumulativeUp: Int,
    val cumulativeDown: Int,
    val sectorAngleDeg: Double
)

data class StatSummaryResult(
    val totalCount: Int,
    val rows: List<StatRowComputation>,
    val mean: Double?,
    val medianLabel: String,
    val modeLabel: String,
    val rangeValue: Double?,
    val stepsExplanation: List<String>
)

data class StatPresetDataset(
    val id: String,
    val level: MathLevel,
    val title: String,
    val rawPairs: String,
    val defaultStyle: StatChartStyle
)

data class MathMisconceptionItem(
    val id: String,
    val level: MathLevel,
    val sequenceTitle: String,
    val errorTitle: String,
    val wrongStudentWork: String,
    val correctWork: String,
    val pedagogicalDiagnosis: String,
    val remediationActivity: String,
    val targetPoints: Long = 5L
)

object MisconceptionsAndStatsCatalog {

    val misconceptions: List<MathMisconceptionItem> = listOf(
        // 1AM
        MathMisconceptionItem(
            id = "misc_1am_dec",
            level = MathLevel.AM1,
            sequenceTitle = "الأعداد الطبيعية والأعداد العشرية",
            errorTitle = "مقارنة عددين عشريين حسب عدد الأرقام بعد الفاصلة",
            wrongStudentWork = "3,14 > 3,5  (لأن 14 أكبر من 5)",
            correctWork = "3,14 < 3,50 لأن رقم الأعشار 1 < 5",
            pedagogicalDiagnosis = "يتعامل التلميذ مع الجزء العشري كعدد طبيعي مستقل دون مراعاة رتبة كل رقم أو موازنة الأصفار غير الضرورية.",
            remediationActivity = "النشاط العلاجي:\n1) أضف أصفاراً مساعدة لمساواة عدد الأرقام بعد الفاصلة في: 4,2 و 4,19 و 4,205.\n2) رتّب تنازلياً: 7,8 ؛ 7,75 ؛ 7,801 ؛ 7,09."
        ),
        MathMisconceptionItem(
            id = "misc_1am_frac",
            level = MathLevel.AM1,
            sequenceTitle = "الكتابات الكسرية",
            errorTitle = "جمع البسطين والمقامين معاً عند جمع كسرين",
            wrongStudentWork = "2/3 + 1/5 = 3/8",
            correctWork = "2/3 + 1/5 = 10/15 + 3/15 = 13/15",
            pedagogicalDiagnosis = "يعمّم التلميذ قاعدة الضرب البسيطة على الجمع دون إدراك أن الكسرين يمثلان أجزاءً من وحدات مختلفة التقسيم.",
            remediationActivity = "النشاط العلاجي (تمثيل بالأشرطة):\n1) لوّن 1/2 شريط ثم 1/4 من شريط مماثل وقسّم الأول إلى أرباع.\n2) احسب: 3/4 + 1/8  و  5/6 − 1/3."
        ),
        MathMisconceptionItem(
            id = "misc_1am_angle",
            level = MathLevel.AM1,
            sequenceTitle = "الزوايا والتناظر المحوري",
            errorTitle = "قراءة التدريج الخاطئ في المنقلة للزاوية المنفرجة",
            wrongStudentWork = "قياس زاوية منفرجة يقرأه التلميذ 60° بدل 120°",
            correctWork = "نبدأ العد دائماً من تدريج 0° المنطبق على الضلع الأول فتكون القراءة 120°",
            pedagogicalDiagnosis = "وجود تدريجين متعاكسين على المنقلة يربك التلميذ إذا لم يحدد نوع الزاوية (حادة أم منفرجة) قبل القراءة.",
            remediationActivity = "النشاط العلاجي:\nصنّف كل زاوية ذهنياً (حادة/منفرجة) قبل استعمال المنقلة، ثم قس الزوايا: AOB = 45° و COD = 135°."
        ),
        // 2AM
        MathMisconceptionItem(
            id = "misc_2am_prio",
            level = MathLevel.AM2,
            sequenceTitle = "العمليات على الأعداد الطبيعية والعشرية",
            errorTitle = "تجاهل أولوية الضرب والقسمة على الجمع والطرح",
            wrongStudentWork = "A = 4 + 3 × 5 = 7 × 5 = 35",
            correctWork = "A = 4 + (3 × 5) = 4 + 15 = 19",
            pedagogicalDiagnosis = "يتّبع التلميذ القراءة الخطية من اليسار لليمين كما في الحساب الذهني البسيط دون تطبيق هرم الأولويات.",
            remediationActivity = "النشاط العلاجي (تلوين العملية الأولى):\nضع خطاً تحت العملية ذات الأولوية ثم احسب:\nB = 18 − 2 × 6 + 4\nC = 24 ÷ (4 + 2) × 3"
        ),
        MathMisconceptionItem(
            id = "misc_2am_rel",
            level = MathLevel.AM2,
            sequenceTitle = "الأعداد النسبية",
            errorTitle = "الخلط بين قاعدة جمع عددين سالبين وقاعدة جدائهما",
            wrongStudentWork = "(-4) + (-5) = +9",
            correctWork = "(-4) + (-5) = -9  (خسارة 4 ثم خسارة 5 = خسارة 9)",
            pedagogicalDiagnosis = "يردّد التلميذ عبارة «ناقص في ناقص يساوي زائد» ويطبّقها عشوائياً على الجمع أيضاً.",
            remediationActivity = "النشاط العلاجي (نموذج الربح والخسارة أو المستقيم المدرّج):\nاحسب مميّزاً بين الجمع والضرب:\n(-7) + (-3) = ?  ،  (-7) × (-3) = ?  ،  (-8) − (-2) = ?"
        ),
        MathMisconceptionItem(
            id = "misc_2am_tri",
            level = MathLevel.AM2,
            sequenceTitle = "المثلث والدائرة",
            errorTitle = "تطبيق المتباينة المثلثية بالجمع دون التحقق من أكبر ضلع",
            wrongStudentWork = "أطوال: 3cm و 4cm و 8cm تصلح لرسم مثلث لأن 4+8 > 3",
            correctWork = "لا يمكن إنشاء المثلث لأن 3 + 4 = 7 < 8 (مجموع الضلعين الأصغرين أصغر من الضلع الأكبر)",
            pedagogicalDiagnosis = "يكتفي التلميذ باختبار متباينة عشوائية ولا يتحقق من أن مجموع أصغر طولين يفوق أكبر طول.",
            remediationActivity = "النشاط العلاجي:\nاختبر إمكانية إنشاء المثلثات بالمدور والمسطرة:\n1) 5cm, 6cm, 9cm\n2) 4cm, 5cm, 10cm\n3) 7cm, 7cm, 14cm"
        ),
        // 3AM
        MathMisconceptionItem(
            id = "misc_3am_pow",
            level = MathLevel.AM3,
            sequenceTitle = "القوى ذات أسس نسبية صحيحة",
            errorTitle = "الخلط بين القوة الأسية والضرب أو إشارة الأس السالب",
            wrongStudentWork = "(-3)² = -9  أو  2³ = 6  أو  10⁻² = -100",
            correctWork = "(-3)² = (-3)×(-3) = +9  ؛  2³ = 8  ؛  10⁻² = 1/10² = 0,01",
            pedagogicalDiagnosis = "إهمال الأقواس حول العدد السالب، وربط الإشارة السالبة في الأس بإشارة العدد بدل المقلوب.",
            remediationActivity = "النشاط العلاجي:\nفرّق بدقة واحسب:\n(-2)⁴  مقابل  -2⁴  ؛  5⁻¹  ؛  10⁻³ × 10⁵"
        ),
        MathMisconceptionItem(
            id = "misc_3am_lit",
            level = MathLevel.AM3,
            sequenceTitle = "الحساب الحرفي",
            errorTitle = "جمع حدود غير متشابهة وإلغاء الإشارة أمام الأقواس",
            wrongStudentWork = "3x + 2 = 5x   أو   5 − (2x − 3) = 5 − 2x − 3",
            correctWork = "3x + 2 لا يُبسّط   ؛   5 − (2x − 3) = 5 − 2x + 3 = 8 − 2x",
            pedagogicalDiagnosis = "ينزعج التلميذ من بقاء عبارة دون «نتيجة واحدة»، وينسى توزيع الإشارة السالبة على الحد الثاني داخل القوس.",
            remediationActivity = "النشاط العلاجي:\nبسّط العبارات التالية بعد حذف الأقواس بعناية:\nE = 7 − (3x − 4) + 2x\nF = (4x − 1) − (2x − 5)"
        ),
        MathMisconceptionItem(
            id = "misc_3am_pyth",
            level = MathLevel.AM3,
            sequenceTitle = "خاصية فيثاغورس",
            errorTitle = "نسيان الجذر التربيعي أو جمع مربعي الوتر والضلع القائم لإيجاد ضلع قائم",
            wrongStudentWork = "AB² = AC² + BC²  ثم كتابة  AB = 100cm دون جذر",
            correctWork = "إذا كان BC هو الوتر فإن AB² = BC² − AC² ثم AB = √(AB²)",
            pedagogicalDiagnosis = "يحفظ التلميذ صيغة جمع المربعات آلياً حتى عندما يكون المجهول أحد ضلعي الزاوية القائمة، أو يتوقف عند حساب المربع.",
            remediationActivity = "النشاط العلاجي:\nحدّد الوتر أولاً باللون الأحمر في مثلث EFG قائم في F حيث EF = 6cm و EG = 10cm، ثم احسب FG."
        ),
        // 4AM
        MathMisconceptionItem(
            id = "misc_4am_sqrt",
            level = MathLevel.AM4,
            sequenceTitle = "الحساب على الجذور التربيعية",
            errorTitle = "توزيع الجذر التربيعي على الجمع والطرح",
            wrongStudentWork = "√(9 + 16) = √9 + √16 = 3 + 4 = 7",
            correctWork = "√(9 + 16) = √25 = 5  (الجذر يتوزع على الضرب والقسمة فقط)",
            pedagogicalDiagnosis = "قياس خاطئ لخاصية √(a×b) = √a × √b وتعميمها على عملية الجمع.",
            remediationActivity = "النشاط العلاجي:\nتحقق حسابياً من عدم المساواة: قارن بين √(36+64) و √36 + √64، ثم اكتب على شكل a√b: √50 + √18."
        ),
        MathMisconceptionItem(
            id = "misc_4am_ident",
            level = MathLevel.AM4,
            sequenceTitle = "المتطابقات الشهيرة والنشر والتحليل",
            errorTitle = "نسيان الحد الأوسط (الجداء المضاعف 2ab) عند نشر مربع مجموع أو فرق",
            wrongStudentWork = "(x + 3)² = x² + 9   و   (x − 5)² = x² − 25",
            correctWork = "(x + 3)² = x² + 6x + 9   و   (x − 5)² = x² − 10x + 25",
            pedagogicalDiagnosis = "نشر التربيع مباشرة على الحدين هندسياً دون تخيل مساحة المربع المكوّن من 4 مستطيلات ومربعات.",
            remediationActivity = "النشاط العلاجي (التحقق بالتعويض الهندسي أو العددي x=2):\nانشر وحلّل:\nA = (2x + 3)²\nB = (3x − 1)²\nC = 4x² − 25"
        ),
        MathMisconceptionItem(
            id = "misc_4am_thales",
            level = MathLevel.AM4,
            sequenceTitle = "خاصية طالس والنسب المثلثية",
            errorTitle = "قلب أحد النسب الثلاث في مساواة طالس أو نسيان شرط الاستقامية والترتيب في العكسية",
            wrongStudentWork = "AM/AB = AN/AC = BC/MN",
            correctWork = "النسب دائماً في نفس الاتجاه (الصغير/الكبير): AM/AB = AN/AC = MN/BC، وفي العكسية يجب ذكر الترتيب نفسه للنقط.",
            pedagogicalDiagnosis = "التسرع في كتابة النسب دون التحقق من أن البسط يخص مثلثاً واحداً والمقام يخص المثلث الآخر.",
            remediationActivity = "النشاط العلاجي:\nفي مثلث ABC حيث AM=4, AB=10, AN=6, AC=15 و MN=3:\n1) أثبت أن (MN)//(BC) بذكر جميع الشروط.\n2) احسب الطول BC."
        )
    )

    val statPresets: List<StatPresetDataset> = listOf(
        StatPresetDataset(
            id = "stat_1am",
            level = MathLevel.AM1,
            title = "1م — الرياضات المفضلة للتلاميذ",
            rawPairs = "كرة القدم:14, السباحة:8, الجري:6, الشطرنج:4",
            defaultStyle = StatChartStyle.PIE
        ),
        StatPresetDataset(
            id = "stat_2am",
            level = MathLevel.AM2,
            title = "2م — نقاط فرض الرياضيات لقسم",
            rawPairs = "8:3, 10:6, 12:9, 14:7, 16:4, 18:1",
            defaultStyle = StatChartStyle.BAR
        ),
        StatPresetDataset(
            id = "stat_3am",
            level = MathLevel.AM3,
            title = "3م — فئات علامات الاختبار",
            rawPairs = "[0-8[:4, [8-10[:6, [10-12[:10, [12-15[:8, [15-20]:4",
            defaultStyle = StatChartStyle.BAR
        ),
        StatPresetDataset(
            id = "stat_4am",
            level = MathLevel.AM4,
            title = "4م — معدل الساعات الأسبوعية للمراجعة (BEM)",
            rawPairs = "2:4, 4:7, 6:11, 8:6, 10:2",
            defaultStyle = StatChartStyle.POLYGON
        )
    )

    fun parseEntries(raw: String): List<StatEntry> {
        return raw.split(",", "،", "\n", ";")
            .map { it.trim() }
            .filter { it.contains(":") }
            .mapNotNull { token ->
                val idx = token.lastIndexOf(':')
                if (idx <= 0) return@mapNotNull null
                val label = token.substring(0, idx).trim()
                val count = token.substring(idx + 1).trim().toIntOrNull()?.coerceIn(0, 10000)
                    ?: return@mapNotNull null
                if (label.isEmpty()) return@mapNotNull null
                StatEntry(
                    label = label,
                    count = count,
                    numericMidpoint = parseNumericOrIntervalMidpoint(label)
                )
            }
    }

    private fun parseNumericOrIntervalMidpoint(label: String): Double? {
        val clean = label.replace(",", ".").trim()
        clean.toDoubleOrNull()?.let { return it }
        val nums = Regex("-?\\d+(?:\\.\\d+)?").findAll(clean).mapNotNull {
            it.value.toDoubleOrNull()
        }.toList()
        return if (nums.size >= 2) (nums[0] + nums[1]) / 2.0 else null
    }

    fun computeStats(entries: List<StatEntry>): StatSummaryResult? {
        if (entries.isEmpty()) return null
        val total = entries.sumOf { it.count }
        if (total <= 0) return null

        var runningUp = 0
        var remainingDown = total
        val rows = entries.map { entry ->
            runningUp += entry.count
            val row = StatRowComputation(
                label = entry.label,
                count = entry.count,
                relativeFreqPercent = (entry.count * 100.0) / total,
                cumulativeUp = runningUp,
                cumulativeDown = remainingDown,
                sectorAngleDeg = (entry.count * 360.0) / total
            )
            remainingDown -= entry.count
            row
        }

        val numericPairs = entries.mapNotNull { e -> e.numericMidpoint?.let { it to e.count } }
        val mean = if (numericPairs.size == entries.size) {
            numericPairs.sumOf { (v, c) -> v * c } / total.toDouble()
        } else {
            null
        }
        val rangeValue = if (numericPairs.size == entries.size && numericPairs.size >= 2) {
            val minV = numericPairs.minOf { it.first }
            val maxV = numericPairs.maxOf { it.first }
            (maxV - minV).coerceAtLeast(0.0)
        } else {
            null
        }

        val medianRank = (total + 1) / 2.0
        val medianEntry = rows.firstOrNull { it.cumulativeUp >= medianRank } ?: rows.last()
        val maxCount = entries.maxOf { it.count }
        val modeEntries = entries.filter { it.count == maxCount }.joinToString(" ، ") { it.label }

        val steps = buildList {
            add("1) التكرار الكلي: N = ${entries.joinToString(" + ") { it.count.toString() }} = $total")
            if (mean != null) {
                val sumExpr = numericPairs.joinToString(" + ") { (v, c) ->
                    "${formatCompact(v)}×$c"
                }
                add("2) الوسط الحسابي: M = ($sumExpr) ÷ $total = ${String.format(java.util.Locale.US, "%.2f", mean)}")
            } else {
                add("2) بيانات نوعية (فئات غير عددية): نحسب التكرارات النسبية والزوايا.")
            }
            add("3) رتبة الوسيط: (N + 1) ÷ 2 = ${String.format(java.util.Locale.US, "%.1f", medianRank)} ⇐ يوافق الفئة «${medianEntry.label}».")
            add("4) المنوال (أكثر فئة تكراراً = $maxCount): «$modeEntries».")
            add("5) زوايا المخطط الدائري: زاوية كل فئة = (التكرار ÷ $total) × 360° (مجموعها = 360°).")
        }

        return StatSummaryResult(
            totalCount = total,
            rows = rows,
            mean = mean,
            medianLabel = medianEntry.label,
            modeLabel = modeEntries,
            rangeValue = rangeValue,
            stepsExplanation = steps
        )
    }

    fun buildStatFigureToken(
        style: StatChartStyle,
        title: String,
        entries: List<StatEntry>
    ): String {
        val safeTitle = title.ifBlank { "تمثيل إحصائي" }.replace("|", " ").replace(",", " ")
        val labelsStr = entries.joinToString(",") { it.label.replace("|", " ").replace(",", " ") }
        val dimsStr = "${style.code}," + entries.joinToString(",") { it.count.toString() } +
            if (safeTitle.isNotBlank()) ",TITLE=$safeTitle" else ""
        return GeometryFigureSpec(
            type = GeometryShapeType.STAT_CHART,
            labels = labelsStr,
            dims = dimsStr,
            showMarkings = true
        ).toToken()
    }

    private fun formatCompact(v: Double): String {
        val rounded = (v * 100.0).roundToInt() / 100.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString()
        else String.format(java.util.Locale.US, "%.2f", rounded)
    }
}
