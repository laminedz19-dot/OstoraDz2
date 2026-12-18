package com.example.data

import android.content.Context
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Customizable weighting coefficients for "نقطة" (Noqta) average calculation.
 * Official Algerian CEM default is continuous = 1, test = 1, exam = 2 (sum = 4).
 */
data class NoqtaWeights(
    val continuousWeight: Double = 1.0,
    val testWeight: Double = 1.0,
    val examWeight: Double = 2.0
) {
    val totalWeight: Double
        get() = (continuousWeight + testWeight + examWeight).coerceAtLeast(1.0)

    fun computeAverage(grade: StudentGrade): Double {
        val raw = (grade.continuousEval * continuousWeight +
            grade.testScore * testWeight +
            grade.examScore * examWeight) / totalWeight
        return raw.coerceIn(0.0, 20.0)
    }

    fun isOfficialDefault(): Boolean =
        continuousWeight == 1.0 && testWeight == 1.0 && examWeight == 2.0

    fun formulaLabel(): String {
        fun fmt(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)
        return "(التقويم×${fmt(continuousWeight)} + الفرض×${fmt(testWeight)} + الاختبار×${fmt(examWeight)}) ÷ ${fmt(totalWeight)}"
    }

    fun presetLabel(): String = when {
        continuousWeight == 1.0 && testWeight == 1.0 && examWeight == 2.0 -> "رسمي (1-1-2)"
        continuousWeight == 1.0 && testWeight == 1.0 && examWeight == 1.0 -> "متساوي (1-1-1)"
        continuousWeight == 1.0 && testWeight == 1.0 && examWeight == 3.0 -> "اختبار مركّز (1-1-3)"
        continuousWeight == 2.0 && testWeight == 1.0 && examWeight == 2.0 -> "مستمر مرتفع (2-1-2)"
        else -> "معاملات مخصّصة"
    }

    companion object {
        val OFFICIAL = NoqtaWeights(1.0, 1.0, 2.0)
        val EQUAL = NoqtaWeights(1.0, 1.0, 1.0)
        val EXAM_HEAVY = NoqtaWeights(1.0, 1.0, 3.0)
        val CONTINUOUS_HIGH = NoqtaWeights(2.0, 1.0, 2.0)

        private const val PREFS = "noqta_settings_prefs"
        private const val KEY_CW = "cw"
        private const val KEY_TW = "tw"
        private const val KEY_EW = "ew"
        private const val KEY_TONE = "remark_tone"

        fun load(context: Context): NoqtaWeights {
            val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return NoqtaWeights(
                continuousWeight = sp.getFloat(KEY_CW, 1f).toDouble().coerceIn(0.0, 5.0),
                testWeight = sp.getFloat(KEY_TW, 1f).toDouble().coerceIn(0.0, 5.0),
                examWeight = sp.getFloat(KEY_EW, 2f).toDouble().coerceIn(0.5, 6.0)
            )
        }

        fun save(context: Context, weights: NoqtaWeights) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putFloat(KEY_CW, weights.continuousWeight.toFloat())
                .putFloat(KEY_TW, weights.testWeight.toFloat())
                .putFloat(KEY_EW, weights.examWeight.toFloat())
                .apply()
        }

        fun loadTone(context: Context): NoqtaRemarkTone {
            val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return NoqtaRemarkTone.fromCode(sp.getString(KEY_TONE, NoqtaRemarkTone.OFFICIAL.code))
        }

        fun saveTone(context: Context, tone: NoqtaRemarkTone) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_TONE, tone.code)
                .apply()
        }
    }
}

enum class NoqtaRemarkTone(val code: String, val arabicLabel: String, val subtitle: String) {
    OFFICIAL("OFFICIAL", "رسمي (الرقمنة)", "صياغة وزارية قياسية لكشوف النقاط"),
    ENCOURAGING("ENCOURAGING", "تحفيزي وتشجيعي", "عبارات بيداغوجية إيجابية ومحفّزة"),
    CONCISE("CONCISE", "موجز ومباشر", "مناسب للخانات القصيرة في الأرضية الرقمية"),
    LABEL_ONLY("LABEL_ONLY", "تقدير مختصر", "ممتاز، جيد جداً، جيد، قريب من الحسن...");

    fun generate(avg: Double, continuousEval: Double = avg): String = when (this) {
        OFFICIAL -> GradeCsvHelper.generateAutoObservation(avg, continuousEval)
        ENCOURAGING -> when {
            avg >= 17.5 -> "ما شاء الله! أداء استثنائي وتفوّق يستحق الإشادة، واصل تألّقك"
            avg >= 15.0 -> "عمل رائع ومثمر! لديك قدرات متميزة، واصل بثقة نحو الامتياز"
            avg >= 13.0 -> "تقدّم جيد جداً! بمزيد من الدقة ستصل إلى أعلى المراتب"
            avg >= 11.0 -> "مجهود إيجابي ومبشّر، ثق بنفسك وضاعف التمرين لتحقيق الأفضل"
            avg >= 10.0 -> "بداية مقبولة ومشجّعة، نظّم مراجعتك وسترى تحسناً كبيراً بإذن الله"
            avg >= 8.0 -> "لديك إمكانية لتجاوز المعدل بسهولة، التزم بحصص الدعم والمراجعة"
            else -> "لا تيأس! خطوة بخطوة مع المتابعة اليومية والتمارين البسيطة ستتحسن"
        }
        CONCISE -> when {
            avg >= 17.5 -> "ممتاز جداً — واصل التفوق"
            avg >= 15.0 -> "عمل ممتاز — أحسنت"
            avg >= 13.0 -> "نتائج جيدة — واصل"
            avg >= 11.0 -> "حسن — يمكن الأفضل"
            avg >= 10.0 -> "متوسط — ضاعف المجهود"
            avg >= 8.0 -> "دون المعدل — راجع بانتظام"
            else -> "ضعيف — يحتاج دعماً فورياً"
        }
        LABEL_ONLY -> when {
            avg >= 17.5 -> "امتياز"
            avg >= 15.0 -> "ممتاز"
            avg >= 13.5 -> "جيد جداً"
            avg >= 12.0 -> "جيد"
            avg >= 10.0 -> "متوسط / قريب من الحسن"
            avg >= 8.0 -> "ضعيف"
            else -> "دون الوسط"
        }
    }

    companion object {
        fun fromCode(raw: String?): NoqtaRemarkTone =
            entries.firstOrNull { it.code == raw } ?: OFFICIAL
    }
}

enum class NoqtaIssueSeverity(val arabicLabel: String) {
    ERROR("خطأ"),
    WARNING("تنبيه")
}

data class NoqtaValidationIssue(
    val grade: StudentGrade,
    val severity: NoqtaIssueSeverity,
    val message: String,
    val tag: String
)

data class NoqtaBracketStat(
    val label: String,
    val rangeLabel: String,
    val count: Int,
    val colorHex: Long
)

data class NoqtaClassAnalytics(
    val totalStudents: Int,
    val classAverage: Double,
    val highestAverage: Double,
    val lowestAverage: Double,
    val highestStudentName: String,
    val lowestStudentName: String,
    val median: Double,
    val standardDeviation: Double,
    val passCount: Int,
    val failCount: Int,
    val passRatePercent: Int,
    val failRatePercent: Int,
    val avgContinuous: Double,
    val avgTest: Double,
    val avgExam: Double,
    val brackets: List<NoqtaBracketStat>,
    val rankedStudents: List<Pair<StudentGrade, Double>>,
    val issues: List<NoqtaValidationIssue>,
    val issuesByGradeId: Map<String, List<NoqtaValidationIssue>>
) {
    val errorCount: Int get() = issues.count { it.severity == NoqtaIssueSeverity.ERROR }
    val warningCount: Int get() = issues.count { it.severity == NoqtaIssueSeverity.WARNING }
}

object NoqtaAnalysisEngine {

    fun analyze(
        grades: List<StudentGrade>,
        weights: NoqtaWeights
    ): NoqtaClassAnalytics {
        if (grades.isEmpty()) {
            return NoqtaClassAnalytics(
                totalStudents = 0,
                classAverage = 0.0,
                highestAverage = 0.0,
                lowestAverage = 0.0,
                highestStudentName = "—",
                lowestStudentName = "—",
                median = 0.0,
                standardDeviation = 0.0,
                passCount = 0,
                failCount = 0,
                passRatePercent = 0,
                failRatePercent = 0,
                avgContinuous = 0.0,
                avgTest = 0.0,
                avgExam = 0.0,
                brackets = emptyBrackets(),
                rankedStudents = emptyList(),
                issues = emptyList(),
                issuesByGradeId = emptyMap()
            )
        }

        val ranked = grades
            .map { it to weights.computeAverage(it) }
            .sortedByDescending { it.second }

        val avgs = ranked.map { it.second }
        val total = ranked.size
        val mean = avgs.average()
        val sortedAsc = avgs.sorted()
        val median = if (total % 2 == 1) {
            sortedAsc[total / 2]
        } else {
            (sortedAsc[total / 2 - 1] + sortedAsc[total / 2]) / 2.0
        }
        val variance = avgs.map { (it - mean).pow(2) }.average()
        val stdDev = sqrt(variance)

        val passCount = avgs.count { it >= 10.0 }
        val failCount = total - passCount
        val passPct = (passCount * 100) / total
        val failPct = 100 - passPct

        val brackets = listOf(
            NoqtaBracketStat("ضعيف", "< 8", avgs.count { it < 8.0 }, 0xFFD32F2F),
            NoqtaBracketStat("دون الوسط", "8–9.99", avgs.count { it >= 8.0 && it < 10.0 }, 0xFFE65100),
            NoqtaBracketStat("متوسط", "10–11.99", avgs.count { it >= 10.0 && it < 12.0 }, 0xFFF9A825),
            NoqtaBracketStat("حسن", "12–14.99", avgs.count { it >= 12.0 && it < 15.0 }, 0xFF1976D2),
            NoqtaBracketStat("جيد", "15–16.99", avgs.count { it >= 15.0 && it < 17.0 }, 0xFF0E6B4D),
            NoqtaBracketStat("امتياز", "17–20", avgs.count { it >= 17.0 }, 0xFF09422F)
        )

        val issues = detectIssues(grades, weights)
        val byId = issues.groupBy { it.grade.id }

        return NoqtaClassAnalytics(
            totalStudents = total,
            classAverage = mean,
            highestAverage = ranked.first().second,
            lowestAverage = ranked.last().second,
            highestStudentName = ranked.first().first.studentName,
            lowestStudentName = ranked.last().first.studentName,
            median = median,
            standardDeviation = stdDev,
            passCount = passCount,
            failCount = failCount,
            passRatePercent = passPct,
            failRatePercent = failPct,
            avgContinuous = grades.map { it.continuousEval }.average(),
            avgTest = grades.map { it.testScore }.average(),
            avgExam = grades.map { it.examScore }.average(),
            brackets = brackets,
            rankedStudents = ranked,
            issues = issues,
            issuesByGradeId = byId
        )
    }

    fun detectIssues(
        grades: List<StudentGrade>,
        weights: NoqtaWeights
    ): List<NoqtaValidationIssue> {
        val issues = mutableListOf<NoqtaValidationIssue>()
        val nameCounts = grades.groupingBy {
            "${it.studentName.trim().lowercase()}|${it.classGroup.trim().lowercase()}|${it.term}"
        }.eachCount()

        grades.forEach { g ->
            val key = "${g.studentName.trim().lowercase()}|${g.classGroup.trim().lowercase()}|${g.term}"
            if (g.studentName.isBlank()) {
                issues += NoqtaValidationIssue(g, NoqtaIssueSeverity.ERROR, "اسم التلميذ فارغ أو غير مكتمل", "اسم ناقص")
            }
            if ((nameCounts[key] ?: 0) > 1 && g.studentName.isNotBlank()) {
                issues += NoqtaValidationIssue(g, NoqtaIssueSeverity.ERROR, "اسم مكرّر في نفس القسم والفصل", "مكرّر")
            }
            if (g.continuousEval !in 0.0..20.0 || g.testScore !in 0.0..20.0 || g.examScore !in 0.0..20.0) {
                issues += NoqtaValidationIssue(g, NoqtaIssueSeverity.ERROR, "إحدى النقاط خارج المجال المسموح (0 إلى 20)", "خارج المجال")
            }
            if (g.examScore == 0.0 && (g.testScore > 0.0 || g.continuousEval > 0.0)) {
                issues += NoqtaValidationIssue(g, NoqtaIssueSeverity.WARNING, "علامة الاختبار تساوي 0 (تحقق من الغياب أو سهو الإدخال)", "اختبار 0")
            }
            if (g.testScore == 0.0 && (g.examScore > 0.0 || g.continuousEval > 0.0)) {
                issues += NoqtaValidationIssue(g, NoqtaIssueSeverity.WARNING, "علامة الفرض تساوي 0 (تحقق من الإدخال)", "فرض 0")
            }
            if (g.continuousEval == 0.0 && (g.examScore > 0.0 || g.testScore > 0.0)) {
                issues += NoqtaValidationIssue(g, NoqtaIssueSeverity.WARNING, "علامة التقويم المستمر غير مدخلة (0)", "تقويم 0")
            }
            val diffExamTest = abs(g.examScore - g.testScore)
            if (diffExamTest >= 7.0 && g.examScore > 0.0 && g.testScore > 0.0) {
                issues += NoqtaValidationIssue(
                    g,
                    NoqtaIssueSeverity.WARNING,
                    "فارق كبير (${String.format(java.util.Locale.US, "%.1f", diffExamTest)} ن) بين الفرض والاختبار",
                    "تباين كبير"
                )
            }
            val avg = weights.computeAverage(g)
            if (g.observation.isBlank() && avg > 0.0) {
                // Only flag blank observations lightly inside the audit view — keep non-intrusive
                issues += NoqtaValidationIssue(
                    g,
                    NoqtaIssueSeverity.WARNING,
                    "التقدير أو الملاحظة الفصلية غير مدرجة بعد",
                    "بدون تقدير"
                )
            }
        }
        return issues.sortedBy { if (it.severity == NoqtaIssueSeverity.ERROR) 0 else 1 }
    }

    private fun emptyBrackets(): List<NoqtaBracketStat> = listOf(
        NoqtaBracketStat("ضعيف", "< 8", 0, 0xFFD32F2F),
        NoqtaBracketStat("دون الوسط", "8–9.99", 0, 0xFFE65100),
        NoqtaBracketStat("متوسط", "10–11.99", 0, 0xFFF9A825),
        NoqtaBracketStat("حسن", "12–14.99", 0, 0xFF1976D2),
        NoqtaBracketStat("جيد", "15–16.99", 0, 0xFF0E6B4D),
        NoqtaBracketStat("امتياز", "17–20", 0, 0xFF09422F)
    )
}
