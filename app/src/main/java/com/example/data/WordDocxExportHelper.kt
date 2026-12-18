package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure native OOXML Microsoft Word (.docx) generator with full Arabic RTL support (<w:bidi/>, <w:rtl/>)
 * and official Algerian Ministry of National Education styling — zero external library bloat.
 */
data class StudentTermComparison(
    val studentName: String,
    val classGroup: String,
    val level: String,
    val t1Avg: Double?,
    val t2Avg: Double?,
    val t3Avg: Double?
) {
    val latestDelta: Double?
        get() = when {
            t3Avg != null && t2Avg != null -> t3Avg - t2Avg
            t3Avg != null && t1Avg != null -> t3Avg - t1Avg
            t2Avg != null && t1Avg != null -> t2Avg - t1Avg
            else -> null
        }

    val latestAvg: Double
        get() = t3Avg ?: t2Avg ?: t1Avg ?: 0.0
}

object WordDocxExportHelper {

    private const val DOCX_MIME =
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

    fun exportAndShareLessonNoteDocx(
        context: Context,
        note: LessonNote,
        profile: TeacherProfile?,
        signatureBitmap: Bitmap? = null
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"
        val levelLabel = MathLevel.fromCode(note.level).arabicLabel
        val termLabel = AcademicTerm.fromCode(note.term).arabicLabel
        val styleLabel = NoteTemplateStyle.fromCode(note.templateStyle).arabicLabel

        val media = DocxMediaRegistry()
        val durations = note.ministerialStageDurationsMinutes()
        val noteBanner = "المذكرة رقم ${note.noteNumber.ifBlank { "......" }} في مادة الرياضيات"
        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(titleBannerXml(noteBanner))
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "الأستاذ(ة): $teacher" to "السنة الدراسية: $year",
                        "الميدان: ${note.domain}" to "المستوى: $levelLabel  •  $termLabel",
                        "المقطع التعليمي: ${note.sequenceTitle}" to "المدة: ${note.durationMinutes} دقيقة ($styleLabel)",
                        "المورد المعرفي: ${note.resourceTitle}" to "المرجع: $noteBanner"
                    )
                )
            )
            append(sectionBlockXml("الكفاءة المستهدفة", sanitizeForWord(note.targetCompetency)))
            val resolvedTools = note.resolvedTeachingTools()
            if (note.expectedDifficulties.isNotBlank() || resolvedTools.isNotBlank()) {
                append(
                    difficultiesAndToolsTableXml(
                        difficulties = sanitizeForWord(note.expectedDifficulties).ifBlank { "—" },
                        tools = sanitizeForWord(resolvedTools).ifBlank { "—" }
                    )
                )
            }
            append(
                lessonNoteStagesTableXml(
                    rows = listOf(
                        listOf("1) التهيئة ووضعية الانطلاق\n(${durations[0]} د)", note.warmUpStage, note.resolvedWarmUpEval()),
                        listOf("2) الوضعية التعلمية والبناء\n(${durations[1]} د)", note.discoveryStage, note.resolvedDiscoveryEval()),
                        listOf("3) الحوصلة وإرساء المورد\n(${durations[2]} د)", note.summaryStage, note.resolvedSummaryEval()),
                        listOf("4) الاستثمار والتقويم\n(${durations[3]} د)", note.applicationStage, note.resolvedApplicationEval())
                    ),
                    media = media
                )
            )
            val remainingNotes = note.resolvedPedagogicalNotesWithoutTools()
            if (remainingNotes.isNotBlank()) {
                append(sectionBlockXml("المكتسبات القبلية والتوجيهات البيداغوجية", sanitizeForWord(remainingNotes)))
            }
            append(signatureTableXml(teacher, signatureBitmap, media))
        }

        val fileName = "OstoraDz_Note_${note.level}_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml, media)
        shareDocx(context, file, "مشاركة المذكرة البيداغوجية (Word)")
        file
    }

    fun exportAndShareAssessmentDocx(
        context: Context,
        doc: AssessmentDoc,
        profile: TeacherProfile?,
        includeSolutions: Boolean,
        signatureBitmap: Bitmap? = null
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"
        val levelLabel = MathLevel.fromCode(doc.level).arabicLabel
        val termLabel = AcademicTerm.fromCode(doc.term).arabicLabel
        val typeLabel = AssessmentType.fromCode(doc.docType).arabicLabel
        val copyTag = if (includeSolutions) "مع التصحيح النموذجي وسلم التنقيط" else "نسخة التلميذ"
        val media = DocxMediaRegistry()

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "المستوى: $levelLabel  •  $termLabel" to "السنة الدراسية: $year",
                        "الأستاذ(ة): $teacher" to "المدة: ${doc.durationLabel}  •  العلامة: /${doc.totalPoints}"
                    )
                )
            )
            append(titleBannerXml("$typeLabel: ${doc.title} ($copyTag)"))

            doc.exercises.forEachIndexed { idx, ex ->
                val exHeading = "${ex.title.ifBlank { "التمرين ${idx + 1}" }}  (${ex.points} نقاط)"
                append(sectionBlockWithMediaXml(exHeading, ex.statement, media))
                if (includeSolutions && ex.solution.isNotBlank()) {
                    append(solutionBoxXml("التصحيح النموذجي:", sanitizeForWord(ex.solution)))
                }
            }

            if (includeSolutions) {
                append(signatureTableXml(teacher, signatureBitmap, media))
            }
            append(paragraphXml("بالتوفيق والنجاح لجميع التلاميذ — إعداد الأستاذ(ة): $teacher", bold = true, center = true, colorHex = "0E5A41"))
        }

        val suffix = if (includeSolutions) "Solution" else "Student"
        val fileName = "OstoraDz_${doc.docType}_${doc.level}_${suffix}_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml, media)
        shareDocx(context, file, "مشاركة الموضوع بصيغة Word")
        file
    }

    fun exportAndShareLaunchSituationDocx(
        context: Context,
        situation: LaunchSituationTemplate,
        profile: TeacherProfile?
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "الأستاذ(ة): $teacher" to "السنة الدراسية: $year",
                        "المستوى: ${situation.level.arabicLabel}  •  ${situation.term.arabicLabel}" to "الميدان: ${situation.domain}"
                    )
                )
            )
            append(titleBannerXml("الوضعية الانطلاقية الأم — ${situation.sequenceTitle}"))
            append(sectionBlockXml("نص الوضعية الانطلاقية (${situation.title})", situation.problemStatement))
            append(sectionBlockXml("التعليمات والأسئلة", situation.tasks))
            append(sectionBlockXml("الموارد المعرفية المستهدفة", situation.targetResources.joinToString("\n") { "• $it" }))
            append(solutionBoxXml("مؤشرات الحل والاستغلال البيداغوجي:", situation.solutionHints))
            append(signatureTableXml(teacher))
        }

        val fileName = "OstoraDz_Launch_${situation.level.code}_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
        shareDocx(context, file, "مشاركة الوضعية الانطلاقية (Word)")
        file
    }

    fun exportAndShareTenurePortfolioDocx(
        context: Context,
        completedChecklist: Set<String>,
        profile: TeacherProfile?
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"
        val items = AlgerianCurriculumCatalog.tenureChecklistItems
        val doneCount = items.count { it.key in completedChecklist }

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "الأستاذ(ة) المتربص(ة): $teacher" to "السنة الدراسية: $year",
                        "مادة التثبيت: الرياضيات (التعليم المتوسط)" to "نسبة الجاهزية: $doneCount / ${items.size}"
                    )
                )
            )
            append(titleBannerXml("عرض حال وبطاقة جاهزية ملف الترسيم (التثبيت)"))
            append(
                stageTableXml(
                    items.mapIndexed { idx, item ->
                        val status = if (item.key in completedChecklist) "✓ جاهز ومحضّر" else "☐ قيد التحضير"
                        Triple("${idx + 1}. ${item.title}", status, item.subtitle)
                    }
                )
            )
            append(paragraphXml("ملخص المحاور التوجيهية للجنة الترسيم:", bold = true, colorHex = "09422F", sizeHalfPts = 26))
            AlgerianCurriculumCatalog.tenureGuides.forEach { guide ->
                append(sectionBlockXml(guide.title, guide.bullets.joinToString("\n") { "• $it" }))
            }
            append(signatureTableXml(teacher))
        }

        val fileName = "OstoraDz_Tenure_Report_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
        shareDocx(context, file, "مشاركة عرض حال الترسيم (Word)")
        file
    }

    /**
     * Exports a complete Algerian CEM Class Council Grade Analysis Report (تقرير تحليل نتائج القسم لمجلس القسم)
     * as a native RTL Word (.docx) document.
     */
    fun exportAndShareClassCouncilReportDocx(
        context: Context,
        classLabel: String,
        termLabel: String,
        grades: List<StudentGrade>,
        profile: TeacherProfile?
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"

        val sorted = grades.sortedByDescending { it.computeTermAverage() }
        val total = sorted.size.coerceAtLeast(1)
        val averages = sorted.map { it.computeTermAverage() }
        val classAvg = if (averages.isEmpty()) 0.0 else averages.average()
        val passCount = averages.count { it >= 10.0 }
        val passRate = if (averages.isEmpty()) 0 else (passCount * 100) / averages.size
        val highest = sorted.firstOrNull()
        val lowest = sorted.lastOrNull()

        val failCount = averages.count { it < 10.0 }
        val midCount = averages.count { it >= 10.0 && it < 12.0 }
        val goodCount = averages.count { it >= 12.0 && it < 15.0 }
        val topCount = averages.count { it >= 15.0 }

        fun pct(n: Int): String = "${(n * 100) / total}%"
        fun fmt(v: Double): String = String.format(Locale.US, "%.2f", v)

        val recommendations = buildString {
            when {
                passRate >= 75 -> appendLine("• نتائج القسم مشجعة وإيجابية عموماً؛ يُوصى بتشجيع التلاميذ المتفوقين بوضعيات تحدٍ وتعمّق.")
                passRate >= 50 -> appendLine("• مستوى القسم متوسط؛ يُوصى بتكثيف حصص الأعمال الموجهة وتدريب التلاميذ على منهجية حل الوضعيات الإدماجية.")
                else -> appendLine("• نسبة النجاح دون المأمول؛ يُوصى ببرمجة خطة معالجة بيداغوجية استعجالية والتنسيق مع أولياء التلاميذ.")
            }
            if (failCount > 0) {
                val strugglingNames = sorted.filter { it.computeTermAverage() < 10.0 }
                    .take(8)
                    .joinToString("، ") { "${it.studentName} (${fmt(it.computeTermAverage())})" }
                appendLine("• التلاميذ المعنيون بحصص المعالجة البيداغوجية ($failCount تلميذ): $strugglingNames.")
            } else {
                appendLine("• لا يوجد تلاميذ دون المعدل في هذا الفوج؛ يُوصى بالمحافظة على نفس وتيرة العمل.")
            }
            appendLine("• تم حساب المعدلات وفق القانون الرسمي للتعليم المتوسط: (التقويم المستمر + الفرض + الاختبار × 2) ÷ 4.")
        }

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "الأستاذ(ة): $teacher" to "السنة الدراسية: $year",
                        "القسم / الفوج: $classLabel" to "الفصل: $termLabel • المادة: الرياضيات"
                    )
                )
            )
            append(titleBannerXml("تقرير تحليل نتائج القسم لمجلس القسم — $classLabel ($termLabel)"))

            // Summary KPI table
            append(
                infoTableXml(
                    listOf(
                        "عدد التلاميذ المسجلين: ${sorted.size} تلميذ" to "المعدل العام للقسم: ${fmt(classAvg)} / 20",
                        "عدد الناجحين (≥ 10): $passCount تلميذ" to "نسبة النجاح الإجمالية: $passRate%",
                        "أعلى معدل: ${highest?.let { "${fmt(it.computeTermAverage())} (${it.studentName})" } ?: "—"}" to
                            "أدنى معدل: ${lowest?.let { "${fmt(it.computeTermAverage())} (${it.studentName})" } ?: "—"}"
                    )
                )
            )
            append(paragraphXml("1) توزيع التلاميذ حسب فئات المعدلات:", bold = true, colorHex = "09422F", sizeHalfPts = 24))
            append(
                customTableXml(
                    headers = listOf("فئة المعدل" to 2800, "عدد التلاميذ" to 1900, "النسبة المئوية" to 1900, "التقدير البيداغوجي" to 2900),
                    rows = listOf(
                        listOf("أقل من 10 (< 10)", "$failCount", pct(failCount), "فئة المعالجة البيداغوجية"),
                        listOf("من 10 إلى 11.99", "$midCount", pct(midCount), "فئة متوسطة تحتاج دعماً"),
                        listOf("من 12 إلى 14.99", "$goodCount", pct(goodCount), "فئة حسنة وجيدة"),
                        listOf("15 فما فوق (≥ 15)", "$topCount", pct(topCount), "فئة التميز والتفوق")
                    )
                )
            )

            append(sectionBlockXml("2) قراءة تحليلية وتوصيات لمجلس القسم", recommendations))

            append(paragraphXml("3) كشف النتائج والملاحظات الفصلية (مرتّباً تنازلياً):", bold = true, colorHex = "09422F", sizeHalfPts = 24))
            append(
                customTableXml(
                    headers = listOf(
                        "الرقم" to 700,
                        "الاسم واللقب" to 2500,
                        "تقويم" to 900,
                        "فرض" to 900,
                        "اختبار" to 950,
                        "المعدل" to 1050,
                        "الملاحظة الفصلية" to 2500
                    ),
                    rows = sorted.mapIndexed { idx, g ->
                        val avg = g.computeTermAverage()
                        val obs = g.observation.ifBlank { GradeCsvHelper.generateAutoObservation(avg, g.continuousEval) }
                        listOf(
                            "${idx + 1}",
                            g.studentName,
                            fmt(g.continuousEval),
                            fmt(g.testScore),
                            fmt(g.examScore),
                            fmt(avg),
                            obs
                        )
                    }
                )
            )
            append(signatureTableXml(teacher))
        }

        val safeClass = classLabel.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_-]"), "_")
        val fileName = "OstoraDz_Council_Report_${safeClass}_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
        shareDocx(context, file, "مشاركة تقرير مجلس القسم (Word)")
        file
    }

    /**
     * Exports the teacher's full Sunday–Thursday Weekly Timetable as a formatted Word (.docx) document.
     */
    fun exportAndShareTimetableDocx(
        context: Context,
        slots: List<TimetableSlot>,
        profile: TeacherProfile?
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"

        val rows = mutableListOf<List<String>>()
        SchoolDay.entries.forEach { day ->
            val daySlots = slots.filter { it.dayOfWeek == day.index }.sortedBy { it.startTime }
            if (daySlots.isEmpty()) {
                rows.add(listOf(day.arabicLabel, "—", "—", "—", "لا توجد حصص"))
            } else {
                daySlots.forEach { s ->
                    rows.add(
                        listOf(
                            day.arabicLabel,
                            "${s.startTime} - ${s.endTime}",
                            "${s.classGroup} (${MathLevel.fromCode(s.level).shortLabel})",
                            s.room.ifBlank { "—" },
                            s.linkedNoteTitle.ifBlank { "حصة رياضيات" }
                        )
                    )
                }
            }
        }

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "الأستاذ(ة): $teacher" to "السنة الدراسية: $year",
                        "المادة: الرياضيات" to "الحجم الساعي المسجل: ${slots.size} حصة أسبوعياً"
                    )
                )
            )
            append(titleBannerXml("جدول التوقيت الأسبوعي للأستاذ — $year"))
            append(
                customTableXml(
                    headers = listOf(
                        "اليوم" to 1300,
                        "التوقيت" to 1700,
                        "القسم والمستوى" to 2100,
                        "القاعة" to 1200,
                        "المذكرة / المورد المرتبط" to 3200
                    ),
                    rows = rows
                )
            )
            append(signatureTableXml(teacher))
        }

        val fileName = "OstoraDz_Timetable_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
        shareDocx(context, file, "مشاركة جدول التوقيت الأسبوعي (Word)")
        file
    }

    /**
     * Exports an Algerian CEM Integration Situation with its official 4-criteria Evaluation Rubric table (.docx).
     */
    fun exportAndShareIntegrationSituationDocx(
        context: Context,
        situation: IntegrationSituationTemplate,
        profile: TeacherProfile?,
        includeSolution: Boolean
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "الأستاذ(ة): $teacher" to "السنة الدراسية: $year",
                        "المستوى: ${situation.level.arabicLabel} • ${situation.term.arabicLabel}" to "المقطع: ${situation.sequenceTitle}"
                    )
                )
            )
            append(titleBannerXml("وضعية إدماجية: ${situation.title}"))
            append(sectionBlockXml("نص الوضعية الإدماجية", sanitizeForWord(situation.contextStatement)))
            append(sectionBlockXml("التعليمات والأسئلة", situation.instructions))
            append(paragraphXml("شبكة التقويم ومعايير التصحيح الرسمية (8 نقاط):", bold = true, colorHex = "09422F", sizeHalfPts = 24))
            append(
                customTableXml(
                    headers = listOf("المعيار" to 2400, "المؤشرات البيداغوجية" to 5700, "العلامة" to 1400),
                    rows = situation.rubric.map { listOf(it.criterionName, it.indicator, it.points) }
                )
            )
            if (includeSolution) {
                append(solutionBoxXml("الحل النموذجي المقترح:", situation.modelSolution))
            }
            append(signatureTableXml(teacher))
        }

        val tag = if (includeSolution) "WithRubricAndSolution" else "Student"
        val fileName = "OstoraDz_Integration_${situation.level.code}_${tag}_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
        shareDocx(context, file, "مشاركة الوضعية الإدماجية وشبكة التقويم (Word)")
        file
    }

    /**
     * Exports an Individual Student Follow-Up Card (بطاقة المتابعة البيداغوجية الفردية) as Word (.docx).
     */
    fun exportAndShareStudentReportCardDocx(
        context: Context,
        grade: StudentGrade,
        attendance: AttendanceRecord?,
        teacherNote: String,
        profile: TeacherProfile?
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"
        val termLabel = AcademicTerm.fromCode(grade.term).arabicLabel
        val levelLabel = MathLevel.fromCode(grade.level).arabicLabel
        val avg = grade.computeTermAverage()
        fun fmt(v: Double): String = String.format(Locale.US, "%.2f", v)

        val autoRemark = teacherNote.ifBlank {
            grade.observation.ifBlank { GradeCsvHelper.generateAutoObservation(avg, grade.continuousEval) }
        }

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "الأستاذ(ة): $teacher" to "السنة الدراسية: $year",
                        "التلميذ(ة): ${grade.studentName}" to "القسم: ${grade.classGroup} ($levelLabel) • $termLabel"
                    )
                )
            )
            append(titleBannerXml("بطاقة المتابعة البيداغوجية الفردية — مادة الرياضيات"))
            append(
                customTableXml(
                    headers = listOf("التقويم المستمر /20" to 2375, "الفرض المحروس /20" to 2375, "الاختبار الفصلي /20" to 2375, "المعدل الفصلي /20" to 2375),
                    rows = listOf(listOf(fmt(grade.continuousEval), fmt(grade.testScore), fmt(grade.examScore), fmt(avg)))
                )
            )
            if (attendance != null) {
                append(
                    customTableXml(
                        headers = listOf("عدد الغيابات" to 2375, "عدد التأخرات" to 2375, "المشاركة /20" to 2375, "السلوك والانضباط /20" to 2375),
                        rows = listOf(
                            listOf(
                                "${attendance.absencesCount}",
                                "${attendance.latesCount}",
                                "${attendance.participationPoints}",
                                "${attendance.behaviorScore}"
                            )
                        )
                    )
                )
            }
            append(sectionBlockXml("التقدير العام وملاحظات أستاذ المادة لولي الأمر", autoRemark))
            append(
                infoTableXml(
                    listOf(
                        "إمضاء أستاذ الرياضيات: $teacher" to "إمضاء وملاحظة ولي أمر التلميذ(ة): .........................."
                    )
                )
            )
        }

        val fileName = "OstoraDz_Student_Card_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
        shareDocx(context, file, "مشاركة بطاقة المتابعة الفردية (Word)")
        file
    }

    /**
     * Exports an official Algerian CEM Parent Summons (استدعاء ولي أمر التلميذ) as Word (.docx).
     */
    fun exportAndShareParentSummonsDocx(
        context: Context,
        studentName: String,
        classGroup: String,
        reason: String,
        appointmentDate: String,
        profile: TeacherProfile?
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "السنة الدراسية: $year" to "المادة: الرياضيات"
                    )
                )
            )
            append(titleBannerXml("استدعاء ولي أمر التلميذ(ة)"))
            append(paragraphXml("السيد(ة) ولي أمر التلميذ(ة): $studentName — القسم: $classGroup", bold = true, sizeHalfPts = 24, colorHex = "09422F"))
            append(
                paragraphXml(
                    "تحية تربوية طيبة وبعد، يشرفني أن أدعوكم للحضور إلى المؤسسة يوم: ${appointmentDate.ifBlank { "أقرب وقت ممكن" }} لمقابلة أستاذ مادة الرياضيات ومناقشة وضعية ابنكم/ابنتكم التربوية.",
                    sizeHalfPts = 22,
                    colorHex = "15211D"
                )
            )
            append(sectionBlockXml("موضوع الاستدعاء وسبب المتابعة", reason.ifBlank { "متابعة النتائج الدراسية والمواظبة في مادة الرياضيات وتنسيق خطة دعم بيداغوجي." }))
            append(paragraphXml("حضوركم وتعاونكم معنا يساهم بشكل مباشر في تحسين نتائج أبنائنا ومرافقتهم نحو النجاح.", bold = true, center = true, colorHex = "0E5A41"))
            append(signatureTableXml(teacher))
        }

        val fileName = "OstoraDz_Parent_Summons_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
        shareDocx(context, file, "مشاركة استدعاء ولي الأمر (Word)")
        file
    }

    /**
     * Exports a Final Revision Summary Sheet (ملخص المراجعة النهائية) as Word (.docx) for printing.
     */
    fun exportAndShareRevisionSheetDocx(
        context: Context,
        sheet: RevisionSummarySheet,
        profile: TeacherProfile?
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "إعداد الأستاذ(ة): $teacher" to "السنة الدراسية: $year",
                        "المستوى: ${sheet.level.arabicLabel} • ${sheet.term.arabicLabel}" to "الميدان: ${sheet.domain}"
                    )
                )
            )
            append(titleBannerXml("ملخص المراجعة المركّزة — ${sheet.title}"))
            append(sectionBlockXml("1) أهم القوانين والخواص الأساسية", sheet.keyRules.joinToString("\n") { "• $it" }))
            append(solutionBoxXml("2) أخطاء شائعة يجب تجنّبها يوم الاختبار:", sheet.commonMistakes.joinToString("\n") { "⚠ $it" }))
            append(sectionBlockXml("3) أمثلة نموذجية محلولة", sheet.workedExamples.joinToString("\n") { "• $it" }))
            append(paragraphXml("بالتوفيق والنجاح لجميع التلاميذ — إعداد الأستاذ(ة): $teacher", bold = true, center = true, colorHex = "0E5A41"))
        }

        val fileName = "OstoraDz_Revision_${sheet.level.code}_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
        shareDocx(context, file, "مشاركة ملخص المراجعة (Word)")
        file
    }

    /**
     * Exports a complete Inspection Binder (الحقيبة التفتيشية الشاملة) combining teacher identity,
     * annual progression, tenure checklist, gradebook stats, assessments, notes, and daily logs.
     */
    fun exportAndShareInspectionBinderDocx(
        context: Context,
        profile: TeacherProfile?,
        notes: List<LessonNote>,
        assessments: List<AssessmentDoc>,
        logs: List<PedagogicalLog>,
        grades: List<StudentGrade>,
        timetableSlots: List<TimetableSlot>,
        attendanceRecords: List<AttendanceRecord>
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"
        val completedRes = profile?.completedResources.orEmpty().toSet()
        val tenureDone = profile?.tenureChecklist.orEmpty().toSet()
        val tenureItems = AlgerianCurriculumCatalog.tenureChecklistItems
        val tenurePct = if (tenureItems.isEmpty()) 0 else (tenureItems.count { it.key in tenureDone } * 100) / tenureItems.size

        val progressionRows = MathLevel.entries.map { lvl ->
            val allRes = AlgerianCurriculumCatalog.allResourcesForLevel(lvl)
            val done = allRes.count { it.key in completedRes }
            val pct = if (allRes.isEmpty()) 0 else (done * 100) / allRes.size
            listOf(lvl.arabicLabel, "$done / ${allRes.size}", "$pct%")
        }

        val termRows = AcademicTerm.entries.map { term ->
            val tGrades = grades.filter { it.term == term.code }
            if (tGrades.isEmpty()) {
                listOf(term.arabicLabel, "0", "—", "—")
            } else {
                val avgs = tGrades.map { it.computeTermAverage() }
                val passPct = (avgs.count { it >= 10.0 } * 100) / avgs.size
                listOf(
                    term.arabicLabel,
                    "${tGrades.size}",
                    String.format(Locale.US, "%.2f / 20", avgs.average()),
                    "$passPct%"
                )
            }
        }

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "الأستاذ(ة): $teacher" to "السنة الدراسية: $year",
                        "المذكرات: ${notes.size} | الفروض: ${assessments.size}" to "الحصص الأسبوعية: ${timetableSlots.size} | المتابعة: ${attendanceRecords.size}"
                    )
                )
            )
            append(titleBannerXml("الحقيبة التفتيشية الشاملة لأستاذ مادة الرياضيات"))

            append(sectionBlockXml("1) متابعة تنفيذ التدرج السنوي الوزاري (1م – 4م)", ""))
            append(
                customTableXml(
                    headers = listOf("المستوى" to 3800, "الموارد المنجزة" to 3200, "نسبة الإنجاز" to 2500),
                    rows = progressionRows
                )
            )

            append(sectionBlockXml("2) قائمة جاهزية وثائق التفتيش والترسيم ($tenurePct%)", ""))
            append(
                customTableXml(
                    headers = listOf("الوثيقة البيداغوجية" to 6500, "الوضعية" to 3000),
                    rows = tenureItems.map { item ->
                        listOf(item.title, if (item.key in tenureDone) "متوفّرة ✓" else "قيد الإعداد")
                    }
                )
            )

            append(sectionBlockXml("3) ملخص نتائج التلاميذ عبر الفصول الثلاثة", ""))
            append(
                customTableXml(
                    headers = listOf("الفصل" to 2800, "عدد التلاميذ" to 2000, "المعدل العام" to 2500, "نسبة النجاح" to 2200),
                    rows = termRows
                )
            )

            if (notes.isNotEmpty()) {
                append(
                    sectionBlockXml(
                        "4) فهرس المذكرات البيداغوجية المحفوظة (${notes.size})",
                        notes.take(15).joinToString("\n") { n ->
                            "• ${MathLevel.fromCode(n.level).shortLabel} (${n.domain}): ${n.resourceTitle}"
                        }
                    )
                )
            }
            if (assessments.isNotEmpty()) {
                append(
                    sectionBlockXml(
                        "5) فهرس الفروض والاختبارات المحفوظة (${assessments.size})",
                        assessments.take(15).joinToString("\n") { a ->
                            "• ${AssessmentType.fromCode(a.docType).arabicLabel} (${MathLevel.fromCode(a.level).shortLabel}): ${a.title}"
                        }
                    )
                )
            }
            if (logs.isNotEmpty()) {
                append(
                    sectionBlockXml(
                        "6) أحدث حصص دفتر النصوص اليومي (${logs.size})",
                        logs.take(15).joinToString("\n") { l ->
                            "• [${l.sessionDate}] ${l.classGroup} — ${l.lessonTitle}"
                        }
                    )
                )
            }
            append(signatureTableXml(teacher))
        }

        val fileName = "OstoraDz_Inspection_Binder_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
        shareDocx(context, file, "مشاركة الحقيبة التفتيشية الشاملة (Word)")
        file
    }

    /**
     * Exports a Tri-Term (T1 / T2 / T3) Student Comparison Report as Word (.docx).
     */
    fun exportAndShareTermComparisonDocx(
        context: Context,
        classLabel: String,
        comparisons: List<StudentTermComparison>,
        profile: TeacherProfile?
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"
        fun fmtOpt(v: Double?): String = if (v == null) "—" else String.format(Locale.US, "%.2f", v)

        val improvedCount = comparisons.count { (it.latestDelta ?: 0.0) > 0.25 }
        val declinedCount = comparisons.count { (it.latestDelta ?: 0.0) < -0.25 }

        val tableRows = comparisons.map { item ->
            val deltaText = item.latestDelta?.let { d ->
                when {
                    d > 0.25 -> "+${String.format(Locale.US, "%.2f", d)} (تحسن)"
                    d < -0.25 -> "${String.format(Locale.US, "%.2f", d)} (تراجع)"
                    else -> "${String.format(Locale.US, "%.2f", d)} (مستقر)"
                }
            } ?: "—"
            listOf(
                item.studentName,
                item.classGroup,
                fmtOpt(item.t1Avg),
                fmtOpt(item.t2Avg),
                fmtOpt(item.t3Avg),
                deltaText
            )
        }

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "الأستاذ(ة): $teacher" to "السنة الدراسية: $year",
                        "القسم: $classLabel" to "المتحسنون: $improvedCount  |  المتراجعون: $declinedCount"
                    )
                )
            )
            append(titleBannerXml("تقرير مقارنة النتائج عبر الفصول الثلاثة (ف1 / ف2 / ف3)"))
            append(
                customTableXml(
                    headers = listOf(
                        "اسم التلميذ(ة)" to 2500,
                        "القسم" to 1100,
                        "الفصل 1" to 1350,
                        "الفصل 2" to 1350,
                        "الفصل 3" to 1350,
                        "التطوّر" to 1850
                    ),
                    rows = tableRows
                )
            )
            append(signatureTableXml(teacher))
        }

        val fileName = "OstoraDz_Terms_Comparison_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
        shareDocx(context, file, "مشاركة مقارنة الفصول الثلاثة (Word)")
        file
    }

    private fun customTableXml(
        headers: List<Pair<String, Int>>,
        rows: List<List<String>>
    ): String = buildString {
        val gridXml = headers.joinToString("") { (_, w) -> "<w:gridCol w:w=\"$w\"/>" }
        append(
            """
            <w:tbl>
              <w:tblPr>
                <w:bidiVisual/>
                <w:tblW w:w="9500" w:type="dxa"/>
                <w:tblBorders>
                  <w:top w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:bottom w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:left w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:right w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:insideH w:val="single" w:sz="4" w:color="C8CFCB"/>
                  <w:insideV w:val="single" w:sz="4" w:color="C8CFCB"/>
                </w:tblBorders>
              </w:tblPr>
              <w:tblGrid>$gridXml</w:tblGrid>
              <w:tr>
            """.trimIndent()
        )
        headers.forEach { (title, width) ->
            append(
                """
                <w:tc>
                  <w:tcPr><w:tcW w:w="$width" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="0E5A41"/></w:tcPr>
                  ${paragraphXml(title, bold = true, center = true, sizeHalfPts = 19, colorHex = "FFFFFF")}
                </w:tc>
                """.trimIndent()
            )
        }
        append("</w:tr>")
        rows.forEachIndexed { rIdx, row ->
            val bg = if (rIdx % 2 == 0) "FFFFFF" else "F6FBF8"
            append("<w:tr>")
            headers.forEachIndexed { cIdx, (_, width) ->
                val cellText = row.getOrNull(cIdx).orEmpty().ifBlank { "—" }
                append(
                    """
                    <w:tc>
                      <w:tcPr><w:tcW w:w="$width" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="$bg"/></w:tcPr>
                      ${paragraphXml(cellText, bold = cIdx == 0, center = cIdx == 0 || width <= 1400, sizeHalfPts = 18, colorHex = "15211D")}
                    </w:tc>
                    """.trimIndent()
                )
            }
            append("</w:tr>")
        }
        append("</w:tbl>")
        append(paragraphXml("", sizeHalfPts = 10))
    }

    private fun sanitizeForWord(raw: String): String {
        val figs = GeometryFigureParser.extractFigures(raw)
        val clean = GeometryFigureParser.stripFigureTokens(raw).trim()
        if (figs.isEmpty()) return clean
        val figNotes = figs.joinToString("\n") { fig ->
            "[شكل هندسي مرفق: ${fig.type.arabicLabel} (${fig.labels}) — يُعرض مرسوماً في نسخة PDF]"
        }
        return if (clean.isBlank()) figNotes else "$clean\n$figNotes"
    }

    private fun writeDocxFile(
        context: Context,
        fileName: String,
        bodyXml: String,
        media: DocxMediaRegistry = DocxMediaRegistry()
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, fileName)

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            addZipEntry(zip, "[Content_Types].xml", buildContentTypesXml(media.items.isNotEmpty()))
            addZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            addZipEntry(zip, "word/_rels/document.xml.rels", buildDocumentRelsXml(media))
            addZipEntry(zip, "word/styles.xml", STYLES_XML)
            addZipEntry(zip, "word/document.xml", wrapDocumentXml(bodyXml))
            media.items.forEach { entry ->
                zip.putNextEntry(ZipEntry("word/${entry.targetPath}"))
                zip.write(entry.pngBytes)
                zip.closeEntry()
            }
        }
        return outFile
    }

    private fun addZipEntry(zip: ZipOutputStream, entryName: String, content: String) {
        zip.putNextEntry(ZipEntry(entryName))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun shareDocx(context: Context, file: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = DOCX_MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun timestampSlug(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    private fun escapeXml(text: String): String = MathTypesettingHelper.formatForDocument(text)
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun ministryHeaderXml(): String = buildString {
        append(paragraphXml("الجمهورية الجزائرية الديمقراطية الشعبية", bold = true, center = true, sizeHalfPts = 26, colorHex = "09422F"))
        append(paragraphXml("وزارة التربية الوطنية", bold = true, center = true, sizeHalfPts = 24, colorHex = "0E5A41"))
    }

    private fun titleBannerXml(title: String): String = """
        <w:p>
          <w:pPr>
            <w:bidi/>
            <w:jc w:val="center"/>
            <w:shd w:val="clear" w:color="auto" w:fill="09422F"/>
            <w:spacing w:before="140" w:after="140"/>
          </w:pPr>
          <w:r>
            <w:rPr>
              <w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial"/>
              <w:rtl/>
              <w:b/><w:bCs/>
              <w:color w:val="FFFFFF"/>
              <w:sz w:val="28"/><w:szCs w:val="28"/>
            </w:rPr>
            <w:t xml:space="preserve">${escapeXml(title)}</w:t>
          </w:r>
        </w:p>
    """.trimIndent()

    private fun sectionBlockWithMediaXml(
        heading: String,
        rawContent: String,
        media: DocxMediaRegistry
    ): String = buildString {
        val figs = GeometryFigureParser.extractFigures(rawContent)
        val clean = GeometryFigureParser.stripFigureTokens(rawContent)
        append(sectionBlockXml(heading, clean))
        figs.forEach { fig ->
            val bmp = renderFigureBitmap(fig)
            val drawingXml = media.registerBitmap(bmp, widthEmu = 4_600_000L, heightEmu = 2_650_000L)
            append(drawingXml)
        }
    }

    private fun renderFigureBitmap(spec: GeometryFigureSpec): Bitmap {
        val w = 720
        val h = 420
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        GeometryFigureRenderer.draw(canvas, spec, 0f, 0f, w.toFloat(), h.toFloat())
        return bmp
    }

    private fun sectionBlockXml(heading: String, content: String): String = buildString {
        append(
            """
            <w:p>
              <w:pPr>
                <w:bidi/>
                <w:jc w:val="right"/>
                <w:shd w:val="clear" w:color="auto" w:fill="D4EFE3"/>
                <w:spacing w:before="140" w:after="60"/>
              </w:pPr>
              <w:r>
                <w:rPr>
                  <w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial"/>
                  <w:rtl/>
                  <w:b/><w:bCs/>
                  <w:color w:val="05291D"/>
                  <w:sz w:val="24"/><w:szCs w:val="24"/>
                </w:rPr>
                <w:t xml:space="preserve">${escapeXml(heading)}</w:t>
              </w:r>
            </w:p>
            """.trimIndent()
        )
        content.lines().forEach { line ->
            if (line.isNotBlank()) {
                append(paragraphXml(line.trim(), bold = false, center = false, sizeHalfPts = 22, colorHex = "15211D"))
            }
        }
    }

    private fun solutionBoxXml(heading: String, content: String): String = buildString {
        append(
            """
            <w:tbl>
              <w:tblPr>
                <w:bidiVisual/>
                <w:tblW w:w="9500" w:type="dxa"/>
                <w:tblBorders>
                  <w:top w:val="single" w:sz="6" w:color="B87B14"/>
                  <w:bottom w:val="single" w:sz="6" w:color="B87B14"/>
                  <w:left w:val="single" w:sz="6" w:color="B87B14"/>
                  <w:right w:val="single" w:sz="16" w:color="B87B14"/>
                </w:tblBorders>
              </w:tblPr>
              <w:tblGrid><w:gridCol w:w="9500"/></w:tblGrid>
              <w:tr>
                <w:tc>
                  <w:tcPr>
                    <w:tcW w:w="9500" w:type="dxa"/>
                    <w:shd w:val="clear" w:color="auto" w:fill="FFF9EC"/>
                  </w:tcPr>
                  ${paragraphXml(heading, bold = true, center = false, sizeHalfPts = 22, colorHex = "B87B14")}
                  ${content.lines().filter { it.isNotBlank() }.joinToString("") { paragraphXml(it.trim(), bold = false, center = false, sizeHalfPts = 20, colorHex = "15211D") }}
                </w:tc>
              </w:tr>
            </w:tbl>
            """.trimIndent()
        )
        append(paragraphXml("", sizeHalfPts = 10))
    }

    private fun infoTableXml(rows: List<Pair<String, String>>): String = buildString {
        append(
            """
            <w:tbl>
              <w:tblPr>
                <w:bidiVisual/>
                <w:tblW w:w="9500" w:type="dxa"/>
                <w:tblBorders>
                  <w:top w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:bottom w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:left w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:right w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:insideH w:val="single" w:sz="4" w:color="C8CFCB"/>
                  <w:insideV w:val="single" w:sz="4" w:color="C8CFCB"/>
                </w:tblBorders>
              </w:tblPr>
              <w:tblGrid><w:gridCol w:w="4750"/><w:gridCol w:w="4750"/></w:tblGrid>
            """.trimIndent()
        )
        rows.forEach { (rightCol, leftCol) ->
            append(
                """
                <w:tr>
                  <w:tc>
                    <w:tcPr>
                      <w:tcW w:w="4750" w:type="dxa"/>
                      <w:shd w:val="clear" w:color="auto" w:fill="F8F6F0"/>
                    </w:tcPr>
                    ${paragraphXml(rightCol, bold = true, sizeHalfPts = 20, colorHex = "09422F")}
                  </w:tc>
                  <w:tc>
                    <w:tcPr>
                      <w:tcW w:w="4750" w:type="dxa"/>
                      <w:shd w:val="clear" w:color="auto" w:fill="F8F6F0"/>
                    </w:tcPr>
                    ${paragraphXml(leftCol, bold = true, sizeHalfPts = 20, colorHex = "09422F")}
                  </w:tc>
                </w:tr>
                """.trimIndent()
            )
        }
        append("</w:tbl>")
    }

    private fun difficultiesAndToolsTableXml(
        difficulties: String,
        tools: String
    ): String = customTableXml(
        headers = listOf(
            "الصعوبات المتوقعة (من المنهاج والدليل والوثيقة المرافقة)" to 6000,
            "الوسائل" to 3500
        ),
        rows = listOf(listOf(difficulties, tools))
    )

    private fun lessonNoteStagesTableXml(
        rows: List<List<String>>,
        media: DocxMediaRegistry = DocxMediaRegistry()
    ): String = buildString {
        val headers = listOf(
            "المراحل والمدة" to 1600,
            "سير الدرس" to 5200,
            "التقويم" to 2700
        )
        val gridXml = headers.joinToString("") { (_, w) -> "<w:gridCol w:w=\"$w\"/>" }
        append(
            """
            <w:tbl>
              <w:tblPr>
                <w:bidiVisual/>
                <w:tblW w:w="9500" w:type="dxa"/>
                <w:tblBorders>
                  <w:top w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:bottom w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:left w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:right w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:insideH w:val="single" w:sz="4" w:color="C8CFCB"/>
                  <w:insideV w:val="single" w:sz="4" w:color="C8CFCB"/>
                </w:tblBorders>
              </w:tblPr>
              <w:tblGrid>$gridXml</w:tblGrid>
              <w:tr>
            """.trimIndent()
        )
        headers.forEach { (title, width) ->
            append(
                """
                <w:tc>
                  <w:tcPr><w:tcW w:w="$width" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="0E5A41"/></w:tcPr>
                  ${paragraphXml(title, bold = true, center = true, sizeHalfPts = 19, colorHex = "FFFFFF")}
                </w:tc>
                """.trimIndent()
            )
        }
        append("</w:tr>")
        rows.forEachIndexed { rIdx, row ->
            val bg = if (rIdx % 2 == 0) "FFFFFF" else "F6FBF8"
            val stageTitle = row.getOrElse(0) { "" }
            val rawActivity = row.getOrElse(1) { "—" }
            val rawEval = row.getOrElse(2) { "—" }.ifBlank { "—" }

            val figs = GeometryFigureParser.extractFigures(rawActivity)
            val cleanActivity = GeometryFigureParser.stripFigureTokens(rawActivity).ifBlank { if (figs.isEmpty()) "—" else "" }
            val activityXml = buildString {
                if (cleanActivity.isNotBlank()) {
                    cleanActivity.lines().filter { it.isNotBlank() }.forEach { line ->
                        append(paragraphXml(line.trim(), bold = false, center = false, sizeHalfPts = 18, colorHex = "15211D"))
                    }
                }
                figs.forEach { fig ->
                    val bmp = renderFigureBitmap(fig)
                    append(media.registerBitmap(bmp, widthEmu = 3_250_000L, heightEmu = 1_880_000L))
                }
                if (isEmpty()) append(paragraphXml("—", sizeHalfPts = 18, colorHex = "15211D"))
            }

            append(
                """
                <w:tr>
                  <w:tc>
                    <w:tcPr><w:tcW w:w="1600" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="$bg"/></w:tcPr>
                    ${paragraphXml(stageTitle, bold = true, center = true, sizeHalfPts = 18, colorHex = "09422F")}
                  </w:tc>
                  <w:tc>
                    <w:tcPr><w:tcW w:w="5200" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="$bg"/></w:tcPr>
                    $activityXml
                  </w:tc>
                  <w:tc>
                    <w:tcPr><w:tcW w:w="2700" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="$bg"/></w:tcPr>
                    ${paragraphXml(GeometryFigureParser.stripFigureTokens(rawEval).ifBlank { "—" }, bold = false, center = false, sizeHalfPts = 18, colorHex = "15211D")}
                  </w:tc>
                </w:tr>
                """.trimIndent()
            )
        }
        append("</w:tbl>")
        append(paragraphXml("", sizeHalfPts = 10))
    }

    private fun stageTableXml(rows: List<Triple<String, String, String>>): String = buildString {
        append(
            """
            <w:tbl>
              <w:tblPr>
                <w:bidiVisual/>
                <w:tblW w:w="9500" w:type="dxa"/>
                <w:tblBorders>
                  <w:top w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:bottom w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:left w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:right w:val="single" w:sz="6" w:color="0E5A41"/>
                  <w:insideH w:val="single" w:sz="4" w:color="C8CFCB"/>
                  <w:insideV w:val="single" w:sz="4" w:color="C8CFCB"/>
                </w:tblBorders>
              </w:tblPr>
              <w:tblGrid><w:gridCol w:w="2200"/><w:gridCol w:w="1200"/><w:gridCol w:w="6100"/></w:tblGrid>
              <w:tr>
                <w:tc>
                  <w:tcPr><w:tcW w:w="2200" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="0E5A41"/></w:tcPr>
                  ${paragraphXml("المرحلة / المحور", bold = true, center = true, sizeHalfPts = 21, colorHex = "FFFFFF")}
                </w:tc>
                <w:tc>
                  <w:tcPr><w:tcW w:w="1200" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="0E5A41"/></w:tcPr>
                  ${paragraphXml("المدة / الحالة", bold = true, center = true, sizeHalfPts = 21, colorHex = "FFFFFF")}
                </w:tc>
                <w:tc>
                  <w:tcPr><w:tcW w:w="6100" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="0E5A41"/></w:tcPr>
                  ${paragraphXml("سير النشاط والمحتوى البيداغوجي", bold = true, center = true, sizeHalfPts = 21, colorHex = "FFFFFF")}
                </w:tc>
              </w:tr>
            """.trimIndent()
        )
        rows.forEach { (stage, meta, body) ->
            val contentParagraphs = body.lines().filter { it.isNotBlank() }
                .ifEmpty { listOf("—") }
                .joinToString("") { paragraphXml(it.trim(), sizeHalfPts = 20, colorHex = "15211D") }
            append(
                """
                <w:tr>
                  <w:tc>
                    <w:tcPr><w:tcW w:w="2200" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="F4FBF8"/></w:tcPr>
                    ${paragraphXml(stage, bold = true, sizeHalfPts = 20, colorHex = "09422F")}
                  </w:tc>
                  <w:tc>
                    <w:tcPr><w:tcW w:w="1200" w:type="dxa"/></w:tcPr>
                    ${paragraphXml(meta, bold = true, center = true, sizeHalfPts = 19, colorHex = "B87B14")}
                  </w:tc>
                  <w:tc>
                    <w:tcPr><w:tcW w:w="6100" w:type="dxa"/></w:tcPr>
                    $contentParagraphs
                  </w:tc>
                </w:tr>
                """.trimIndent()
            )
        }
        append("</w:tbl>")
    }

    private fun signatureTableXml(
        teacher: String,
        signatureBitmap: Bitmap? = null,
        media: DocxMediaRegistry? = null
    ): String {
        val sigDrawing = if (signatureBitmap != null && media != null) {
            media.registerBitmap(signatureBitmap, widthEmu = 1_300_000L, heightEmu = 430_000L)
        } else {
            ""
        }
        return """
        <w:p><w:pPr><w:bidi/><w:spacing w:before="140" w:after="60"/></w:pPr></w:p>
        <w:tbl>
          <w:tblPr>
            <w:bidiVisual/>
            <w:tblW w:w="9500" w:type="dxa"/>
            <w:tblBorders>
              <w:top w:val="single" w:sz="4" w:color="C8CFCB"/>
              <w:bottom w:val="single" w:sz="4" w:color="C8CFCB"/>
              <w:left w:val="single" w:sz="4" w:color="C8CFCB"/>
              <w:right w:val="single" w:sz="4" w:color="C8CFCB"/>
              <w:insideV w:val="single" w:sz="4" w:color="C8CFCB"/>
            </w:tblBorders>
          </w:tblPr>
          <w:tblGrid><w:gridCol w:w="3166"/><w:gridCol w:w="3167"/><w:gridCol w:w="3167"/></w:tblGrid>
          <w:tr>
            <w:tc><w:tcPr><w:tcW w:w="3166" w:type="dxa"/></w:tcPr>${paragraphXml("إعداد وإمضاء الأستاذ(ة):\n$teacher", bold = true, center = true, sizeHalfPts = 19, colorHex = "09422F")}$sigDrawing</w:tc>
            <w:tc><w:tcPr><w:tcW w:w="3167" w:type="dxa"/></w:tcPr>${paragraphXml("ختم وتأشيرة المدير(ة):", bold = true, center = true, sizeHalfPts = 19, colorHex = "09422F")}</w:tc>
            <w:tc><w:tcPr><w:tcW w:w="3167" w:type="dxa"/></w:tcPr>${paragraphXml("ملاحظة وتأشيرة المفتش(ة):", bold = true, center = true, sizeHalfPts = 19, colorHex = "09422F")}</w:tc>
          </w:tr>
        </w:tbl>
    """.trimIndent()
    }

    private fun paragraphXml(
        text: String,
        bold: Boolean = false,
        center: Boolean = false,
        sizeHalfPts: Int = 22,
        colorHex: String = "15211D"
    ): String {
        val align = if (center) "center" else "right"
        val boldTag = if (bold) "<w:b/><w:bCs/>" else ""
        return """
            <w:p>
              <w:pPr>
                <w:bidi/>
                <w:jc w:val="$align"/>
                <w:spacing w:before="40" w:after="60" w:line="276" w:lineRule="auto"/>
              </w:pPr>
              <w:r>
                <w:rPr>
                  <w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial"/>
                  <w:rtl/>
                  <w:lang w:val="ar-DZ" w:bidi="ar-DZ"/>
                  $boldTag
                  <w:color w:val="$colorHex"/>
                  <w:sz w:val="$sizeHalfPts"/><w:szCs w:val="$sizeHalfPts"/>
                </w:rPr>
                <w:t xml:space="preserve">${escapeXml(text)}</w:t>
              </w:r>
            </w:p>
        """.trimIndent()
    }

    private fun wrapDocumentXml(bodyContent: String): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                    xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                    xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
                    xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                    xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
          <w:body>
            $bodyContent
            <w:sectPr>
              <w:pgSz w:w="11906" w:h="16838"/>
              <w:pgMar w:top="1000" w:right="1000" w:bottom="1000" w:left="1000" w:header="708" w:footer="708" w:gutter="0"/>
              <w:bidi/>
            </w:sectPr>
          </w:body>
        </w:document>
    """.trimIndent()

    private class DocxMediaEntry(
        val rId: String,
        val targetPath: String,
        val pngBytes: ByteArray
    )

    private class DocxMediaRegistry {
        private var nextIndex = 1
        val items = mutableListOf<DocxMediaEntry>()

        fun registerBitmap(bitmap: Bitmap, widthEmu: Long, heightEmu: Long): String {
            val idx = nextIndex++
            val rId = "rIdImg$idx"
            val targetPath = "media/img_$idx.png"
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            items.add(DocxMediaEntry(rId = rId, targetPath = targetPath, pngBytes = out.toByteArray()))
            return """
                <w:p>
                  <w:pPr><w:jc w:val="center"/><w:spacing w:before="60" w:after="60"/></w:pPr>
                  <w:r>
                    <w:drawing>
                      <wp:inline distT="0" distB="0" distL="0" distR="0">
                        <wp:extent cx="$widthEmu" cy="$heightEmu"/>
                        <wp:effectExtent l="0" t="0" r="0" b="0"/>
                        <wp:docPr id="$idx" name="Figure_$idx"/>
                        <wp:cNvGraphicFramePr><a:graphicFrameLocks xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" noChangeAspect="1"/></wp:cNvGraphicFramePr>
                        <a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                          <a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
                            <pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
                              <pic:nvPicPr>
                                <pic:cNvPr id="$idx" name="Figure_$idx.png"/>
                                <pic:cNvPicPr/>
                              </pic:nvPicPr>
                              <pic:blipFill>
                                <a:blip r:embed="$rId"/>
                                <a:stretch><a:fillRect/></a:stretch>
                              </pic:blipFill>
                              <pic:spPr>
                                <a:xfrm><a:off x="0" y="0"/><a:ext cx="$widthEmu" cy="$heightEmu"/></a:xfrm>
                                <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
                              </pic:spPr>
                            </pic:pic>
                          </a:graphicData>
                        </a:graphic>
                      </wp:inline>
                    </w:drawing>
                  </w:r>
                </w:p>
            """.trimIndent()
        }
    }

    private fun buildContentTypesXml(hasPngMedia: Boolean): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  ${if (hasPngMedia) """<Default Extension="png" ContentType="image/png"/>""" else ""}
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    private fun buildDocumentRelsXml(media: DocxMediaRegistry): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        media.items.forEach { entry ->
            append("""<Relationship Id="${entry.rId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="${entry.targetPath}"/>""")
        }
        append("""</Relationships>""")
    }

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:docDefaults>
    <w:rPrDefault>
      <w:rPr>
        <w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial"/>
        <w:rtl/>
        <w:lang w:val="ar-DZ" w:bidi="ar-DZ"/>
        <w:sz w:val="22"/>
        <w:szCs w:val="22"/>
      </w:rPr>
    </w:rPrDefault>
    <w:pPrDefault>
      <w:pPr>
        <w:bidi/>
        <w:jc w:val="right"/>
      </w:pPr>
    </w:pPrDefault>
  </w:docDefaults>
</w:styles>"""
}
