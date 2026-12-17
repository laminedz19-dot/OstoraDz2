package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MathLevel(val code: String, val arabicLabel: String, val shortLabel: String) {
    AM1("1AM", "الأولى متوسط", "1 متوسط"),
    AM2("2AM", "الثانية متوسط", "2 متوسط"),
    AM3("3AM", "الثالثة متوسط", "3 متوسط"),
    AM4("4AM", "الرابعة متوسط", "4 متوسط");

    companion object {
        fun fromCode(raw: String): MathLevel =
            entries.firstOrNull { it.code == raw } ?: AM1
    }
}

enum class AcademicTerm(val code: String, val arabicLabel: String) {
    T1("T1", "الفصل الأول"),
    T2("T2", "الفصل الثاني"),
    T3("T3", "الفصل الثالث");

    companion object {
        fun fromCode(raw: String): AcademicTerm =
            entries.firstOrNull { it.code == raw } ?: T1
    }
}

enum class NoteTemplateStyle(val code: String, val arabicLabel: String, val description: String) {
    STANDARD("STANDARD", "النموذج الوزاري القياسي", "هيكلة رسمية واضحة للمقطع والمورد والوضعيات"),
    DETAILED("DETAILED", "النموذج التفصيلي للأستاذ", "مفصّل بمؤشرات التقويم والتوقيت البيداغوجي"),
    REMEDIATION("REMEDIATION", "مذكرة المعالجة والاستدراك", "مخصصة لتشخيص الصعوبات ومعالجة الثغرات");

    companion object {
        fun fromCode(raw: String): NoteTemplateStyle =
            entries.firstOrNull { it.code == raw } ?: STANDARD
    }
}

enum class AssessmentType(val code: String, val arabicLabel: String, val defaultDuration: String) {
    HOMEWORK("HOMEWORK", "واجب منزلي", "أسبوع"),
    TEST("TEST", "فرض محروس", "1 ساعة"),
    EXAM("EXAM", "اختبار فصلي", "2 ساعة"),
    SUPPORT_SERIES("SUPPORT_SERIES", "سلسلة تمارين للدعم", "حصة دعم");

    companion object {
        fun fromCode(raw: String): AssessmentType =
            entries.firstOrNull { it.code == raw } ?: TEST
    }
}

enum class LogActivityType(val code: String, val arabicLabel: String) {
    LESSON("LESSON", "مورد معرفي (درس)"),
    GUIDED_WORK("GUIDED_WORK", "أعمال موجهة"),
    TEST("TEST", "فرض / تصحيح"),
    REMEDIATION("REMEDIATION", "معالجة بيداغوجية"),
    DIAGNOSTIC("DIAGNOSTIC", "تقويم تشخيصي");

    companion object {
        fun fromCode(raw: String): LogActivityType =
            entries.firstOrNull { it.code == raw } ?: LESSON
    }
}

enum class SubscriptionStatus(val code: String, val arabicLabel: String) {
    FREE("FREE", "النسخة المجانية"),
    TRIAL("TRIAL", "فترة تجريبية مجانية"),
    PENDING("PENDING", "قيد مراجعة الدفع"),
    ACTIVE("ACTIVE", "عضوية Pro مفعّلة");

    companion object {
        fun fromCode(raw: String): SubscriptionStatus =
            entries.firstOrNull { it.code == raw } ?: FREE
    }
}

enum class SubscriptionPlan(
    val code: String,
    val arabicTitle: String,
    val subtitle: String,
    val priceDzd: Long,
    val durationLabel: String,
    val badge: String?,
    val perks: List<String>
) {
    NONE(
        code = "NONE",
        arabicTitle = "النسخة المجانية",
        subtitle = "لتجربة المنصة",
        priceDzd = 0L,
        durationLabel = "محدود",
        badge = null,
        perks = emptyList()
    ),
    TERM(
        code = "TERM",
        arabicTitle = "باقة الفصل الدراسي",
        subtitle = "مثالية لتغطية فصل دراسي كامل",
        priceDzd = 1200L,
        durationLabel = "فصل دراسي واحد",
        badge = null,
        perks = listOf(
            "إنشاء وتصدير غير محدود للمذكرات بصيغة PDF",
            "صانع الفروض والاختبارات مع التصحيح النموذجي",
            "الوصول الكامل لبنك التمارين (1م إلى 4م)"
        )
    ),
    ANNUAL(
        code = "ANNUAL",
        arabicTitle = "الباقة السنوية الشاملة",
        subtitle = "الأكثر اختياراً لدى أساتذة التعليم المتوسط",
        priceDzd = 2500L,
        durationLabel = "سنة دراسية كاملة",
        badge = "الأكثر طلباً • توفير 35%",
        perks = listOf(
            "جميع مزايا صانع المذكرات والفروض بدون حدود",
            "تصدير PDF بترويسة المتوسطة والولاية الرسمية",
            "التدرج السنوي ودفتر النصوص بمزامنة سحابية دائمة",
            "أولوية تحديثات المناهج للفصول الثلاثة"
        )
    ),
    TENURE_PRO(
        code = "TENURE_PRO",
        arabicTitle = "باقة الترسيم والتفوق",
        subtitle = "شاملة للأساتذة المتربصين والمقبلين على الترسيم",
        priceDzd = 3200L,
        durationLabel = "سنة دراسية + حقيبة الترسيم",
        badge = "خاصة بالمقبلين على الترسيم",
        perks = listOf(
            "جميع مزايا الباقة السنوية الشاملة (Pro)",
            "حقيبة الترسيم الكاملة ودليل لجنة التفتيش",
            "قوالب مذكرات الترسيم والمعالجة البيداغوجية"
        )
    );

    companion object {
        val paidPlans: List<SubscriptionPlan> = listOf(ANNUAL, TERM, TENURE_PRO)
        fun fromCode(raw: String): SubscriptionPlan =
            entries.firstOrNull { it.code == raw } ?: NONE
    }
}

enum class PaymentMethod(val code: String, val arabicLabel: String, val hint: String) {
    BARIDIMOB("BARIDIMOB", "بريدي موب (BaridiMob)", "تحويل فوري عبر تطبيق بريدي موب إلى رقم RIP"),
    CCP("CCP", "الحساب البريدي الجاري (CCP)", "دفع عبر مكتب البريد وإدخال رقم الوصل");

    companion object {
        fun fromCode(raw: String): PaymentMethod =
            entries.firstOrNull { it.code == raw } ?: BARIDIMOB
    }
}

enum class PaymentRequestStatus(val code: String, val arabicLabel: String) {
    PENDING("PENDING", "قيد المراجعة"),
    APPROVED("APPROVED", "تم التفعيل"),
    REJECTED("REJECTED", "مرفوض");

    companion object {
        fun fromCode(raw: String): PaymentRequestStatus =
            entries.firstOrNull { it.code == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class TeacherProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val wilaya: String = "الجزائر وسط",
    val schoolName: String = "",
    val academicYear: String = "2026 / 2027",
    val taughtLevels: List<String> = listOf("1AM", "2AM", "3AM", "4AM"),
    val completedResources: List<String> = emptyList(),
    val tenureChecklist: List<String> = emptyList(),
    val subscriptionStatus: String = SubscriptionStatus.TRIAL.code,
    val subscriptionPlan: String = SubscriptionPlan.NONE.code,
    val activatedCode: String = "",
    val trialEndsAt: Timestamp? = null,
    val proExpiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val TRIAL_DAYS: Int = 7
        private const val DAY_MILLIS: Long = 24L * 60L * 60L * 1000L
    }

    /** UI estimate only; Firestore rules use the server-authored trialEndsAt timestamp. */
    fun trialDaysRemaining(nowMillis: Long = System.currentTimeMillis()): Int {
        val endMillis = trialEndsAt?.toDate()?.time
            ?: createdAt?.toDate()?.time?.plus(TRIAL_DAYS * DAY_MILLIS)
            ?: return 0
        val remaining = endMillis - nowMillis
        if (remaining <= 0L) return 0
        return kotlin.math.ceil(remaining.toDouble() / DAY_MILLIS.toDouble())
            .toInt()
            .coerceIn(1, TRIAL_DAYS)
    }

    fun isTrialActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        trialDaysRemaining(nowMillis) > 0

    /** Client-side display hint only. Server rules remain authoritative for paid cloud writes. */
    fun hasProAccess(isAdmin: Boolean, nowMillis: Long = System.currentTimeMillis()): Boolean =
        isAdmin || isTrialActive(nowMillis) ||
            (subscriptionStatus == SubscriptionStatus.ACTIVE.code &&
                (proExpiresAt?.toDate()?.time ?: 0L) > nowMillis)
}

@Keep
@IgnoreExtraProperties
data class ActivationCode(
    @DocumentId val id: String = "",
    val code: String = "",
    val planId: String = SubscriptionPlan.ANNUAL.code,
    val redeemed: Boolean = false,
    val redeemedByUid: String = "",
    val redeemedByName: String = "",
    val redeemedByEmail: String = "",
    val note: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val teacherName: String = "",
    val teacherEmail: String = "",
    val planId: String = SubscriptionPlan.ANNUAL.code,
    val amountDzd: Long = 2500L,
    val paymentMethod: String = PaymentMethod.BARIDIMOB.code,
    val receiptRef: String = "",
    val payerName: String = "",
    val note: String = "",
    val status: String = PaymentRequestStatus.PENDING.code,
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentConfig(
    @DocumentId val id: String = "",
    val accountHolder: String = "إدارة منصة OstoraDz",
    val ccpAccount: String = "يرجى ضبط رقم CCP من لوحة المشرف",
    val baridiMobRip: String = "يرجى ضبط رقم RIP من لوحة المشرف",
    val supportContact: String = "laminedz.19@gmail.com",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LessonNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val level: String = MathLevel.AM4.code,
    val term: String = AcademicTerm.T1.code,
    val domain: String = "أنشطة عددية",
    val sequenceTitle: String = "",
    val resourceTitle: String = "",
    val templateStyle: String = NoteTemplateStyle.STANDARD.code,
    val durationMinutes: Long = 60L,
    val targetCompetency: String = "",
    val warmUpStage: String = "",
    val discoveryStage: String = "",
    val summaryStage: String = "",
    val applicationStage: String = "",
    val pedagogicalNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExerciseItem(
    val title: String = "",
    val points: Long = 4L,
    val statement: String = "",
    val solution: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "title" to title.trim(),
        "points" to points.coerceIn(1L, 20L),
        "statement" to statement.trim(),
        "solution" to solution.trim()
    )
}

@Keep
@IgnoreExtraProperties
data class AssessmentDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val docType: String = AssessmentType.TEST.code,
    val level: String = MathLevel.AM4.code,
    val term: String = AcademicTerm.T1.code,
    val durationLabel: String = "1 ساعة",
    val totalPoints: Long = 20L,
    val exercises: List<ExerciseItem> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PedagogicalLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val classGroup: String = "",
    val level: String = MathLevel.AM4.code,
    val sessionDate: String = "",
    val activityType: String = LogActivityType.LESSON.code,
    val lessonTitle: String = "",
    val homeworkNote: String = "",
    val observation: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class SchoolDay(val index: Long, val arabicLabel: String, val shortLabel: String) {
    SUNDAY(0L, "الأحد", "أحد"),
    MONDAY(1L, "الإثنين", "إثنين"),
    TUESDAY(2L, "الثلاثاء", "ثلاثاء"),
    WEDNESDAY(3L, "الأربعاء", "أربعاء"),
    THURSDAY(4L, "الخميس", "خميس");

    companion object {
        fun fromIndex(idx: Long): SchoolDay =
            entries.firstOrNull { it.index == idx } ?: SUNDAY

        fun fromCalendarDayOfWeek(calendarDay: Int): SchoolDay = when (calendarDay) {
            java.util.Calendar.SUNDAY -> SUNDAY
            java.util.Calendar.MONDAY -> MONDAY
            java.util.Calendar.TUESDAY -> TUESDAY
            java.util.Calendar.WEDNESDAY -> WEDNESDAY
            java.util.Calendar.THURSDAY -> THURSDAY
            else -> SUNDAY
        }
    }
}

@Keep
@IgnoreExtraProperties
data class StudentGrade(
    @DocumentId val id: String = "",
    val userId: String = "",
    val classGroup: String = "4م1",
    val level: String = MathLevel.AM4.code,
    val term: String = AcademicTerm.T1.code,
    val studentName: String = "",
    val continuousEval: Double = 0.0,
    val testScore: Double = 0.0,
    val examScore: Double = 0.0,
    val observation: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /** Official Algerian CEM term average: (التقويم المستمر + الفرض + الاختبار × 2) / 4 */
    fun computeTermAverage(): Double =
        ((continuousEval + testScore + 2.0 * examScore) / 4.0).coerceIn(0.0, 20.0)
}

@Keep
@IgnoreExtraProperties
data class TimetableSlot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayOfWeek: Long = SchoolDay.SUNDAY.index,
    val startTime: String = "08:00",
    val endTime: String = "09:00",
    val classGroup: String = "4م1",
    val level: String = MathLevel.AM4.code,
    val room: String = "",
    val linkedNoteId: String = "",
    val linkedNoteTitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val classGroup: String = "4م1",
    val level: String = MathLevel.AM4.code,
    val term: String = AcademicTerm.T1.code,
    val studentName: String = "",
    val absencesCount: Long = 0L,
    val latesCount: Long = 0L,
    val participationPoints: Long = 14L,
    val behaviorScore: Long = 16L,
    val lastSessionDate: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /** Computes continuous evaluation out of 20 rounded to nearest 0.5 */
    fun computeContinuousEvalScore(): Double {
        val attendancePart = (20.0 - absencesCount * 1.5 - latesCount * 0.5).coerceIn(0.0, 20.0)
        val raw = (behaviorScore * 0.4 + participationPoints * 0.4 + attendancePart * 0.2).coerceIn(0.0, 20.0)
        return kotlin.math.round(raw * 2.0) / 2.0
    }
}
