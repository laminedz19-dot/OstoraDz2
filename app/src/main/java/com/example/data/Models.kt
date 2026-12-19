package com.example.data

import androidx.annotation.Keep
import java.time.OffsetDateTime
import java.util.Date

/** Portable server timestamp replacing com.google.firebase.Timestamp across models and UI. */
@Keep
data class AppTimestamp(
    val seconds: Long,
    val nanoseconds: Int = 0
) : Comparable<AppTimestamp> {
    fun toDate(): Date = Date(seconds * 1000L + nanoseconds / 1_000_000L)

    override fun compareTo(other: AppTimestamp): Int {
        val secCmp = seconds.compareTo(other.seconds)
        return if (secCmp != 0) secCmp else nanoseconds.compareTo(other.nanoseconds)
    }

    companion object {
        fun fromIsoOrNull(raw: String?): AppTimestamp? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed == "null") return null
            return runCatching {
                val instant = OffsetDateTime.parse(trimmed).toInstant()
                AppTimestamp(instant.epochSecond, instant.nano)
            }.getOrNull()
        }

        fun fromEpochMillis(millis: Long): AppTimestamp {
            val secs = Math.floorDiv(millis, 1000L)
            val nanos = (Math.floorMod(millis, 1000L) * 1_000_000L).toInt()
            return AppTimestamp(secs, nanos)
        }
    }
}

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
    STANDARD("STANDARD", "النموذج القياسي", "هيكلة رسمية واضحة للمقطع والمورد والوضعيات"),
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
    val durationDays: Int,
    val badge: String?,
    val perks: List<String>
) {
    NONE(
        code = "NONE",
        arabicTitle = "النسخة المجانية",
        subtitle = "لتجربة المنصة",
        priceDzd = 0L,
        durationLabel = "محدود",
        durationDays = 0,
        badge = null,
        perks = emptyList()
    ),
    TERM(
        code = "TERM",
        arabicTitle = "باقة الفصل الدراسي",
        subtitle = "مثالية لتغطية فصل دراسي كامل",
        priceDzd = 1200L,
        durationLabel = "فصل دراسي واحد (120 يوم)",
        durationDays = 120,
        badge = null,
        perks = listOf(
            "إنشاء وتصدير غير محدود للمذكرات بصيغة PDF و Word",
            "صانع الفروض والاختبارات مع التصحيح النموذجي",
            "الوصول الكامل لبنك التمارين (1م إلى 4م)"
        )
    ),
    ANNUAL(
        code = "ANNUAL",
        arabicTitle = "الباقة السنوية الشاملة",
        subtitle = "الأكثر اختياراً لدى أساتذة التعليم المتوسط",
        priceDzd = 2500L,
        durationLabel = "سنة دراسية كاملة (365 يوم)",
        durationDays = 365,
        badge = "الأكثر طلباً • توفير 35%",
        perks = listOf(
            "جميع مزايا صانع المذكرات والفروض بدون حدود",
            "تصدير PDF و Word بترويسة المتوسطة والولاية الرسمية",
            "التدرج السنوي ودفتر النصوص بمزامنة سحابية دائمة",
            "أولوية تحديثات المناهج للفصول الثلاثة"
        )
    ),
    TENURE_PRO(
        code = "TENURE_PRO",
        arabicTitle = "باقة الترسيم والتفوق",
        subtitle = "شاملة للأساتذة المتربصين والمقبلين على الترسيم",
        priceDzd = 3200L,
        durationLabel = "سنة دراسية + حقيبة الترسيم (365 يوم)",
        durationDays = 365,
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
data class TeacherProfile(
    val id: String = "",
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
    val activatedAt: AppTimestamp? = null,
    val expiresAt: AppTimestamp? = null,
    val trialStartedAt: AppTimestamp? = null,
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    companion object {
        const val TRIAL_DAYS: Int = 3
        private const val DAY_MILLIS: Long = 24L * 60L * 60L * 1000L
    }

    /** Remaining days in the automatic 3-day free trial computed from immutable server start timestamp. */
    fun trialDaysRemaining(nowMillis: Long = System.currentTimeMillis()): Int {
        val startMillis = (trialStartedAt ?: createdAt)?.toDate()?.time ?: return TRIAL_DAYS
        val elapsed = (nowMillis - startMillis).coerceAtLeast(0L)
        val remaining = TRIAL_DAYS * DAY_MILLIS - elapsed
        if (remaining <= 0L) return 0
        return kotlin.math.ceil(remaining.toDouble() / DAY_MILLIS.toDouble())
            .toInt()
            .coerceIn(1, TRIAL_DAYS)
    }

    fun isTrialActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        (subscriptionStatus == SubscriptionStatus.TRIAL.code ||
            subscriptionStatus == SubscriptionStatus.PENDING.code) &&
            trialDaysRemaining(nowMillis) > 0

    fun isSubscriptionExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (subscriptionStatus != SubscriptionStatus.ACTIVE.code) return false
        val expMillis = expiresAt?.toDate()?.time ?: return false
        return expMillis <= nowMillis
    }

    fun activeDaysRemaining(nowMillis: Long = System.currentTimeMillis()): Int? {
        if (subscriptionStatus != SubscriptionStatus.ACTIVE.code) return null
        val expMillis = expiresAt?.toDate()?.time ?: return null
        val remaining = expMillis - nowMillis
        if (remaining <= 0L) return 0
        return kotlin.math.ceil(remaining.toDouble() / DAY_MILLIS.toDouble()).toInt().coerceAtLeast(1)
    }

    fun effectiveStatus(nowMillis: Long = System.currentTimeMillis()): SubscriptionStatus {
        val raw = SubscriptionStatus.fromCode(subscriptionStatus)
        return if (raw == SubscriptionStatus.ACTIVE && isSubscriptionExpired(nowMillis)) {
            SubscriptionStatus.FREE
        } else {
            raw
        }
    }

    fun hasProAccess(isAdmin: Boolean, nowMillis: Long = System.currentTimeMillis()): Boolean =
        isAdmin ||
            (subscriptionStatus == SubscriptionStatus.ACTIVE.code && !isSubscriptionExpired(nowMillis)) ||
            isTrialActive(nowMillis)
}

@Keep
data class ActivationCode(
    val id: String = "",
    val code: String = "",
    val planId: String = SubscriptionPlan.ANNUAL.code,
    val durationDays: Long = 365L,
    val disabled: Boolean = false,
    val redeemed: Boolean = false,
    val redeemedByUid: String = "",
    val redeemedByName: String = "",
    val redeemedByEmail: String = "",
    val redeemedAt: AppTimestamp? = null,
    val note: String = "",
    val createdBy: String = "",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class SubscriptionRequest(
    val id: String = "",
    val userId: String = "",
    val teacherName: String = "",
    val teacherEmail: String = "",
    val planId: String = SubscriptionPlan.ANNUAL.code,
    val amountDzd: Long = 2500L,
    val paymentMethod: String = PaymentMethod.BARIDIMOB.code,
    val receiptRef: String = "",
    val receiptImageBase64: String = "",
    val payerName: String = "",
    val note: String = "",
    val status: String = PaymentRequestStatus.PENDING.code,
    val adminNote: String = "",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class PaymentConfig(
    val id: String = "",
    val accountHolder: String = "إدارة منصة OstoraDz",
    val ccpAccount: String = "سيتم إدراج رقم الحساب البريدي قريباً",
    val baridiMobRip: String = "سيتم إدراج رقم بريدي موب قريباً",
    val supportContact: String = "الدعم الفني — OstoraDz",
    val updatedAt: AppTimestamp? = null
)

@Keep
data class LessonNote(
    val id: String = "",
    val userId: String = "",
    val level: String = MathLevel.AM4.code,
    val term: String = AcademicTerm.T1.code,
    val domain: String = "أنشطة عددية",
    val sequenceTitle: String = "",
    val resourceTitle: String = "",
    val noteNumber: String = "",
    val templateStyle: String = NoteTemplateStyle.STANDARD.code,
    val durationMinutes: Long = 60L,
    val targetCompetency: String = "",
    val warmUpStage: String = "",
    val warmUpEval: String = "",
    val discoveryStage: String = "",
    val discoveryEval: String = "",
    val summaryStage: String = "",
    val summaryEval: String = "",
    val applicationStage: String = "",
    val applicationEval: String = "",
    val expectedDifficulties: String = "",
    val teachingTools: String = "",
    val pedagogicalNotes: String = "",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    /** Official 4-stage Ministerial time distribution summing cleanly to durationMinutes. */
    fun ministerialStageDurationsMinutes(): List<Long> {
        val total = durationMinutes.coerceIn(15L, 240L)
        val warm = kotlin.math.round(total * 0.17).toLong().coerceAtLeast(3L)
        val discovery = kotlin.math.round(total * 0.33).toLong().coerceAtLeast(5L)
        val summary = kotlin.math.round(total * 0.25).toLong().coerceAtLeast(4L)
        val application = (total - warm - discovery - summary).coerceAtLeast(3L)
        return listOf(warm, discovery, summary, application)
    }

    /** Returns dedicated teachingTools or extracts legacy "الوسائل: ..." line if present in pedagogicalNotes. */
    fun resolvedTeachingTools(): String {
        if (teachingTools.isNotBlank()) return teachingTools.trim()
        val legacyLine = pedagogicalNotes.lineSequence()
            .firstOrNull { it.trim().startsWith("الوسائل") && it.contains(":") }
            ?.substringAfter(":", "")
            ?.trim()
        return legacyLine?.takeIf { it.isNotBlank() } ?: ""
    }

    /** Returns remaining pedagogical notes after extracting legacy "الوسائل: ..." line when needed. */
    fun resolvedPedagogicalNotesWithoutTools(): String {
        val raw = pedagogicalNotes.trim()
        if (raw.isBlank()) return ""
        if (teachingTools.isNotBlank()) return raw
        return raw.lineSequence()
            .filterNot { it.trim().startsWith("الوسائل") && it.contains(":") }
            .joinToString("\n")
            .trim()
    }

    private val defaultEvalBundle: StageEvalBundle
        get() = defaultStageEvaluations(
            topic = resourceTitle.ifBlank { sequenceTitle }.ifBlank { "الدرس" },
            domain = domain
        )

    fun resolvedWarmUpEval(): String =
        warmUpEval.trim().ifBlank { if (warmUpStage.isNotBlank()) defaultEvalBundle.warmUp else "" }

    fun resolvedDiscoveryEval(): String =
        discoveryEval.trim().ifBlank { if (discoveryStage.isNotBlank()) defaultEvalBundle.discovery else "" }

    fun resolvedSummaryEval(): String =
        summaryEval.trim().ifBlank { if (summaryStage.isNotBlank()) defaultEvalBundle.summary else "" }

    fun resolvedApplicationEval(): String =
        applicationEval.trim().ifBlank { if (applicationStage.isNotBlank()) defaultEvalBundle.application else "" }

    data class StageEvalBundle(
        val warmUp: String,
        val discovery: String,
        val summary: String,
        val application: String
    )

    companion object {
        fun defaultStageEvaluations(topic: String, domain: String): StageEvalBundle {
            val cleanTopic = topic.trim().ifBlank { "الدرس" }
            return when {
                domain.contains("هندس") -> StageEvalBundle(
                    warmUp = "• ما الخواص أو المعارف الهندسية السابقة اللازمة لفهم ($cleanTopic)؟\n• ارسم شكلاً تمهيدياً وحدد عليه المعطيات الأساسية.",
                    discovery = "• كيف نوظف المعطيات الهندسية والإنشاء للوصول إلى العلاقة في ($cleanTopic)؟\n• تحقّق من صحة الفرضية المقترحة وفسّر سبب اختيارك.",
                    summary = "• صُغ نص الخاصية أو المبرهنة الأساسية لـ ($cleanTopic) بدقة.\n• ما الشروط اللازمة لتطبيق هذه الخاصية في برهان هندسي؟",
                    application = "• حلّ التمرين التطبيقي مع كتابة مراحل البرهان الرياضي بدقة.\n• تحقّق من معقولية القياسات والنتائج المحسوبة."
                )
                domain.contains("دوال") || domain.contains("معطيات") || domain.contains("تناسب") -> StageEvalBundle(
                    warmUp = "• استخرج المعطيات الأساسية من الجدول أو التمثيل المبدئي.\n• ما العلاقة الأولية التي تربط بين المقدارين في هذا النشاط؟",
                    discovery = "• كيف ننمذج الوضعية المطروحة بعبارة أو جدول أو تمثيل بياني في ($cleanTopic)؟\n• قارن بين طريقتين للحل وحدّد الأنسب والأدق.",
                    summary = "• اكتب القاعدة أو العبارة الرياضية المميزة لـ ($cleanTopic).\n• كيف ننتقل من القراءة البيانية إلى الحساب الجبري والعكس؟",
                    application = "• طبّق النموذج المستخلص للإجابة عن أسئلة الوضعية التطبيقية.\n• فسّر دلالة النتيجة العددية أو البيانية في سياق المسألة."
                )
                else -> StageEvalBundle(
                    warmUp = "• أنجز ذهنياً الحسابات التمهيدية اللازمة قبل الشروع في ($cleanTopic).\n• ذكّر بالقاعدة السابقة المرتبطة بهذه العملية واكتشف الخطأ في المثال المقترح.",
                    discovery = "• استخرج المعطيات العددية اللازمة لبناء مفهوم ($cleanTopic).\n• برّر خطوات الحساب التي اعتمدتها للوصول إلى النتيجة الأولى.",
                    summary = "• أعد صياغة القاعدة أو الخاصية المستخلصة في ($cleanTopic) مع مثال عددي بسيط.\n• متى تُطبّق هذه القاعدة وما الخطأ الشائع الذي يجب تجنبه؟",
                    application = "• أنجز التمرين التطبيقي مع إظهار مراحل الحساب بوضوح.\n• تحقّق من صحة النتيجة باستعمال العملية العكسية أو التقدير."
                )
            }
        }
    }
}

enum class ExerciseDifficulty(val code: String, val arabicLabel: String) {
    EASY("EASY", "سهل (تطبيق مباشر)"),
    MEDIUM("MEDIUM", "متوسط (تدريب)"),
    HARD("HARD", "متقدّم (تحدّي / شهادة)");

    companion object {
        fun fromCode(raw: String): ExerciseDifficulty =
            entries.firstOrNull { it.code == raw } ?: MEDIUM
    }
}

enum class AssessmentCorrectionStatus(val arabicLabel: String) {
    FULL("مصحّح بالكامل ✓"),
    PARTIAL("تصحيح جزئي"),
    NONE("بدون تصحيح")
}

@Keep
data class CustomExercise(
    val id: String = "",
    val userId: String = "",
    val level: String = MathLevel.AM4.code,
    val term: String = AcademicTerm.T1.code,
    val domain: String = "أنشطة عددية",
    val difficulty: String = ExerciseDifficulty.MEDIUM.code,
    val title: String = "",
    val points: Long = 4L,
    val statement: String = "",
    val solution: String = "",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    fun toExerciseItem(): ExerciseItem = ExerciseItem(
        title = title.trim().ifBlank { "تمرين مخصص" },
        points = points.coerceIn(1L, 20L),
        statement = statement.trim(),
        solution = solution.trim()
    )
}

@Keep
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
data class AssessmentDoc(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val docType: String = AssessmentType.TEST.code,
    val level: String = MathLevel.AM4.code,
    val term: String = AcademicTerm.T1.code,
    val durationLabel: String = "1 ساعة",
    val totalPoints: Long = 20L,
    val exercises: List<ExerciseItem> = emptyList(),
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    fun correctionStatus(): AssessmentCorrectionStatus {
        if (exercises.isEmpty()) return AssessmentCorrectionStatus.NONE
        val solved = exercises.count { it.solution.isNotBlank() }
        return when {
            solved == exercises.size -> AssessmentCorrectionStatus.FULL
            solved > 0 -> AssessmentCorrectionStatus.PARTIAL
            else -> AssessmentCorrectionStatus.NONE
        }
    }
}

@Keep
data class PedagogicalLog(
    val id: String = "",
    val userId: String = "",
    val classGroup: String = "",
    val level: String = MathLevel.AM4.code,
    val sessionDate: String = "",
    val activityType: String = LogActivityType.LESSON.code,
    val lessonTitle: String = "",
    val homeworkNote: String = "",
    val observation: String = "",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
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
data class StudentGrade(
    val id: String = "",
    val userId: String = "",
    val classGroup: String = "4م1",
    val level: String = MathLevel.AM4.code,
    val term: String = AcademicTerm.T1.code,
    val studentName: String = "",
    val continuousEval: Double = 0.0,
    val testScore: Double = 0.0,
    val examScore: Double = 0.0,
    val observation: String = "",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    /** Official Algerian CEM term average: (التقويم المستمر + الفرض + الاختبار × 2) / 4 */
    fun computeTermAverage(): Double =
        ((continuousEval + testScore + 2.0 * examScore) / 4.0).coerceIn(0.0, 20.0)
}

@Keep
data class TimetableSlot(
    val id: String = "",
    val userId: String = "",
    val dayOfWeek: Long = SchoolDay.SUNDAY.index,
    val startTime: String = "08:00",
    val endTime: String = "09:00",
    val classGroup: String = "4م1",
    val level: String = MathLevel.AM4.code,
    val room: String = "",
    val linkedNoteId: String = "",
    val linkedNoteTitle: String = "",
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
)

@Keep
data class AttendanceRecord(
    val id: String = "",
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
    val createdAt: AppTimestamp? = null,
    val updatedAt: AppTimestamp? = null
) {
    /** Computes continuous evaluation out of 20 rounded to nearest 0.5 */
    fun computeContinuousEvalScore(): Double {
        val attendancePart = (20.0 - absencesCount * 1.5 - latesCount * 0.5).coerceIn(0.0, 20.0)
        val raw = (behaviorScore * 0.4 + participationPoints * 0.4 + attendancePart * 0.2).coerceIn(0.0, 20.0)
        return kotlin.math.round(raw * 2.0) / 2.0
    }
}


