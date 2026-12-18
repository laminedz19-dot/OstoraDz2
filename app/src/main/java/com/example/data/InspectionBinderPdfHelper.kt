package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates an official, multi-section Algerian Ministry of National Education
 * Unified Inspection Binder PDF (ملف التفتيش الموحّد) with:
 * - Decorated A4 cover page with teacher identity & signature
 * - Automatic Table of Contents with accurate page numbers
 * - Running page headers & footers (صفحة X من Y)
 */
object InspectionBinderPdfHelper {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 72

    private data class BinderSection(
        val indexLabel: String,
        val title: String,
        val items: List<Pair<String, String>>
    )

    private data class TocEntry(
        val label: String,
        val title: String,
        val pageNumber: Int
    )

    fun exportAndShare(
        context: Context,
        profile: TeacherProfile?,
        notes: List<LessonNote>,
        assessments: List<AssessmentDoc>,
        logs: List<PedagogicalLog>,
        grades: List<StudentGrade>,
        timetableSlots: List<TimetableSlot>,
        attendanceRecords: List<AttendanceRecord>,
        signatureBitmap: Bitmap? = null
    ): Result<File> = runCatching {
        val font = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
        val bodyFont = ResourcesCompat.getFont(context, R.font.tajawal) ?: Typeface.DEFAULT

        val sections = buildSections(
            profile = profile,
            notes = notes,
            assessments = assessments,
            logs = logs,
            grades = grades,
            timetableSlots = timetableSlots,
            attendanceRecords = attendanceRecords
        )

        val paints = BinderPaints(font, bodyFont)

        // Two-pass layout: pass 1 computes real page numbers for Table of Contents
        val pageMap = computeSectionPages(sections, paints)
        val totalPages = pageMap.second

        val pdf = PdfDocument()
        val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val schoolName = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"

        // Page 1: Official Cover Page
        val coverPage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        drawCoverPage(
            canvas = coverPage.canvas,
            paints = paints,
            teacherName = teacherName,
            schoolName = schoolName,
            wilaya = wilaya,
            academicYear = year,
            notesCount = notes.size,
            assessmentsCount = assessments.size,
            logsCount = logs.size,
            gradesCount = grades.size,
            signatureBitmap = signatureBitmap,
            totalPages = totalPages
        )
        pdf.finishPage(coverPage)

        // Page 2: Automatic Table of Contents
        val tocPage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create())
        drawTocPage(
            canvas = tocPage.canvas,
            paints = paints,
            entries = pageMap.first,
            schoolName = schoolName,
            academicYear = year,
            totalPages = totalPages
        )
        pdf.finishPage(tocPage)

        // Pages 3..N: Binder Content Sections
        var currentPageNum = 3
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create())
        var canvas = page.canvas
        var y = 44f
        drawRunningHeaderFooter(canvas, paints, currentPageNum, totalPages, schoolName, year)

        fun nextPage() {
            pdf.finishPage(page)
            currentPageNum += 1
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create())
            canvas = page.canvas
            y = 44f
            drawRunningHeaderFooter(canvas, paints, currentPageNum, totalPages, schoolName, year)
        }

        sections.forEach { section ->
            val bannerH = 34f
            if (y + bannerH + 56f > PAGE_HEIGHT - 44f) {
                nextPage()
            }
            val bannerRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + bannerH)
            canvas.drawRoundRect(bannerRect, 6f, 6f, paints.emeraldFill)
            drawRtl(
                canvas,
                "${section.indexLabel}  ${section.title}",
                paints.bannerTitle,
                CONTENT_WIDTH - 20,
                MARGIN_X + 10f,
                y + 7f
            )
            y += bannerH + 10f

            section.items.forEach { (itemTitle, itemBody) ->
                val titleH = measureRtl(itemTitle, paints.itemHead, CONTENT_WIDTH - 18)
                val bodyH = if (itemBody.isNotBlank()) measureRtl(itemBody, paints.body, CONTENT_WIDTH - 18) else 0f
                val cardH = titleH + bodyH + 18f
                if (y + cardH > PAGE_HEIGHT - 46f) {
                    nextPage()
                }
                val cardRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + cardH)
                canvas.drawRoundRect(cardRect, 6f, 6f, paints.softBg)
                canvas.drawRoundRect(cardRect, 6f, 6f, paints.thinBorder)
                var innerY = y + 7f
                innerY += drawRtl(canvas, itemTitle, paints.itemHead, CONTENT_WIDTH - 18, MARGIN_X + 9f, innerY) + 4f
                if (itemBody.isNotBlank()) {
                    drawRtl(canvas, itemBody, paints.body, CONTENT_WIDTH - 18, MARGIN_X + 9f, innerY)
                }
                y += cardH + 8f
            }
            y += 6f
        }

        // Official visa block at the end
        if (y + 92f > PAGE_HEIGHT - 46f) {
            nextPage()
        }
        val visaY = y + 8f
        val visaRect = RectF(MARGIN_X, visaY, PAGE_WIDTH - MARGIN_X, visaY + 74f)
        canvas.drawRoundRect(visaRect, 8f, 8f, paints.softBg)
        canvas.drawRoundRect(visaRect, 8f, 8f, paints.goldBorder)
        drawRtl(
            canvas,
            "توقيع الأستاذ(ة)                    تأشيرة السيد المدير                    تأشيرة السيد مفتش المادة",
            paints.itemHead,
            CONTENT_WIDTH - 24,
            MARGIN_X + 12f,
            visaY + 12f,
            Layout.Alignment.ALIGN_CENTER
        )
        if (signatureBitmap != null) {
            val sigDest = RectF(PAGE_WIDTH - MARGIN_X - 160f, visaY + 32f, PAGE_WIDTH - MARGIN_X - 30f, visaY + 68f)
            canvas.drawBitmap(signatureBitmap, null, sigDest, null)
        }
        pdf.finishPage(page)

        val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(dir, "OstoraDz_Unified_Inspection_Binder_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة ملف التفتيش الموحّد (PDF)"))
        file
    }

    private fun computeSectionPages(
        sections: List<BinderSection>,
        paints: BinderPaints
    ): Pair<List<TocEntry>, Int> {
        var pageNum = 3
        var y = 44f
        val toc = mutableListOf<TocEntry>()

        sections.forEach { section ->
            val bannerH = 34f
            if (y + bannerH + 56f > PAGE_HEIGHT - 44f) {
                pageNum += 1
                y = 44f
            }
            toc.add(TocEntry(section.indexLabel, section.title, pageNum))
            y += bannerH + 10f
            section.items.forEach { (itemTitle, itemBody) ->
                val titleH = measureRtl(itemTitle, paints.itemHead, CONTENT_WIDTH - 18)
                val bodyH = if (itemBody.isNotBlank()) measureRtl(itemBody, paints.body, CONTENT_WIDTH - 18) else 0f
                val cardH = titleH + bodyH + 18f
                if (y + cardH > PAGE_HEIGHT - 46f) {
                    pageNum += 1
                    y = 44f
                }
                y += cardH + 8f
            }
            y += 6f
        }
        if (y + 92f > PAGE_HEIGHT - 46f) {
            pageNum += 1
        }
        return toc to pageNum
    }

    private fun buildSections(
        profile: TeacherProfile?,
        notes: List<LessonNote>,
        assessments: List<AssessmentDoc>,
        logs: List<PedagogicalLog>,
        grades: List<StudentGrade>,
        timetableSlots: List<TimetableSlot>,
        attendanceRecords: List<AttendanceRecord>
    ): List<BinderSection> {
        val totalResources = AlgerianCurriculumCatalog.allResourcesCount().coerceAtLeast(1)
        val completedCount = profile?.completedResources?.size ?: 0
        val progressPct = ((completedCount * 100) / totalResources).coerceIn(0, 100)
        val completedSet = profile?.completedResources.orEmpty().toSet()

        val progItems = mutableListOf(
            "نسبة التقدم الإجمالية في المنهاج" to "أُنجز $completedCount من أصل $totalResources مورد معرفي ($progressPct%)."
        )
        MathLevel.entries.forEach { lvl ->
            val lvlResources = AlgerianCurriculumCatalog.allResourcesForLevel(lvl)
            val lvlDone = lvlResources.count { it.key in completedSet }
            val lvlTotal = lvlResources.size.coerceAtLeast(1)
            val pct = ((lvlDone * 100) / lvlTotal).coerceIn(0, 100)
            progItems.add(lvl.arabicLabel to "الموارد المنجزة: $lvlDone / $lvlTotal ($pct%).")
        }

        val timetableItems = if (timetableSlots.isEmpty()) {
            listOf("جدول التوقيت الأسبوعي" to "لم يُسجّل أي توقيت أسبوعي بعد.")
        } else {
            SchoolDay.entries.mapNotNull { day ->
                val daySlots = timetableSlots.filter { it.dayOfWeek == day.index }.sortedBy { it.startTime }
                if (daySlots.isEmpty()) null
                else day.arabicLabel to daySlots.joinToString("\n") { slot ->
                    "• ${slot.startTime}–${slot.endTime} | القسم: ${slot.classGroup} (${slot.room.ifBlank { "القاعة —" }})"
                }
            }.ifEmpty { listOf("جدول التوقيت" to "لا توجد حصص مسجلة.") }
        }

        val logItems = if (logs.isEmpty()) {
            listOf("دفتر النصوص اليومي" to "لم تُسجّل حصص في دفتر النصوص بعد.")
        } else {
            logs.take(18).map { log ->
                "${log.sessionDate} — ${log.classGroup} (${LogActivityType.fromCode(log.activityType).arabicLabel})" to
                    buildString {
                        append("الدرس: ${log.lessonTitle}")
                        if (log.homeworkNote.isNotBlank()) append("\nالواجب: ${log.homeworkNote}")
                        if (log.observation.isNotBlank()) append("\nملاحظة: ${log.observation}")
                    }
            }
        }

        val gradeItems = if (grades.isEmpty()) {
            listOf("تحليل نتائج الأقسام" to "لا توجد علامات مرصودة في دفتر التنقيط بعد.")
        } else {
            val grouped = grades.groupBy { "${it.classGroup} — ${AcademicTerm.fromCode(it.term).arabicLabel}" }
            grouped.entries.map { (groupTitle, list) ->
                val avgs = list.map { it.computeTermAverage() }
                val avg = avgs.average()
                val pass = avgs.count { it >= 10.0 }
                val rate = (pass * 100) / avgs.size
                val struggling = list.filter { it.computeTermAverage() < 10.0 }.map { it.studentName }
                groupTitle to buildString {
                    append(String.format(Locale.US, "عدد التلاميذ: %d • المعدل العام: %.2f/20 • نسبة النجاح: %d%% (%d/%d)", list.size, avg, rate, pass, list.size))
                    if (struggling.isNotEmpty()) {
                        append("\nالتلاميذ المعنيون بالمعالجة البيداغوجية (< 10): ${struggling.take(12).joinToString("، ")}")
                    }
                }
            }
        }

        val attendanceItems = if (attendanceRecords.isEmpty()) {
            listOf("الغيابات والسلوك والمشاركة" to "لم تُسجّل سجلات غياب أو مشاركة بعد.")
        } else {
            attendanceRecords.groupBy { it.classGroup }.entries.map { (cls, list) ->
                val totalAbs = list.sumOf { it.absencesCount }
                val totalLates = list.sumOf { it.latesCount }
                val avgPart = if (list.isEmpty()) 0.0 else list.map { it.participationPoints.toDouble() }.average()
                "القسم $cls (${list.size} تلميذ)" to
                    String.format(Locale.US, "مجموع الغيابات: %d • التأخرات: %d • متوسط نقاط المشاركة: %.1f/20", totalAbs, totalLates, avgPart)
            }
        }

        val noteItems = if (notes.isEmpty()) {
            listOf("المذكرات البيداغوجية" to "لم يتم إنشاء مذكرات بيداغوجية بعد.")
        } else {
            notes.take(25).mapIndexed { idx, note ->
                val num = note.noteNumber.ifBlank { "${idx + 1}" }
                "المذكرة رقم $num — ${note.resourceTitle} (${MathLevel.fromCode(note.level).shortLabel})" to
                    buildString {
                        append("الميدان: ${note.domain} • المقطع: ${note.sequenceTitle} • المدة: ${note.durationMinutes} د")
                        if (note.targetCompetency.isNotBlank()) append("\nالكفاءة المستهدفة: ${note.targetCompetency.take(220)}")
                        if (note.expectedDifficulties.isNotBlank()) append("\nالصعوبات المتوقعة: ${note.expectedDifficulties.take(180)}")
                    }
            }
        }

        val assessItems = if (assessments.isEmpty()) {
            listOf("الفروض والاختبارات وسلاسل الدعم" to "لم يتم حفظ فروض أو اختبارات بعد.")
        } else {
            assessments.take(20).mapIndexed { idx, doc ->
                "${idx + 1}. ${doc.title} (${AssessmentType.fromCode(doc.docType).arabicLabel})" to
                    "المستوى: ${MathLevel.fromCode(doc.level).shortLabel} • ${AcademicTerm.fromCode(doc.term).arabicLabel} • ${doc.totalPoints} نقطة • ${doc.exercises.size} تمارين"
            }
        }

        val checklistSet = profile?.tenureChecklist.orEmpty().toSet()
        val checklistItems = AlgerianCurriculumCatalog.tenureChecklistItems.map { item ->
            val mark = if (item.key in checklistSet) "☑ جاهز وموثّق" else "☐ قيد الإنجاز"
            "${item.title} — $mark" to item.subtitle
        }

        return listOf(
            BinderSection("01", "التدرج السنوي ونسبة إنجاز المنهاج", progItems),
            BinderSection("02", "جدول التوقيت الأسبوعي", timetableItems),
            BinderSection("03", "ملخص دفتر النصوص (الكراس اليومي)", logItems),
            BinderSection("04", "تحليل النتائج وقوائم المعالجة البيداغوجية", gradeItems),
            BinderSection("05", "سجل المواظبة والمشاركة", attendanceItems),
            BinderSection("06", "فهرس وموجز المذكرات البيداغوجية (${notes.size})", noteItems),
            BinderSection("07", "فهرس الفروض والاختبارات وسلاسل الدعم (${assessments.size})", assessItems),
            BinderSection("08", "قائمة التحقق لملف التفتيش والترسيم", checklistItems)
        )
    }

    private fun drawCoverPage(
        canvas: Canvas,
        paints: BinderPaints,
        teacherName: String,
        schoolName: String,
        wilaya: String,
        academicYear: String,
        notesCount: Int,
        assessmentsCount: Int,
        logsCount: Int,
        gradesCount: Int,
        signatureBitmap: Bitmap?,
        totalPages: Int
    ) {
        // Outer formal double frame
        canvas.drawRoundRect(RectF(24f, 24f, PAGE_WIDTH - 24f, PAGE_HEIGHT - 24f), 14f, 14f, paints.emeraldBorderThick)
        canvas.drawRoundRect(RectF(32f, 32f, PAGE_WIDTH - 32f, PAGE_HEIGHT - 32f), 10f, 10f, paints.goldBorder)

        var y = 66f
        y += drawRtl(
            canvas,
            "الجمهورية الجزائرية الديمقراطية الشعبية\nوزارة التربية الوطنية",
            paints.coverMinistry,
            CONTENT_WIDTH - 20,
            MARGIN_X + 10f,
            y,
            Layout.Alignment.ALIGN_CENTER
        ) + 18f

        drawRtl(
            canvas,
            "مديرية التربية لولاية: $wilaya\nالمؤسسة: $schoolName",
            paints.itemHead,
            CONTENT_WIDTH - 20,
            MARGIN_X + 10f,
            y,
            Layout.Alignment.ALIGN_CENTER
        )
        y += 66f

        val heroRect = RectF(48f, y, PAGE_WIDTH - 48f, y + 128f)
        canvas.drawRoundRect(heroRect, 14f, 14f, paints.emeraldFill)
        drawRtl(
            canvas,
            "ملف التفتيش والحقيبة البيداغوجية الموحّدة\nفي مادة الرياضيات",
            paints.coverTitle,
            (heroRect.width() - 28f).toInt(),
            heroRect.left + 14f,
            y + 26f,
            Layout.Alignment.ALIGN_CENTER
        )
        drawRtl(
            canvas,
            "التعليم المتوسط — منهاج الجيل الثاني",
            paints.coverSubtitle,
            (heroRect.width() - 28f).toInt(),
            heroRect.left + 14f,
            y + 84f,
            Layout.Alignment.ALIGN_CENTER
        )
        y += 168f

        val infoRect = RectF(58f, y, PAGE_WIDTH - 58f, y + 116f)
        canvas.drawRoundRect(infoRect, 10f, 10f, paints.softBg)
        canvas.drawRoundRect(infoRect, 10f, 10f, paints.thinBorder)
        drawRtl(
            canvas,
            "إعداد الأستاذ(ة): $teacherName\nالسنة الدراسية: $academicYear\nتاريخ التصدير: ${SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date())}",
            paints.coverMeta,
            (infoRect.width() - 28f).toInt(),
            infoRect.left + 14f,
            y + 18f,
            Layout.Alignment.ALIGN_CENTER
        )
        y += 146f

        // Quick 4-box stats
        val statLabels = listOf(
            "$notesCount" to "مذكرة بيداغوجية",
            "$assessmentsCount" to "فرض واختبار",
            "$logsCount" to "حصة بدفتر النصوص",
            "$gradesCount" to "تلميذ منقّط"
        )
        val gap = 10f
        val boxW = (PAGE_WIDTH - 96f - gap * 3) / 4f
        statLabels.forEachIndexed { i, (num, lbl) ->
            val left = PAGE_WIDTH - 48f - boxW * (i + 1) - gap * i
            val r = RectF(left, y, left + boxW, y + 66f)
            canvas.drawRoundRect(r, 8f, 8f, paints.softBg)
            canvas.drawRoundRect(r, 8f, 8f, paints.goldBorder)
            drawRtl(canvas, num, paints.statNum, (boxW - 8).toInt(), left + 4f, y + 10f, Layout.Alignment.ALIGN_CENTER)
            drawRtl(canvas, lbl, paints.smallMuted, (boxW - 8).toInt(), left + 4f, y + 38f, Layout.Alignment.ALIGN_CENTER)
        }
        y += 98f

        if (signatureBitmap != null) {
            drawRtl(
                canvas,
                "إمضاء الأستاذ(ة):",
                paints.itemHead,
                CONTENT_WIDTH,
                MARGIN_X,
                y,
                Layout.Alignment.ALIGN_CENTER
            )
            val sigDest = RectF((PAGE_WIDTH - 150f) / 2f, y + 24f, (PAGE_WIDTH + 150f) / 2f, y + 72f)
            canvas.drawBitmap(signatureBitmap, null, sigDest, null)
        }

        drawRtl(
            canvas,
            "صفحة 1 من $totalPages",
            paints.smallMuted,
            CONTENT_WIDTH,
            MARGIN_X,
            PAGE_HEIGHT - 54f,
            Layout.Alignment.ALIGN_CENTER
        )
    }

    private fun drawTocPage(
        canvas: Canvas,
        paints: BinderPaints,
        entries: List<TocEntry>,
        schoolName: String,
        academicYear: String,
        totalPages: Int
    ) {
        drawRunningHeaderFooter(canvas, paints, 2, totalPages, schoolName, academicYear)
        var y = 62f
        val bannerRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 42f)
        canvas.drawRoundRect(bannerRect, 8f, 8f, paints.emeraldFill)
        drawRtl(
            canvas,
            "فهرس المحتويات",
            paints.coverSubtitle,
            CONTENT_WIDTH - 24,
            MARGIN_X + 12f,
            y + 9f,
            Layout.Alignment.ALIGN_CENTER
        )
        y += 62f

        entries.forEach { entry ->
            val rowRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 38f)
            canvas.drawRoundRect(rowRect, 6f, 6f, paints.softBg)
            canvas.drawRoundRect(rowRect, 6f, 6f, paints.thinBorder)
            drawRtl(
                canvas,
                "${entry.label}  —  ${entry.title}",
                paints.itemHead,
                CONTENT_WIDTH - 100,
                MARGIN_X + 86f,
                y + 9f
            )
            drawRtl(
                canvas,
                "صفحة ${entry.pageNumber}",
                paints.pageBadge,
                72,
                MARGIN_X + 10f,
                y + 10f,
                Layout.Alignment.ALIGN_CENTER
            )
            y += 48f
        }
    }

    private fun drawRunningHeaderFooter(
        canvas: Canvas,
        paints: BinderPaints,
        pageNum: Int,
        totalPages: Int,
        schoolName: String,
        academicYear: String
    ) {
        drawRtl(
            canvas,
            "ملف التفتيش الموحّد • $schoolName • $academicYear",
            paints.smallMuted,
            CONTENT_WIDTH,
            MARGIN_X,
            16f,
            Layout.Alignment.ALIGN_CENTER
        )
        canvas.drawLine(MARGIN_X, 34f, PAGE_WIDTH - MARGIN_X, 34f, paints.thinBorder)
        canvas.drawLine(MARGIN_X, PAGE_HEIGHT - 36f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 36f, paints.thinBorder)
        drawRtl(
            canvas,
            "صفحة $pageNum من $totalPages",
            paints.smallMuted,
            CONTENT_WIDTH,
            MARGIN_X,
            PAGE_HEIGHT - 30f,
            Layout.Alignment.ALIGN_CENTER
        )
    }

    private fun measureRtl(text: String, paint: TextPaint, width: Int): Float {
        if (text.isEmpty()) return 0f
        val formatted = MathTypesettingHelper.formatForDocument(text)
        return StaticLayout.Builder.obtain(formatted, 0, formatted.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(2.5f, 1.15f)
            .build()
            .height
            .toFloat()
    }

    private fun drawRtl(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        width: Int,
        xLeft: Float,
        topY: Float,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        if (text.isEmpty()) return 0f
        val formatted = MathTypesettingHelper.formatForDocument(text)
        val layout = StaticLayout.Builder.obtain(formatted, 0, formatted.length, paint, width.coerceAtLeast(1))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(2.5f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(xLeft, topY)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private class BinderPaints(font: Typeface, bodyFont: Typeface) {
        val coverMinistry = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            textSize = 14f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val coverTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val coverSubtitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5DF9E")
            textSize = 13.5f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val coverMeta = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A2621")
            textSize = 12.5f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val bannerTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val itemHead = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            textSize = 10.5f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#24302C")
            textSize = 9.8f
            typeface = bodyFont
        }
        val pageBadge = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B68514")
            textSize = 10f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val statNum = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0E5A41")
            textSize = 17f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val smallMuted = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5F6F69")
            textSize = 8.8f
            typeface = bodyFont
        }
        val emeraldFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0E5A41") }
        val softBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F3F8F5") }
        val thinBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B7CEC4")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val goldBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B68514")
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
        }
        val emeraldBorderThick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
        }
    }
}
