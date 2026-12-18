package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfExportHelper {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - 72)

    private fun buildRtlStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        lineSpacingMult: Float = 1.18f
    ): StaticLayout {
        val formatted = MathTypesettingHelper.formatForDocument(text)
        return StaticLayout.Builder.obtain(formatted, 0, formatted.length, paint, width.coerceAtLeast(1))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(3f, lineSpacingMult)
            .build()
    }

    private fun drawRtlTextBlock(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        width: Int,
        xLeft: Float,
        topY: Float,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        lineSpacingMult: Float = 1.18f
    ): Float {
        if (text.isEmpty()) return 0f
        val layout = buildRtlStaticLayout(text, paint, width, align, lineSpacingMult)
        canvas.save()
        canvas.translate(xLeft, topY)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    fun exportAndShareLessonNote(
        context: Context,
        note: LessonNote,
        profile: TeacherProfile?,
        singlePageA4: Boolean = false,
        signatureBitmap: Bitmap? = null,
        printDirectly: Boolean = false
    ): Result<File> = runCatching {
        val pdf = PdfDocument()
        val font = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
        val bodyFont = ResourcesCompat.getFont(context, R.font.tajawal) ?: Typeface.DEFAULT

        val scaleBody = if (singlePageA4) 9.0f else 10.5f
        val scaleHeader = if (singlePageA4) 9.5f else 10.5f
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (singlePageA4) 12f else 13.5f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val ministryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            textSize = if (singlePageA4) 10.5f else 12f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            textSize = scaleHeader
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val tableHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = scaleHeader
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val stageTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            textSize = scaleHeader
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val stageDurationPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B87B14")
            textSize = if (singlePageA4) 9f else 10f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D2724")
            textSize = scaleBody
            typeface = bodyFont
        }
        val emeraldFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            style = Paint.Style.FILL
        }
        val tableHeadFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0E5A41")
            style = Paint.Style.FILL
        }
        val softBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3F7F5")
            style = Paint.Style.FILL
        }
        val stageSideBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EEF6F2")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0E5A41")
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }

        val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val wilaya = profile?.wilaya?.ifBlank { "—" } ?: "—"
        val schoolName = profile?.schoolName?.ifBlank { "—" } ?: "—"
        val academicYear = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"
        val levelLabel = MathLevel.fromCode(note.level).arabicLabel
        val termLabel = AcademicTerm.fromCode(note.term).arabicLabel
        val styleLabel = NoteTemplateStyle.fromCode(note.templateStyle).arabicLabel

        val noteTitleBanner = "المذكرة رقم ${note.noteNumber.ifBlank { "......" }} في مادة الرياضيات"

        var pageNumber = 1
        var page: PdfDocument.Page? = null
        val singlePicture: Picture? = if (singlePageA4) Picture() else null
        var canvas: Canvas = if (singlePageA4) {
            singlePicture!!.beginRecording(PAGE_WIDTH, 2800)
        } else {
            val p = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            page = p
            p.canvas
        }
        var y = if (singlePageA4) 14f else 30f

        fun finishCurrentAndStartNewPage() {
            if (singlePageA4) return
            pdf.finishPage(page!!)
            pageNumber += 1
            val nextPage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            page = nextPage
            canvas = nextPage.canvas
            y = 30f
        }

        fun ensureSpace(neededHeight: Float): Boolean {
            if (singlePageA4) return false
            if (y + neededHeight > PAGE_HEIGHT - 44f) {
                finishCurrentAndStartNewPage()
                return true
            }
            return false
        }

        // 1. Official Algerian Ministry Header
        y += drawRtlTextBlock(
            canvas,
            "الجمهورية الجزائرية الديمقراطية الشعبية\nوزارة التربية الوطنية",
            ministryPaint,
            CONTENT_WIDTH,
            MARGIN_X,
            y,
            Layout.Alignment.ALIGN_CENTER
        ) + 6f

        // 2. Lesson Note Number Banner
        val bannerText = noteTitleBanner
        val bannerH = measureTextHeight(bannerText, titlePaint, CONTENT_WIDTH - 16) + 12f
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + bannerH, 6f, 6f, emeraldFillPaint)
        drawRtlTextBlock(canvas, bannerText, titlePaint, CONTENT_WIDTH - 16, MARGIN_X + 8f, y + 6f, Layout.Alignment.ALIGN_CENTER)
        y += bannerH + 8f

        // 3. Official 2-Column RTL Metadata Table (Right column first, Left column second)
        val halfW = CONTENT_WIDTH / 2f
        val leftColX = MARGIN_X
        val rightColX = MARGIN_X + halfW
        val cellPad = 8f
        val colTextW = (halfW - cellPad * 2).toInt()

        val metaRows = listOf(
            "مديرية التربية: $wilaya" to "المؤسسة: $schoolName",
            "الأستاذ(ة): $teacherName" to "السنة الدراسية: $academicYear",
            "الميدان: ${note.domain}" to "المستوى: $levelLabel  •  $termLabel",
            "المقطع التعليمي: ${note.sequenceTitle}" to "المدة: ${note.durationMinutes} د  •  $styleLabel"
        )
        metaRows.forEach { (rightText, leftText) ->
            val rH = measureTextHeight(rightText, bodyPaint, colTextW)
            val lH = measureTextHeight(leftText, bodyPaint, colTextW)
            val rowH = maxOf(rH, lH) + 10f
            ensureSpace(rowH + 4f)
            canvas.drawRect(rightColX, y, PAGE_WIDTH - MARGIN_X, y + rowH, softBgPaint)
            canvas.drawRect(leftColX, y, rightColX, y + rowH, softBgPaint)
            canvas.drawRect(rightColX, y, PAGE_WIDTH - MARGIN_X, y + rowH, borderPaint)
            canvas.drawRect(leftColX, y, rightColX, y + rowH, borderPaint)
            drawRtlTextBlock(canvas, rightText, bodyPaint, colTextW, rightColX + cellPad, y + 5f)
            drawRtlTextBlock(canvas, leftText, bodyPaint, colTextW, leftColX + cellPad, y + 5f)
            y += rowH
        }

        // Full-width Resource Title row
        val resourceRowText = "المورد المعرفي: ${note.resourceTitle}"
        val resourceRowH = measureTextHeight(resourceRowText, headerPaint, CONTENT_WIDTH - 16) + 12f
        ensureSpace(resourceRowH + 4f)
        canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + resourceRowH, stageSideBgPaint)
        canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + resourceRowH, borderPaint)
        drawRtlTextBlock(canvas, resourceRowText, headerPaint, CONTENT_WIDTH - 16, MARGIN_X + 8f, y + 6f)
        y += resourceRowH

        // Full-width Target Competency row
        if (note.targetCompetency.isNotBlank()) {
            val compText = "الكفاءة المستهدفة: ${note.targetCompetency}"
            val compH = measureTextHeight(compText, bodyPaint, CONTENT_WIDTH - 16) + 12f
            ensureSpace(compH + 6f)
            canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + compH, softBgPaint)
            canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + compH, borderPaint)
            drawRtlTextBlock(canvas, compText, bodyPaint, CONTENT_WIDTH - 16, MARGIN_X + 8f, y + 6f)
            y += compH
        }

        // Expected Difficulties (Right) & Teaching Tools (Left - يسار الصعوبات المتوقعة) directly under الكفاءة المستهدفة
        val resolvedTools = note.resolvedTeachingTools()
        if (note.expectedDifficulties.isNotBlank() || resolvedTools.isNotBlank()) {
            val toolsColW = 185f
            val diffColW = CONTENT_WIDTH - toolsColW
            val toolsColX = MARGIN_X
            val diffColX = toolsColX + toolsColW

            val diffTitle = "الصعوبات المتوقعة (من المنهاج والدليل والوثيقة المرافقة):"
            val toolsTitle = "الوسائل:"
            val diffBody = note.expectedDifficulties.ifBlank { "—" }
            val toolsBody = resolvedTools.ifBlank { "—" }

            val diffTitleH = measureTextHeight(diffTitle, headerPaint, (diffColW - 14f).toInt())
            val toolsTitleH = measureTextHeight(toolsTitle, headerPaint, (toolsColW - 14f).toInt())
            val rowHeadH = maxOf(diffTitleH, toolsTitleH) + 8f

            val diffBodyH = measureTextHeight(diffBody, bodyPaint, (diffColW - 14f).toInt())
            val toolsBodyH = measureTextHeight(toolsBody, bodyPaint, (toolsColW - 14f).toInt())
            val rowBodyH = maxOf(diffBodyH, toolsBodyH) + 12f
            val totalBoxH = rowHeadH + rowBodyH

            ensureSpace(totalBoxH + 6f)
            // Header cells
            canvas.drawRect(diffColX, y, PAGE_WIDTH - MARGIN_X, y + rowHeadH, stageSideBgPaint)
            canvas.drawRect(toolsColX, y, diffColX, y + rowHeadH, stageSideBgPaint)
            canvas.drawRect(diffColX, y, PAGE_WIDTH - MARGIN_X, y + rowHeadH, borderPaint)
            canvas.drawRect(toolsColX, y, diffColX, y + rowHeadH, borderPaint)
            drawRtlTextBlock(canvas, diffTitle, headerPaint, (diffColW - 14f).toInt(), diffColX + 7f, y + 4f)
            drawRtlTextBlock(canvas, toolsTitle, headerPaint, (toolsColW - 14f).toInt(), toolsColX + 7f, y + 4f, Layout.Alignment.ALIGN_CENTER)
            y += rowHeadH

            // Body cells
            canvas.drawRect(diffColX, y, PAGE_WIDTH - MARGIN_X, y + rowBodyH, softBgPaint)
            canvas.drawRect(toolsColX, y, diffColX, y + rowBodyH, softBgPaint)
            canvas.drawRect(diffColX, y, PAGE_WIDTH - MARGIN_X, y + rowBodyH, borderPaint)
            canvas.drawRect(toolsColX, y, diffColX, y + rowBodyH, borderPaint)
            drawRtlTextBlock(canvas, diffBody, bodyPaint, (diffColW - 14f).toInt(), diffColX + 7f, y + 6f)
            drawRtlTextBlock(canvas, toolsBody, bodyPaint, (toolsColW - 14f).toInt(), toolsColX + 7f, y + 6f)
            y += rowBodyH
        }
        y += 10f

        // 4. 3-Column RTL Pedagogical Grid:
        // Leftmost: التقويم (evalColW = 148f)
        // Middle: سير الدرس (activityColW = 285f)
        // Rightmost: المراحل والمدة (stageColW = 90f)
        val evalColW = 148f
        val stageColW = 90f
        val activityColW = CONTENT_WIDTH - evalColW - stageColW
        val evalColX = MARGIN_X
        val activityColX = evalColX + evalColW
        val stageColX = activityColX + activityColW

        fun drawMinisterialTableHeader() {
            val headH = 24f
            canvas.drawRect(stageColX, y, PAGE_WIDTH - MARGIN_X, y + headH, tableHeadFillPaint)
            canvas.drawRect(activityColX, y, stageColX, y + headH, tableHeadFillPaint)
            canvas.drawRect(evalColX, y, activityColX, y + headH, tableHeadFillPaint)
            canvas.drawRect(stageColX, y, PAGE_WIDTH - MARGIN_X, y + headH, borderPaint)
            canvas.drawRect(activityColX, y, stageColX, y + headH, borderPaint)
            canvas.drawRect(evalColX, y, activityColX, y + headH, borderPaint)
            drawRtlTextBlock(canvas, "المراحل والمدة", tableHeaderPaint, (stageColW - 10).toInt(), stageColX + 5f, y + 5f, Layout.Alignment.ALIGN_CENTER)
            drawRtlTextBlock(canvas, "سير الدرس", tableHeaderPaint, (activityColW - 14).toInt(), activityColX + 7f, y + 5f, Layout.Alignment.ALIGN_CENTER)
            drawRtlTextBlock(canvas, "التقويم", tableHeaderPaint, (evalColW - 12).toInt(), evalColX + 6f, y + 5f, Layout.Alignment.ALIGN_CENTER)
            y += headH
        }

        ensureSpace(70f)
        drawMinisterialTableHeader()

        data class PdfStageEntry(
            val title: String,
            val durationTag: String,
            val content: String,
            val evalQuestions: String
        )

        val durations = note.ministerialStageDurationsMinutes()
        val stages = listOf(
            PdfStageEntry("1) التهيئة ووضعية الانطلاق", "${durations[0]} د", note.warmUpStage, note.resolvedWarmUpEval()),
            PdfStageEntry("2) الوضعية التعلمية والبناء", "${durations[1]} د", note.discoveryStage, note.resolvedDiscoveryEval()),
            PdfStageEntry("3) الحوصلة وإرساء المورد", "${durations[2]} د", note.summaryStage, note.resolvedSummaryEval()),
            PdfStageEntry("4) الاستثمار والتقويم", "${durations[3]} د", note.applicationStage, note.resolvedApplicationEval())
        ).filter { it.content.isNotBlank() || it.evalQuestions.isNotBlank() }

        val stageTextW = (activityColW - 14f).toInt()
        val stageLabelW = (stageColW - 10f).toInt()
        val evalTextW = (evalColW - 14f).toInt()

        stages.forEach { entry ->
            val stageTitle = entry.title
            val durationTag = entry.durationTag
            val rawContent = entry.content
            val evalDisplay = entry.evalQuestions.trim().ifBlank { "—" }

            val figures = GeometryFigureParser.extractFigures(rawContent)
            val cleanContent = GeometryFigureParser.stripFigureTokens(rawContent)
            val labelH = measureTextHeight(stageTitle, stageTitlePaint, stageLabelW) +
                measureTextHeight(durationTag, stageDurationPaint, stageLabelW) + 18f

            val paragraphs = cleanContent.split("\n").filter { it.isNotBlank() }
            val contentH = if (cleanContent.isNotBlank()) measureTextHeight(cleanContent, bodyPaint, stageTextW) + 14f else 0f
            val evalH = measureTextHeight(evalDisplay, bodyPaint, evalTextW) + 14f
            val figTotalH = figures.size * 144f
            val totalRowH = maxOf(labelH, contentH + figTotalH + 10f, evalH)

            if (totalRowH <= PAGE_HEIGHT - 44f - 32f) {
                if (ensureSpace(totalRowH)) {
                    drawMinisterialTableHeader()
                }
                canvas.drawRect(stageColX, y, PAGE_WIDTH - MARGIN_X, y + totalRowH, stageSideBgPaint)
                canvas.drawRect(stageColX, y, PAGE_WIDTH - MARGIN_X, y + totalRowH, borderPaint)
                canvas.drawRect(activityColX, y, stageColX, y + totalRowH, borderPaint)
                canvas.drawRect(evalColX, y, activityColX, y + totalRowH, borderPaint)

                val lH = drawRtlTextBlock(canvas, stageTitle, stageTitlePaint, stageLabelW, stageColX + 5f, y + 7f, Layout.Alignment.ALIGN_CENTER)
                drawRtlTextBlock(canvas, durationTag, stageDurationPaint, stageLabelW, stageColX + 5f, y + lH + 11f, Layout.Alignment.ALIGN_CENTER)

                var innerY = y + 7f
                if (cleanContent.isNotBlank()) {
                    innerY += drawRtlTextBlock(canvas, cleanContent, bodyPaint, stageTextW, activityColX + 7f, innerY) + 6f
                }
                figures.forEach { fig ->
                    GeometryFigureRenderer.draw(
                        canvas = canvas,
                        spec = fig,
                        left = activityColX + 18f,
                        top = innerY,
                        width = activityColW - 36f,
                        height = 132f
                    )
                    innerY += 140f
                }
                drawRtlTextBlock(canvas, evalDisplay, bodyPaint, evalTextW, evalColX + 7f, y + 7f)
                y += totalRowH
            } else {
                // Multi-page stage pagination when a stage is unusually long
                if (ensureSpace(64f)) {
                    drawMinisterialTableHeader()
                }
                var stageFirstSegment = true
                var segStartY = y
                var segBottomY = y + 6f

                fun closeSegment() {
                    val minFirstSeg = if (stageFirstSegment) maxOf(segStartY + labelH, segStartY + evalH) else segStartY + 24f
                    val finalBottom = maxOf(segBottomY + 6f, minFirstSeg)
                    canvas.drawRect(stageColX, segStartY, PAGE_WIDTH - MARGIN_X, finalBottom, stageSideBgPaint)
                    canvas.drawRect(stageColX, segStartY, PAGE_WIDTH - MARGIN_X, finalBottom, borderPaint)
                    canvas.drawRect(activityColX, segStartY, stageColX, finalBottom, borderPaint)
                    canvas.drawRect(evalColX, segStartY, activityColX, finalBottom, borderPaint)
                    val titleForSeg = if (stageFirstSegment) stageTitle else "$stageTitle (تابع)"
                    val lH = drawRtlTextBlock(canvas, titleForSeg, stageTitlePaint, stageLabelW, stageColX + 5f, segStartY + 7f, Layout.Alignment.ALIGN_CENTER)
                    if (stageFirstSegment) {
                        drawRtlTextBlock(canvas, durationTag, stageDurationPaint, stageLabelW, stageColX + 5f, segStartY + lH + 11f, Layout.Alignment.ALIGN_CENTER)
                        drawRtlTextBlock(canvas, evalDisplay, bodyPaint, evalTextW, evalColX + 7f, segStartY + 7f)
                    }
                    y = finalBottom
                    stageFirstSegment = false
                }

                paragraphs.forEach { para ->
                    val pH = measureTextHeight(para, bodyPaint, stageTextW) + 4f
                    if (segBottomY + pH > PAGE_HEIGHT - 48f) {
                        closeSegment()
                        finishCurrentAndStartNewPage()
                        drawMinisterialTableHeader()
                        segStartY = y
                        segBottomY = y + 6f
                    }
                    segBottomY += drawRtlTextBlock(canvas, para, bodyPaint, stageTextW, activityColX + 7f, segBottomY) + 4f
                }
                figures.forEach { fig ->
                    if (segBottomY + 144f > PAGE_HEIGHT - 48f) {
                        closeSegment()
                        finishCurrentAndStartNewPage()
                        drawMinisterialTableHeader()
                        segStartY = y
                        segBottomY = y + 6f
                    }
                    GeometryFigureRenderer.draw(
                        canvas = canvas,
                        spec = fig,
                        left = activityColX + 18f,
                        top = segBottomY,
                        width = activityColW - 36f,
                        height = 132f
                    )
                    segBottomY += 140f
                }
                closeSegment()
            }
        }

        // 5. Pedagogical Notes / Prerequisites Box
        val remainingNotes = note.resolvedPedagogicalNotesWithoutTools()
        if (remainingNotes.isNotBlank()) {
            y += 10f
            val notesTitle = "المكتسبات القبلية والتوجيهات البيداغوجية:"
            val notesTitleH = measureTextHeight(notesTitle, headerPaint, CONTENT_WIDTH - 16)
            val notesBodyH = measureTextHeight(remainingNotes, bodyPaint, CONTENT_WIDTH - 16)
            val notesBoxH = notesTitleH + notesBodyH + 18f
            ensureSpace(notesBoxH + 8f)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + notesBoxH, 6f, 6f, softBgPaint)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + notesBoxH, 6f, 6f, borderPaint)
            drawRtlTextBlock(canvas, notesTitle, headerPaint, CONTENT_WIDTH - 16, MARGIN_X + 8f, y + 6f)
            drawRtlTextBlock(canvas, remainingNotes, bodyPaint, CONTENT_WIDTH - 16, MARGIN_X + 8f, y + 8f + notesTitleH)
            y += notesBoxH + 10f
        } else {
            y += 10f
        }

        // 6. 3-Column RTL Visa / Signature Strip (Right: Teacher, Center: Director, Left: Inspector)
        val col3W = CONTENT_WIDTH / 3f
        val visaBoxH = if (signatureBitmap != null) 64f else 44f
        ensureSpace(visaBoxH + 12f)
        val visaLabels = listOf(
            "إعداد وإمضاء الأستاذ(ة):\n$teacherName", // Rightmost
            "ختم وتأشيرة المدير(ة):",              // Center
            "ملاحظة وتأشيرة المفتش(ة):"           // Leftmost
        )
        // Index 0 on the right, index 1 in the center, index 2 on the left
        visaLabels.forEachIndexed { idx, label ->
            val boxRight = PAGE_WIDTH - MARGIN_X - (idx * col3W)
            val boxLeft = boxRight - col3W
            canvas.drawRect(boxLeft, y, boxRight, y + visaBoxH, softBgPaint)
            canvas.drawRect(boxLeft, y, boxRight, y + visaBoxH, borderPaint)
            val txtH = drawRtlTextBlock(canvas, label, headerPaint, (col3W - 12f).toInt(), boxLeft + 6f, y + 5f, Layout.Alignment.ALIGN_CENTER)
            if (idx == 0 && signatureBitmap != null) {
                val sigTop = y + txtH + 6f
                val sigAvailH = (visaBoxH - txtH - 9f).coerceAtLeast(14f)
                val sigW = (sigAvailH * (signatureBitmap.width.toFloat() / signatureBitmap.height.coerceAtLeast(1))).coerceAtMost(col3W - 22f)
                val sigLeft = boxLeft + (col3W - sigW) / 2f
                canvas.drawBitmap(signatureBitmap, null, RectF(sigLeft, sigTop, sigLeft + sigW, sigTop + sigAvailH), null)
            }
        }
        y += visaBoxH + 10f

        if (singlePageA4) {
            singlePicture!!.endRecording()
            val singlePage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
            val pCanvas = singlePage.canvas
            val maxPrintableH = PAGE_HEIGHT - 24f
            val scale = if (y > maxPrintableH) (maxPrintableH / y).coerceIn(0.45f, 1f) else 1f
            pCanvas.save()
            pCanvas.translate((PAGE_WIDTH * (1f - scale)) / 2f, 10f)
            pCanvas.scale(scale, scale)
            pCanvas.drawPicture(singlePicture)
            pCanvas.restore()
            pdf.finishPage(singlePage)
        } else {
            pdf.finishPage(page!!)
        }

        val outFile = writePdfToCache(context, pdf, "Modhakira_${note.level}_${System.currentTimeMillis()}.pdf")
        if (printDirectly) {
            printPdfFile(context, outFile, noteTitleBanner)
        } else {
            sharePdfFile(context, outFile, "مشاركة المذكرة البيداغوجية الوزارية (PDF)")
        }
        outFile
    }

    fun exportAndShareAssessment(
        context: Context,
        assessment: AssessmentDoc,
        profile: TeacherProfile?,
        includeSolutions: Boolean,
        signatureBitmap: Bitmap? = null,
        printDirectly: Boolean = false
    ): Result<File> = runCatching {
        val pdf = PdfDocument()
        val font = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
        val bodyFont = ResourcesCompat.getFont(context, R.font.tajawal) ?: Typeface.DEFAULT

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            textSize = 15f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#15211D")
            textSize = 11f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val exHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            textSize = 12f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D2724")
            textSize = 11f
            typeface = bodyFont
        }
        val solutionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0E5A41")
            textSize = 10.5f
            typeface = bodyFont
        }
        val softBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F7F5EE")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B87B14")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = 32f

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_HEIGHT - 44f) {
                pdf.finishPage(page)
                pageNumber += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = 36f
            }
        }

        fun drawRtlText(text: String, paint: TextPaint, width: Int, xLeft: Float, topY: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): Float {
            return drawRtlTextBlock(canvas, text, paint, width, xLeft, topY, align, 1.18f)
        }

        y += drawRtlText(
            "الجمهورية الجزائرية الديمقراطية الشعبية\nوزارة التربية الوطنية",
            headerPaint,
            CONTENT_WIDTH,
            MARGIN_X,
            y,
            Layout.Alignment.ALIGN_CENTER
        ) + 6f

        val levelLabel = MathLevel.fromCode(assessment.level).arabicLabel
        val termLabel = AcademicTerm.fromCode(assessment.term).arabicLabel
        val typeLabel = AssessmentType.fromCode(assessment.docType).arabicLabel
        val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val modeSuffix = if (includeSolutions) " — الإجابة النموذجية وسلّم التنقيط" else " (نسخة التلميذ)"

        val headerBox = buildString {
            append("المتوسطة: ${profile?.schoolName?.ifBlank { "—" } ?: "—"}   |   مديرية التربية: ${profile?.wilaya?.ifBlank { "—" } ?: "—"}\n")
            append("المادة: الرياضيات   |   المستوى: $levelLabel   |   المدة: ${assessment.durationLabel}\n")
            append("السنة الدراسية: ${profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"}   |   الأستاذ(ة): $teacherName")
        }
        val boxH = measureTextHeight(headerBox, bodyPaint, CONTENT_WIDTH - 20)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + boxH + 16f, 8f, 8f, softBgPaint)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + boxH + 16f, 8f, 8f, borderPaint)
        drawRtlText(headerBox, bodyPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 8f, Layout.Alignment.ALIGN_CENTER)
        y += boxH + 20f

        if (!includeSolutions) {
            val studentStrip = "الاسم واللقب: ..........................................   |   القسم: ..............   |   العلامة: ........ / ${assessment.totalPoints}"
            val stripH = measureTextHeight(studentStrip, headerPaint, CONTENT_WIDTH - 20)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + stripH + 14f, 6f, 6f, borderPaint)
            drawRtlText(studentStrip, headerPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 7f, Layout.Alignment.ALIGN_CENTER)
            y += stripH + 20f
        } else {
            val rubricSummary = buildString {
                append("شبكة توزيع التنقيط (المجموع ${assessment.totalPoints} نقطة):\n")
                append(
                    assessment.exercises.mapIndexed { idx, ex ->
                        "${ex.title.ifBlank { "ت${idx + 1}" }}: ${ex.points} ن"
                    }.joinToString("   •   ")
                )
            }
            val rubH = measureTextHeight(rubricSummary, solutionPaint, CONTENT_WIDTH - 20)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rubH + 14f, 6f, 6f, softBgPaint)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rubH + 14f, 6f, 6f, borderPaint)
            drawRtlText(rubricSummary, solutionPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 7f, Layout.Alignment.ALIGN_CENTER)
            y += rubH + 20f
        }

        y += drawRtlText(
            "$typeLabel ($termLabel): ${assessment.title}$modeSuffix\nالعلامة الكاملة: ${assessment.totalPoints} نقطة",
            titlePaint,
            CONTENT_WIDTH,
            MARGIN_X,
            y,
            Layout.Alignment.ALIGN_CENTER
        ) + 14f

        assessment.exercises.forEachIndexed { index, ex ->
            val exTitle = "${ex.title.ifBlank { "التمرين ${index + 1}" }} (${ex.points} ن)"
            val figures = GeometryFigureParser.extractFigures(ex.statement)
            val cleanStatement = GeometryFigureParser.stripFigureTokens(ex.statement)
            val stmtH = if (cleanStatement.isNotBlank()) measureTextHeight(cleanStatement, bodyPaint, CONTENT_WIDTH - 16) else 0f
            val figH = figures.size * 150f
            val solH = if (includeSolutions && ex.solution.isNotBlank()) {
                measureTextHeight("التصحيح النموذجي وسلّم التنقيط:\n${ex.solution}", solutionPaint, CONTENT_WIDTH - 20) + 16f
            } else 0f

            ensureSpace(stmtH + figH + solH + 44f)
            y += drawRtlText(exTitle, exHeaderPaint, CONTENT_WIDTH, MARGIN_X, y) + 4f
            if (cleanStatement.isNotBlank()) {
                y += drawRtlText(cleanStatement, bodyPaint, CONTENT_WIDTH - 12, MARGIN_X + 6f, y) + 10f
            }
            figures.forEach { fig ->
                ensureSpace(152f)
                GeometryFigureRenderer.draw(
                    canvas = canvas,
                    spec = fig,
                    left = MARGIN_X + 42f,
                    top = y,
                    width = CONTENT_WIDTH - 84f,
                    height = 138f
                )
                y += 148f
            }

            if (includeSolutions && ex.solution.isNotBlank()) {
                val solText = "التصحيح النموذجي وسلّم التنقيط:\n${ex.solution}"
                val measured = measureTextHeight(solText, solutionPaint, CONTENT_WIDTH - 20)
                ensureSpace(measured + 20f)
                canvas.drawRoundRect(MARGIN_X + 4f, y, PAGE_WIDTH - MARGIN_X - 4f, y + measured + 12f, 6f, 6f, softBgPaint)
                drawRtlText(solText, solutionPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 6f)
                y += measured + 20f
            } else {
                y += 8f
            }
        }

        if (includeSolutions) {
            val sigText = "إعداد الأستاذ(ة): $teacherName   |   ختم المدير   |   ملاحظة المفتش"
            val sigH = measureTextHeight(sigText, headerPaint, CONTENT_WIDTH - 20)
            val extraBitmapH = if (signatureBitmap != null) 34f else 0f
            ensureSpace(sigH + extraBitmapH + 24f)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + sigH + extraBitmapH + 14f, 6f, 6f, softBgPaint)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + sigH + extraBitmapH + 14f, 6f, 6f, borderPaint)
            drawRtlText(sigText, headerPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 7f, Layout.Alignment.ALIGN_CENTER)
            if (signatureBitmap != null) {
                val bmpTop = y + sigH + 9f
                val bmpH = 28f
                val bmpW = (bmpH * (signatureBitmap.width.toFloat() / signatureBitmap.height.coerceAtLeast(1))).coerceAtMost(140f)
                val bmpLeft = PAGE_WIDTH - MARGIN_X - bmpW - 22f
                canvas.drawBitmap(signatureBitmap, null, RectF(bmpLeft, bmpTop, bmpLeft + bmpW, bmpTop + bmpH), null)
            }
        }

        drawFooter(canvas, bodyPaint, "بالتوفيق لأبنائنا التلاميذ — إعداد الأستاذ(ة): $teacherName")
        pdf.finishPage(page)

        val prefix = if (includeSolutions) "Corrigee" else "Sujet"
        val outFile = writePdfToCache(context, pdf, "${prefix}_${assessment.level}_${System.currentTimeMillis()}.pdf")
        if (printDirectly) {
            printPdfFile(context, outFile, "${assessment.title} ($prefix)")
        } else {
            sharePdfFile(context, outFile, if (includeSolutions) "مشاركة التصحيح النموذجي (PDF)" else "مشاركة نسخة التلميذ (PDF)")
        }
        outFile
    }

    fun exportAndShareGradebookReport(
        context: Context,
        classLabel: String,
        termLabel: String,
        grades: List<StudentGrade>,
        profile: TeacherProfile?
    ): Result<File> = runCatching {
        val pdf = PdfDocument()
        val font = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
        val bodyFont = ResourcesCompat.getFont(context, R.font.tajawal) ?: Typeface.DEFAULT

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            textSize = 15f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#15211D")
            textSize = 11f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D2724")
            textSize = 10.5f
            typeface = bodyFont
        }
        val softBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3F7F5")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0E5A41")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = 32f

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_HEIGHT - 44f) {
                pdf.finishPage(page)
                pageNumber += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = 36f
            }
        }

        fun drawRtlText(text: String, paint: TextPaint, width: Int, xLeft: Float, topY: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): Float {
            return drawRtlTextBlock(canvas, text, paint, width, xLeft, topY, align, 1.15f)
        }

        val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        y += drawRtlText(
            "الجمهورية الجزائرية الديمقراطية الشعبية\nوزارة التربية الوطنية",
            headerPaint, CONTENT_WIDTH, MARGIN_X, y, Layout.Alignment.ALIGN_CENTER
        ) + 8f

        val meta = "المتوسطة: ${profile?.schoolName?.ifBlank { "—" } ?: "—"}   |   الولاية: ${profile?.wilaya?.ifBlank { "—" } ?: "—"}\n" +
            "الأستاذ(ة): $teacherName   |   السنة الدراسية: ${profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"}"
        val metaH = measureTextHeight(meta, bodyPaint, CONTENT_WIDTH - 20)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + metaH + 14f, 8f, 8f, softBgPaint)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + metaH + 14f, 8f, 8f, borderPaint)
        drawRtlText(meta, bodyPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 7f, Layout.Alignment.ALIGN_CENTER)
        y += metaH + 22f

        y += drawRtlText(
            "كشف نقاط وتحليل نتائج مادة الرياضيات — $classLabel ($termLabel)",
            titlePaint, CONTENT_WIDTH, MARGIN_X, y, Layout.Alignment.ALIGN_CENTER
        ) + 10f

        val averages = grades.map { it.computeTermAverage() }
        val classAvg = if (averages.isEmpty()) 0.0 else averages.average()
        val passCount = averages.count { it >= 10.0 }
        val passRate = if (averages.isEmpty()) 0 else (passCount * 100) / averages.size
        val summary = "عدد التلاميذ: ${grades.size}   •   معدل القسم: ${String.format(java.util.Locale.US, "%.2f", classAvg)} / 20   •   " +
            "نسبة النجاح: $passRate%   •   المعنيون بالمعالجة (<10): ${grades.size - passCount}"
        val sumH = measureTextHeight(summary, headerPaint, CONTENT_WIDTH - 20)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + sumH + 14f, 8f, 8f, softBgPaint)
        drawRtlText(summary, headerPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 7f, Layout.Alignment.ALIGN_CENTER)
        y += sumH + 20f

        grades.forEachIndexed { idx, g ->
            val avgStr = String.format(java.util.Locale.US, "%.2f", g.computeTermAverage())
            val line = "${idx + 1}) ${g.studentName} (${g.classGroup}) — تقويم: ${g.continuousEval} | فرض: ${g.testScore} | اختبار: ${g.examScore} | المعدل: $avgStr / 20"
            val rowH = measureTextHeight(line, bodyPaint, CONTENT_WIDTH - 16)
            ensureSpace(rowH + 14f)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowH + 10f, 5f, 5f, borderPaint)
            drawRtlText(line, bodyPaint, CONTENT_WIDTH - 16, MARGIN_X + 8f, y + 5f)
            y += rowH + 14f
        }

        val sigText = "إعداد وإمضاء الأستاذ(ة): $teacherName   |   ختم المدير   |   لجنة مجلس القسم"
        val sigH = measureTextHeight(sigText, headerPaint, CONTENT_WIDTH - 20)
        ensureSpace(sigH + 24f)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + sigH + 14f, 6f, 6f, softBgPaint)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + sigH + 14f, 6f, 6f, borderPaint)
        drawRtlText(sigText, headerPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 7f, Layout.Alignment.ALIGN_CENTER)

        pdf.finishPage(page)

        val outFile = writePdfToCache(context, pdf, "Grades_${System.currentTimeMillis()}.pdf")
        sharePdfFile(context, outFile, "مشاركة كشف نقاط القسم (PDF)")
        outFile
    }

    fun exportAndShareDailyLogsPdf(
        context: Context,
        logs: List<PedagogicalLog>,
        profile: TeacherProfile?
    ): Result<File> = exportOfficialPortfolioDocument(
        context = context,
        docTitle = "دفتر النصوص / الكراس اليومي لمادة الرياضيات",
        subtitle = "إجمالي الحصص المسجّلة: ${logs.size} حصة بيداغوجية",
        profile = profile,
        rows = logs.mapIndexed { idx, log ->
            val actLabel = LogActivityType.fromCode(log.activityType).arabicLabel
            val head = "${idx + 1}) [${log.sessionDate}] القسم: ${log.classGroup} (${MathLevel.fromCode(log.level).shortLabel}) • $actLabel"
            val body = buildString {
                append("المورد / النشاط: ${log.lessonTitle}")
                if (log.homeworkNote.isNotBlank()) append("\nالواجب المنزلي: ${log.homeworkNote}")
                if (log.observation.isNotBlank()) append("\nملاحظات: ${log.observation}")
            }
            head to body
        },
        filePrefix = "CahierTextes",
        chooserTitle = "مشاركة دفتر النصوص الرسمي (PDF)"
    )

    fun exportAndShareAnnualProgressionPdf(
        context: Context,
        level: MathLevel,
        completedResources: Set<String>,
        profile: TeacherProfile?
    ): Result<File> {
        val sequences = AlgerianCurriculumCatalog.sequencesByLevel[level].orEmpty()
        val allRes = AlgerianCurriculumCatalog.allResourcesForLevel(level)
        val doneCount = allRes.count { it.key in completedResources }
        val pct = if (allRes.isEmpty()) 0 else (doneCount * 100) / allRes.size

        val rows = sequences.map { seq ->
            val lines = seq.resources.joinToString("\n") { res ->
                val mark = if (res.key in completedResources) "☑ منجز" else "☐ قيد البرمجة"
                "$mark — ${res.title} (${res.term.arabicLabel})"
            }
            seq.title to lines
        }

        return exportOfficialPortfolioDocument(
            context = context,
            docTitle = "بطاقة متابعة التدرج السنوي — ${level.arabicLabel}",
            subtitle = "نسبة الإنجاز: $pct% ($doneCount من ${allRes.size} مورد معرفي وزاري)",
            profile = profile,
            rows = rows,
            filePrefix = "Tadaroj_${level.code}",
            chooserTitle = "مشاركة بطاقة التدرج السنوي (PDF)"
        )
    }

    fun exportAndShareTenurePortfolioPdf(
        context: Context,
        completedChecklist: Set<String>,
        profile: TeacherProfile?
    ): Result<File> {
        val items = AlgerianCurriculumCatalog.tenureChecklistItems
        val doneCount = items.count { it.key in completedChecklist }
        val pct = if (items.isEmpty()) 0 else (doneCount * 100) / items.size

        val rows = items.mapIndexed { idx, item ->
            val mark = if (item.key in completedChecklist) "☑ جاهز" else "☐ غير مكتمل"
            "${idx + 1}) ${item.title} — $mark" to item.subtitle
        }

        return exportOfficialPortfolioDocument(
            context = context,
            docTitle = "بطاقة جاهزية ملف الترسيم والتثبيت",
            subtitle = "نسبة الجاهزية: $pct% ($doneCount من ${items.size} وثائق وعناصر بيداغوجية)",
            profile = profile,
            rows = rows,
            filePrefix = "Tarsim_Portfolio",
            chooserTitle = "مشاركة ملف الترسيم الرسمي (PDF)"
        )
    }

    fun exportAndShareInspectionBinder(
        context: Context,
        profile: TeacherProfile?,
        notes: List<LessonNote>,
        assessments: List<AssessmentDoc>,
        logs: List<PedagogicalLog>,
        grades: List<StudentGrade>,
        timetableSlots: List<TimetableSlot>,
        attendanceRecords: List<AttendanceRecord>,
        signatureBitmap: Bitmap? = null
    ): Result<File> = InspectionBinderPdfHelper.exportAndShare(
        context = context,
        profile = profile,
        notes = notes,
        assessments = assessments,
        logs = logs,
        grades = grades,
        timetableSlots = timetableSlots,
        attendanceRecords = attendanceRecords,
        signatureBitmap = signatureBitmap
    )

    private fun exportOfficialPortfolioDocument(
        context: Context,
        docTitle: String,
        subtitle: String,
        profile: TeacherProfile?,
        rows: List<Pair<String, String>>,
        filePrefix: String,
        chooserTitle: String
    ): Result<File> = runCatching {
        val pdf = PdfDocument()
        val font = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
        val bodyFont = ResourcesCompat.getFont(context, R.font.tajawal) ?: Typeface.DEFAULT

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            textSize = 14.5f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#15211D")
            textSize = 11f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D2724")
            textSize = 10.5f
            typeface = bodyFont
        }
        val softBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3F7F5")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0E5A41")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = 32f

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_HEIGHT - 44f) {
                pdf.finishPage(page)
                pageNumber += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = 36f
            }
        }

        fun drawRtlText(text: String, paint: TextPaint, width: Int, xLeft: Float, topY: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): Float {
            return drawRtlTextBlock(canvas, text, paint, width, xLeft, topY, align, 1.15f)
        }

        val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        y += drawRtlText(
            "الجمهورية الجزائرية الديمقراطية الشعبية\nوزارة التربية الوطنية",
            headerPaint, CONTENT_WIDTH, MARGIN_X, y, Layout.Alignment.ALIGN_CENTER
        ) + 8f

        val meta = "مديرية التربية: ${profile?.wilaya?.ifBlank { "—" } ?: "—"}   |   المتوسطة: ${profile?.schoolName?.ifBlank { "—" } ?: "—"}\n" +
            "الأستاذ(ة): $teacherName   |   السنة الدراسية: ${profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"}"
        val metaH = measureTextHeight(meta, bodyPaint, CONTENT_WIDTH - 20)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + metaH + 14f, 8f, 8f, softBgPaint)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + metaH + 14f, 8f, 8f, borderPaint)
        drawRtlText(meta, bodyPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 7f, Layout.Alignment.ALIGN_CENTER)
        y += metaH + 22f

        y += drawRtlText(docTitle, titlePaint, CONTENT_WIDTH, MARGIN_X, y, Layout.Alignment.ALIGN_CENTER) + 4f
        y += drawRtlText(subtitle, headerPaint, CONTENT_WIDTH, MARGIN_X, y, Layout.Alignment.ALIGN_CENTER) + 14f

        rows.forEach { (head, body) ->
            val headH = measureTextHeight(head, headerPaint, CONTENT_WIDTH - 16)
            val bodyH = if (body.isNotBlank()) measureTextHeight(body, bodyPaint, CONTENT_WIDTH - 16) else 0f
            val totalH = headH + bodyH + 18f
            ensureSpace(totalH + 10f)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + totalH, 6f, 6f, softBgPaint)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + totalH, 6f, 6f, borderPaint)
            var innerY = y + 7f
            innerY += drawRtlText(head, headerPaint, CONTENT_WIDTH - 16, MARGIN_X + 8f, innerY) + 4f
            if (body.isNotBlank()) {
                drawRtlText(body, bodyPaint, CONTENT_WIDTH - 16, MARGIN_X + 8f, innerY)
            }
            y += totalH + 10f
        }

        val visaText = "إمضاء الأستاذ(ة): $teacherName   |   تأشيرة السيد المدير   |   تأشيرة السيد مفتش المادة"
        val visaH = measureTextHeight(visaText, headerPaint, CONTENT_WIDTH - 20)
        ensureSpace(visaH + 26f)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + visaH + 16f, 6f, 6f, softBgPaint)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + visaH + 16f, 6f, 6f, borderPaint)
        drawRtlText(visaText, headerPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 8f, Layout.Alignment.ALIGN_CENTER)

        pdf.finishPage(page)

        val outFile = writePdfToCache(context, pdf, "${filePrefix}_${System.currentTimeMillis()}.pdf")
        sharePdfFile(context, outFile, chooserTitle)
        outFile
    }

    private fun measureTextHeight(text: String, paint: TextPaint, width: Int): Float {
        if (text.isEmpty()) return 0f
        return buildRtlStaticLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1.18f).height.toFloat()
    }

    private fun drawFooter(canvas: Canvas, paint: TextPaint, text: String) {
        val footerPaint = TextPaint(paint).apply {
            textSize = 9f
            color = Color.parseColor("#5B6E66")
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, footerPaint, CONTENT_WIDTH)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .build()
        canvas.save()
        canvas.translate(MARGIN_X, PAGE_HEIGHT - 30f)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun writePdfToCache(context: Context, pdf: PdfDocument, fileName: String): File {
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
        return file
    }

    private fun sharePdfFile(context: Context, file: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("تعذر فتح وجهة الطباعة")
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onWriteCancelled()
                    } else {
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage ?: "خطأ أثناء الطباعة")
                }
            }
        }
        printManager.print(jobName.ifBlank { "OstoraDz_Document" }, adapter, null)
    }

    fun exportAndShareActivationReceipt(
        context: Context,
        profile: TeacherProfile?,
        userEmail: String,
        printDirectly: Boolean = false
    ): Result<File> = runCatching {
        val pdf = PdfDocument()
        val font = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
        val bodyFont = ResourcesCompat.getFont(context, R.font.tajawal) ?: Typeface.DEFAULT

        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            textSize = 12.5f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D2622")
            textSize = 11.5f
            typeface = bodyFont
        }
        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            textSize = 11.5f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0E5A41")
        }
        val softBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F8F5")
        }
        val goldBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B68514")
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8CEC4")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        val dateFmt = java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.US)
        val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val schoolName = profile?.schoolName?.ifBlank { "متوسطة نموذجية" } ?: "متوسطة نموذجية"
        val wilaya = profile?.wilaya?.ifBlank { "الجزائر" } ?: "الجزائر"
        val plan = SubscriptionPlan.fromCode(profile?.subscriptionPlan.orEmpty())
        val activatedDate = profile?.activatedAt?.toDate()?.let { dateFmt.format(it) } ?: dateFmt.format(java.util.Date())
        val expiresDate = profile?.expiresAt?.toDate()?.let { dateFmt.format(it) } ?: "تفعيل مفتوح"
        val codeText = profile?.activatedCode?.ifBlank { "تفعيل مباشر من الإدارة" } ?: "تفعيل مباشر من الإدارة"

        var y = 42f
        val bannerRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 66f)
        canvas.drawRoundRect(bannerRect, 12f, 12f, headerBgPaint)
        drawRtlTextBlock(
            canvas,
            "وصل وبطاقة تفعيل الاشتراك الرسمي — OstoraDz Pro",
            titlePaint,
            CONTENT_WIDTH - 24,
            MARGIN_X + 12f,
            y + 20f,
            Layout.Alignment.ALIGN_CENTER
        )
        y += 86f

        val infoBoxTop = y
        val rows = listOf(
            "الأستاذ(ة) المستفيد(ة)" to teacherName,
            "البريد الإلكتروني" to userEmail.ifBlank { "—" },
            "المؤسسة التربوية" to "$schoolName ($wilaya)",
            "الباقة المفعّلة" to "${plan.arabicTitle} (${plan.priceDzd} دج)",
            "رمز / مرجع التفعيل" to codeText,
            "تاريخ التفعيل" to activatedDate,
            "صالح إلى غاية" to expiresDate
        )
        val rowH = 34f
        val boxH = rows.size * rowH + 16f
        val boxRect = RectF(MARGIN_X, infoBoxTop, PAGE_WIDTH - MARGIN_X, infoBoxTop + boxH)
        canvas.drawRoundRect(boxRect, 10f, 10f, softBgPaint)
        canvas.drawRoundRect(boxRect, 10f, 10f, goldBorderPaint)

        var rowY = infoBoxTop + 10f
        val labelW = 165
        val valW = CONTENT_WIDTH - labelW - 36
        rows.forEachIndexed { idx, (label, value) ->
            drawRtlTextBlock(
                canvas,
                "$label:",
                boldBodyPaint,
                labelW,
                PAGE_WIDTH - MARGIN_X - 14f - labelW,
                rowY + 6f
            )
            drawRtlTextBlock(
                canvas,
                value,
                bodyPaint,
                valW,
                MARGIN_X + 14f,
                rowY + 6f
            )
            rowY += rowH
            if (idx < rows.lastIndex) {
                canvas.drawLine(MARGIN_X + 12f, rowY - 2f, PAGE_WIDTH - MARGIN_X - 12f, rowY - 2f, borderPaint)
            }
        }
        y = infoBoxTop + boxH + 22f

        val perksText = buildString {
            appendLine("المزايا المفعّلة في هذا الحساب:")
            val perks = if (plan.perks.isNotEmpty()) plan.perks else SubscriptionPlan.ANNUAL.perks
            perks.forEach { appendLine("• $it") }
        }.trim()
        val perksH = drawRtlTextBlock(
            canvas,
            perksText,
            bodyPaint,
            CONTENT_WIDTH - 24,
            MARGIN_X + 12f,
            y + 12f
        )
        val perksRect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + perksH + 24f)
        canvas.drawRoundRect(perksRect, 10f, 10f, borderPaint)
        y += perksH + 40f

        drawRtlTextBlock(
            canvas,
            "حالة الرخصة: مفعّلة وموثّقة سحابياً — تطبيق أستاذ الرياضيات للتعليم المتوسط (الجزائر)",
            sectionTitlePaint,
            CONTENT_WIDTH,
            MARGIN_X,
            y,
            Layout.Alignment.ALIGN_CENTER
        )
        y += 28f

        val qrPayload = buildString {
            append("OSTORADZ-LICENSE|")
            append("CODE=$codeText|")
            append("PLAN=${plan.code}|")
            append("EMAIL=${userEmail.ifBlank { "-" }}|")
            append("EXP=$expiresDate")
        }
        val qrBitmap = QrCodeHelper.generateQrBitmap(qrPayload, sizePx = 220)
        if (qrBitmap != null && y + 135f < PAGE_HEIGHT - 36f) {
            val qrSize = 104f
            val qrLeft = (PAGE_WIDTH - qrSize) / 2f
            canvas.drawRoundRect(
                RectF(qrLeft - 8f, y - 4f, qrLeft + qrSize + 8f, y + qrSize + 8f),
                10f,
                10f,
                borderPaint
            )
            canvas.drawBitmap(qrBitmap, null, RectF(qrLeft, y + 2f, qrLeft + qrSize, y + qrSize + 2f), null)
            drawRtlTextBlock(
                canvas,
                "رمز QR للتحقق من صحة الرخصة",
                bodyPaint,
                CONTENT_WIDTH,
                MARGIN_X,
                y + qrSize + 14f,
                Layout.Alignment.ALIGN_CENTER
            )
        }

        pdf.finishPage(page)
        val file = writePdfToCache(context, pdf, "OstoraDz_Activation_Receipt_${System.currentTimeMillis()}.pdf")
        if (printDirectly) {
            printPdfFile(context, file, "OstoraDz_Activation_Receipt")
        } else {
            sharePdfFile(context, file, "مشاركة وصل التفعيل الرسمي")
        }
        file
    }
}
