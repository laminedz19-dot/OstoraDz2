package com.example.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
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
object WordDocxExportHelper {

    private const val DOCX_MIME =
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

    fun exportAndShareLessonNoteDocx(
        context: Context,
        note: LessonNote,
        profile: TeacherProfile?
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"
        val levelLabel = MathLevel.fromCode(note.level).arabicLabel
        val termLabel = AcademicTerm.fromCode(note.term).arabicLabel
        val styleLabel = NoteTemplateStyle.fromCode(note.templateStyle).arabicLabel

        val bodyXml = buildString {
            append(ministryHeaderXml())
            append(
                infoTableXml(
                    listOf(
                        "مديرية التربية لولاية: $wilaya" to "المؤسسة: $school",
                        "الأستاذ(ة): $teacher" to "السنة الدراسية: $year",
                        "المستوى: $levelLabel  •  $termLabel" to "الميدان: ${note.domain}",
                        "المقطع: ${note.sequenceTitle}" to "المدة: ${note.durationMinutes} دقيقة ($styleLabel)"
                    )
                )
            )
            append(titleBannerXml("مذكرة بيداغوجية: ${note.resourceTitle}"))
            append(sectionBlockXml("الكفاءة المستهدفة", sanitizeForWord(note.targetCompetency)))
            append(
                stageTableXml(
                    listOf(
                        Triple("1) التهيئة ووضعية الانطلاق", "10 د", sanitizeForWord(note.warmUpStage)),
                        Triple("2) الوضعية التعلمية والبناء", "20 د", sanitizeForWord(note.discoveryStage)),
                        Triple("3) الحوصلة / المعرفة", "15 د", sanitizeForWord(note.summaryStage)),
                        Triple("4) استثمار وتطبيق", "15 د", sanitizeForWord(note.applicationStage))
                    )
                )
            )
            if (note.pedagogicalNotes.isNotBlank()) {
                append(sectionBlockXml("ملاحظات وتوجيهات بيداغوجية", sanitizeForWord(note.pedagogicalNotes)))
            }
            append(signatureTableXml(teacher))
        }

        val fileName = "OstoraDz_Note_${note.level}_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
        shareDocx(context, file, "مشاركة المذكرة البيداغوجية (Word)")
        file
    }

    fun exportAndShareAssessmentDocx(
        context: Context,
        doc: AssessmentDoc,
        profile: TeacherProfile?,
        includeSolutions: Boolean
    ): Result<File> = runCatching {
        val teacher = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val school = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"
        val levelLabel = MathLevel.fromCode(doc.level).arabicLabel
        val termLabel = AcademicTerm.fromCode(doc.term).arabicLabel
        val typeLabel = AssessmentType.fromCode(doc.docType).arabicLabel
        val copyTag = if (includeSolutions) "مع التصحيح النموذجي وسلم التنقيط" else "نسخة التلميذ"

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
                append(sectionBlockXml(exHeading, sanitizeForWord(ex.statement)))
                if (includeSolutions && ex.solution.isNotBlank()) {
                    append(solutionBoxXml("التصحيح النموذجي:", sanitizeForWord(ex.solution)))
                }
            }

            append(paragraphXml("بالتوفيق والنجاح لجميع التلاميذ — إعداد الأستاذ(ة): $teacher", bold = true, center = true, colorHex = "0E5A41"))
        }

        val suffix = if (includeSolutions) "Solution" else "Student"
        val fileName = "OstoraDz_${doc.docType}_${doc.level}_${suffix}_${timestampSlug()}.docx"
        val file = writeDocxFile(context, fileName, bodyXml)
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

    private fun customTableXml(
        headers: List<Pair<String, Int>>,
        rows: List<List<String>>
    ): String = buildString {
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

    private fun writeDocxFile(context: Context, fileName: String, bodyXml: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, fileName)

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            addZipEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            addZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            addZipEntry(zip, "word/_rels/document.xml.rels", DOCUMENT_RELS_XML)
            addZipEntry(zip, "word/styles.xml", STYLES_XML)
            addZipEntry(zip, "word/document.xml", wrapDocumentXml(bodyXml))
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

    private fun escapeXml(text: String): String = text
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

    private fun signatureTableXml(teacher: String): String = """
        <w:p><w:pPr><w:spacing w:before="140" w:after="60"/></w:pPr></w:p>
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
          <w:tr>
            <w:tc><w:tcPr><w:tcW w:w="3166" w:type="dxa"/></w:tcPr>${paragraphXml("إعداد وإمضاء الأستاذ(ة):\n$teacher", bold = true, center = true, sizeHalfPts = 19, colorHex = "09422F")}</w:tc>
            <w:tc><w:tcPr><w:tcW w:w="3167" w:type="dxa"/></w:tcPr>${paragraphXml("ختم وتأشيرة المدير(ة):", bold = true, center = true, sizeHalfPts = 19, colorHex = "09422F")}</w:tc>
            <w:tc><w:tcPr><w:tcW w:w="3167" w:type="dxa"/></w:tcPr>${paragraphXml("ملاحظة وتأشيرة المفتش(ة):", bold = true, center = true, sizeHalfPts = 19, colorHex = "09422F")}</w:tc>
          </w:tr>
        </w:tbl>
    """.trimIndent()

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
        <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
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

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    private const val DOCUMENT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:docDefaults>
    <w:rPrDefault>
      <w:rPr>
        <w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial"/>
        <w:rtl/>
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
