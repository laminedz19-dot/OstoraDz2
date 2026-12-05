package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.io.File
import java.io.FileOutputStream

object PdfExportHelper {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - 72)

    fun exportAndShareLessonNote(
        context: Context,
        note: LessonNote,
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
        val sectionHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11.5f
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D2724")
            textSize = 11f
            typeface = bodyFont
        }
        val boxBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            style = Paint.Style.FILL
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

        fun drawRtlText(text: String, paint: TextPaint, width: Int, xLeft: Float, topY: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_OPPOSITE): Float {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(align)
                .setLineSpacing(3f, 1.15f)
                .build()
            canvas.save()
            canvas.translate(xLeft, topY)
            layout.draw(canvas)
            canvas.restore()
            return layout.height.toFloat()
        }

        // Official Algerian header
        y += drawRtlText(
            "الجمهورية الجزائرية الديمقراطية الشعبية\nوزارة التربية الوطنية",
            headerPaint,
            CONTENT_WIDTH,
            MARGIN_X,
            y,
            Layout.Alignment.ALIGN_CENTER
        ) + 8f

        val schoolMeta = buildString {
            append("مديرية التربية: ${profile?.wilaya?.ifBlank { "—" } ?: "—"}")
            append("   |   المتوسطة: ${profile?.schoolName?.ifBlank { "—" } ?: "—"}\n")
            append("الأستاذ(ة): ${profile?.fullName?.ifBlank { "—" } ?: "—"}")
            append("   |   السنة الدراسية: ${profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"}")
        }
        val metaHeight = measureTextHeight(schoolMeta, bodyPaint, CONTENT_WIDTH - 20)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + metaHeight + 16f, 8f, 8f, softBgPaint)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + metaHeight + 16f, 8f, 8f, borderPaint)
        drawRtlText(schoolMeta, bodyPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 8f, Layout.Alignment.ALIGN_CENTER)
        y += metaHeight + 26f

        val levelLabel = MathLevel.fromCode(note.level).arabicLabel
        val termLabel = AcademicTerm.fromCode(note.term).arabicLabel
        val styleLabel = NoteTemplateStyle.fromCode(note.templateStyle).arabicLabel

        y += drawRtlText(
            "مذكرة بيداغوجية في مادة الرياضيات — $levelLabel ($termLabel)",
            titlePaint,
            CONTENT_WIDTH,
            MARGIN_X,
            y,
            Layout.Alignment.ALIGN_CENTER
        ) + 6f

        val summaryInfo = buildString {
            append("الميدان: ${note.domain}   •   النموذج: $styleLabel   •   المدة: ${note.durationMinutes} دقيقة\n")
            append("المقطع التعليمي: ${note.sequenceTitle}\n")
            append("المورد المعرفي: ${note.resourceTitle}")
        }
        val infoH = measureTextHeight(summaryInfo, headerPaint, CONTENT_WIDTH - 20)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + infoH + 16f, 8f, 8f, softBgPaint)
        drawRtlText(summaryInfo, headerPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 8f)
        y += infoH + 24f

        val sections = listOf(
            "الكفاءة المستهدفة" to note.targetCompetency,
            "1) التهيئة ووضعية الانطلاق" to note.warmUpStage,
            "2) الوضعية التعلمية والبناء" to note.discoveryStage,
            "3) الحوصلة / المعرفة" to note.summaryStage,
            "4) استثمار وتطبيق" to note.applicationStage,
            "ملاحظات وتوجيهات بيداغوجية" to note.pedagogicalNotes
        ).filter { it.second.isNotBlank() }

        for ((heading, rawContent) in sections) {
            val figures = GeometryFigureParser.extractFigures(rawContent)
            val content = GeometryFigureParser.stripFigureTokens(rawContent)
            val contentH = if (content.isNotBlank()) measureTextHeight(content, bodyPaint, CONTENT_WIDTH - 20) else 0f
            val figTotalH = figures.size * 150f
            ensureSpace(contentH + figTotalH + 54f)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 24f, 6f, 6f, boxBgPaint)
            drawRtlText(heading, sectionHeaderPaint, CONTENT_WIDTH - 16, MARGIN_X + 8f, y + 4f)
            y += 28f
            val startBoxY = y - 4f
            if (content.isNotBlank()) {
                val h = drawRtlText(content, bodyPaint, CONTENT_WIDTH - 16, MARGIN_X + 8f, y)
                y += h + 8f
            }
            figures.forEach { fig ->
                ensureSpace(152f)
                GeometryFigureRenderer.draw(
                    canvas = canvas,
                    spec = fig,
                    left = MARGIN_X + 36f,
                    top = y,
                    width = CONTENT_WIDTH - 72f,
                    height = 136f
                )
                y += 144f
            }
            canvas.drawRoundRect(MARGIN_X, startBoxY, PAGE_WIDTH - MARGIN_X, y + 4f, 6f, 6f, borderPaint)
            y += 14f
        }

        val teacherSignatureName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val signatureText = "إعداد وإمضاء الأستاذ(ة): $teacherSignatureName   |   ختم السيد المدير   |   ملاحظة السيد المفتش"
        val sigH = measureTextHeight(signatureText, headerPaint, CONTENT_WIDTH - 20)
        ensureSpace(sigH + 26f)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + sigH + 16f, 6f, 6f, softBgPaint)
        canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + sigH + 16f, 6f, 6f, borderPaint)
        drawRtlText(signatureText, headerPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 8f, Layout.Alignment.ALIGN_CENTER)

        drawFooter(canvas, bodyPaint, "OstoraDz — إعداد الأستاذ(ة): $teacherSignatureName")
        pdf.finishPage(page)

        val outFile = writePdfToCache(context, pdf, "Modhakira_${note.level}_${System.currentTimeMillis()}.pdf")
        sharePdfFile(context, outFile, "مشاركة المذكرة البيداغوجية (PDF)")
        outFile
    }

    fun exportAndShareAssessment(
        context: Context,
        assessment: AssessmentDoc,
        profile: TeacherProfile?,
        includeSolutions: Boolean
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

        fun drawRtlText(text: String, paint: TextPaint, width: Int, xLeft: Float, topY: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_OPPOSITE): Float {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(align)
                .setLineSpacing(3f, 1.18f)
                .build()
            canvas.save()
            canvas.translate(xLeft, topY)
            layout.draw(canvas)
            canvas.restore()
            return layout.height.toFloat()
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
            ensureSpace(sigH + 24f)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + sigH + 14f, 6f, 6f, softBgPaint)
            canvas.drawRoundRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + sigH + 14f, 6f, 6f, borderPaint)
            drawRtlText(sigText, headerPaint, CONTENT_WIDTH - 20, MARGIN_X + 10f, y + 7f, Layout.Alignment.ALIGN_CENTER)
        }

        drawFooter(canvas, bodyPaint, "بالتوفيق لأبنائنا التلاميذ — إعداد الأستاذ(ة): $teacherName (OstoraDz)")
        pdf.finishPage(page)

        val prefix = if (includeSolutions) "Corrigee" else "Sujet"
        val outFile = writePdfToCache(context, pdf, "${prefix}_${assessment.level}_${System.currentTimeMillis()}.pdf")
        sharePdfFile(context, outFile, if (includeSolutions) "مشاركة التصحيح النموذجي (PDF)" else "مشاركة نسخة التلميذ (PDF)")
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

        fun drawRtlText(text: String, paint: TextPaint, width: Int, xLeft: Float, topY: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_OPPOSITE): Float {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(align)
                .setLineSpacing(3f, 1.15f)
                .build()
            canvas.save()
            canvas.translate(xLeft, topY)
            layout.draw(canvas)
            canvas.restore()
            return layout.height.toFloat()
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

        drawFooter(canvas, bodyPaint, "OstoraDz — تقرير نتائج القسم (إعداد الأستاذ(ة): $teacherName)")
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

        fun drawRtlText(text: String, paint: TextPaint, width: Int, xLeft: Float, topY: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_OPPOSITE): Float {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(align)
                .setLineSpacing(3f, 1.15f)
                .build()
            canvas.save()
            canvas.translate(xLeft, topY)
            layout.draw(canvas)
            canvas.restore()
            return layout.height.toFloat()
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

        drawFooter(canvas, bodyPaint, "OstoraDz — الحقيبة البيداغوجية الرسمية للأستاذ(ة): $teacherName")
        pdf.finishPage(page)

        val outFile = writePdfToCache(context, pdf, "${filePrefix}_${System.currentTimeMillis()}.pdf")
        sharePdfFile(context, outFile, chooserTitle)
        outFile
    }

    private fun measureTextHeight(text: String, paint: TextPaint, width: Int): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
            .setLineSpacing(3f, 1.18f)
            .build()
        return layout.height.toFloat()
    }

    private fun drawFooter(canvas: Canvas, paint: TextPaint, text: String) {
        val footerPaint = TextPaint(paint).apply {
            textSize = 9f
            color = Color.parseColor("#5B6E66")
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, footerPaint, CONTENT_WIDTH)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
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
}
