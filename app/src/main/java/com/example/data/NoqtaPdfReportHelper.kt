package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
import java.util.Locale

/**
 * Generates an executive Arabic RTL "نقطة" (Noqta) results analysis PDF report
 * complete with KPIs, drawn vector distribution & component charts, Honor Roll podium,
 * full color-coded marks table, remediation priority list, and print/share options.
 */
object NoqtaPdfReportHelper {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 32f
    private const val CONTENT_W = (PAGE_W - 64)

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
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(2f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(xLeft, topY)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun measureH(text: String, paint: TextPaint, width: Int): Float {
        if (text.isEmpty()) return 0f
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(2f, 1.15f)
            .build().height.toFloat()
    }

    fun exportNoqtaReport(
        context: Context,
        classLabel: String,
        termLabel: String,
        grades: List<StudentGrade>,
        weights: NoqtaWeights,
        tone: NoqtaRemarkTone,
        profile: TeacherProfile?,
        printDirectly: Boolean = false
    ): Result<File> = runCatching {
        val analytics = NoqtaAnalysisEngine.analyze(grades, weights)
        val pdf = PdfDocument()
        val headFont = ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
        val bodyFont = ResourcesCompat.getFont(context, R.font.tajawal) ?: Typeface.DEFAULT

        val emerald = Color.parseColor("#09422F")
        val emeraldMid = Color.parseColor("#0E6B4D")
        val amber = Color.parseColor("#B87B14")
        val danger = Color.parseColor("#C62828")
        val softBg = Color.parseColor("#F2F7F5")
        val stripeBg = Color.parseColor("#F8FBFA")

        val whiteTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(headFont, Typeface.BOLD)
        }
        val whiteSub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCECE5")
            textSize = 9.5f
            typeface = bodyFont
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            textSize = 11.5f
            typeface = Typeface.create(headFont, Typeface.BOLD)
        }
        val boldDark = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#182420")
            textSize = 9.5f
            typeface = Typeface.create(headFont, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#24312C")
            textSize = 9f
            typeface = bodyFont
        }
        val smallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4D5E58")
            textSize = 8f
            typeface = bodyFont
        }
        val kpiValPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            textSize = 13f
            typeface = Typeface.create(headFont, Typeface.BOLD)
        }

        val fillEmerald = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emerald }
        val fillSoft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = softBg }
        val fillStripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = stripeBg }
        val fillDangerSoft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDECEC") }
        val fillGoldSoft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF8E6") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C2D6CE")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var canvas = page.canvas
        var y = 26f

        fun drawFooter() {
            drawRtl(
                canvas,
                "تقرير نقطة لتحليل النتائج — صفحة $pageNum | ${profile?.schoolName?.ifBlank { "المتوسطة" } ?: "المتوسطة"}",
                smallPaint, CONTENT_W, MARGIN, PAGE_H - 22f, Layout.Alignment.ALIGN_CENTER
            )
        }

        fun ensureSpace(need: Float) {
            if (y + need > PAGE_H - 36f) {
                drawFooter()
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                canvas = page.canvas
                y = 28f
            }
        }

        val teacherName = profile?.fullName?.ifBlank { "أستاذ الرياضيات" } ?: "أستاذ الرياضيات"
        val schoolName = profile?.schoolName?.ifBlank { "—" } ?: "—"
        val wilaya = profile?.wilaya?.ifBlank { "—" } ?: "—"
        val year = profile?.academicYear?.ifBlank { "2026 / 2027" } ?: "2026 / 2027"

        // --- PAGE 1 HEADER ---
        y += drawRtl(
            canvas,
            "الجمهورية الجزائرية الديمقراطية الشعبية  •  وزارة التربية الوطنية",
            boldDark, CONTENT_W, MARGIN, y, Layout.Alignment.ALIGN_CENTER
        ) + 6f

        val bannerH = 48f
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + bannerH), 10f, 10f, fillEmerald)
        drawRtl(canvas, "نقطة — التقرير التحليلي لنتائج القسم ($classLabel)", whiteTitle, CONTENT_W - 20, MARGIN + 10f, y + 6f, Layout.Alignment.ALIGN_CENTER)
        drawRtl(canvas, "$termLabel  •  السنة الدراسية $year  •  المؤسسة: $schoolName ($wilaya)  •  الأستاذ(ة): $teacherName", whiteSub, CONTENT_W - 20, MARGIN + 10f, y + 28f, Layout.Alignment.ALIGN_CENTER)
        y += bannerH + 10f

        // Weights line
        val formulaText = "طريقة الحساب المعتمدة: ${weights.formulaLabel()}  (${weights.presetLabel()})"
        val fH = measureH(formulaText, smallPaint, CONTENT_W - 16) + 8f
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + fH), 6f, 6f, fillSoft)
        drawRtl(canvas, formulaText, smallPaint, CONTENT_W - 16, MARGIN + 8f, y + 4f, Layout.Alignment.ALIGN_CENTER)
        y += fH + 10f

        // --- KPI ROW (6 compact cards) ---
        val kpis = listOf(
            "التلاميذ" to "${analytics.totalStudents}",
            "معدل القسم" to fmt(analytics.classAverage),
            "نسبة النجاح" to "${analytics.passRatePercent}%",
            "أعلى معدل" to fmt(analytics.highestAverage),
            "أدنى معدل" to fmt(analytics.lowestAverage),
            "الوسيط" to fmt(analytics.median)
        )
        val gap = 6f
        val cardW = (CONTENT_W - gap * (kpis.size - 1)) / kpis.size
        val cardH = 42f
        kpis.forEachIndexed { idx, (label, value) ->
            // Right-to-left order
            val left = (PAGE_W - MARGIN) - cardW - idx * (cardW + gap)
            val rect = RectF(left, y, left + cardW, y + cardH)
            canvas.drawRoundRect(rect, 8f, 8f, fillSoft)
            canvas.drawRoundRect(rect, 8f, 8f, borderPaint)
            kpiValPaint.color = when (idx) {
                2 -> if (analytics.passRatePercent >= 50) emeraldMid else danger
                4 -> if (analytics.lowestAverage < 10.0) danger else emerald
                else -> emerald
            }
            drawRtl(canvas, value, kpiValPaint, cardW.toInt() - 6, left + 3f, y + 5f, Layout.Alignment.ALIGN_CENTER)
            drawRtl(canvas, label, smallPaint, cardW.toInt() - 6, left + 3f, y + 25f, Layout.Alignment.ALIGN_CENTER)
        }
        y += cardH + 14f

        // --- VECTOR BAR CHART: DISTRIBUTION ---
        y += drawRtl(canvas, "1) توزيع التلاميذ حسب فئات المعدلات", sectionPaint, CONTENT_W, MARGIN, y) + 6f
        val chartH = 112f
        val chartRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + chartH)
        canvas.drawRoundRect(chartRect, 8f, 8f, fillStripe)
        canvas.drawRoundRect(chartRect, 8f, 8f, borderPaint)

        val maxCount = analytics.brackets.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
        val slotW = (CONTENT_W - 24f) / analytics.brackets.size.coerceAtLeast(1)
        val barW = slotW * 0.48f
        val plotTop = y + 18f
        val plotBottom = y + chartH - 30f
        val maxBarH = (plotBottom - plotTop).coerceAtLeast(20f)

        analytics.brackets.forEachIndexed { idx, br ->
            val cx = (PAGE_W - MARGIN - 12f) - slotW * idx - slotW / 2f
            val h = if (br.count == 0) 3f else (maxBarH * br.count / maxCount.toFloat()).coerceAtLeast(6f)
            barPaint.color = br.colorHex.toInt()
            canvas.drawRoundRect(
                RectF(cx - barW / 2f, plotBottom - h, cx + barW / 2f, plotBottom),
                5f, 5f, barPaint
            )
            drawRtl(canvas, "${br.count}", boldDark, slotW.toInt(), cx - slotW / 2f, plotBottom - h - 13f, Layout.Alignment.ALIGN_CENTER)
            drawRtl(canvas, br.rangeLabel, smallPaint, slotW.toInt(), cx - slotW / 2f, plotBottom + 3f, Layout.Alignment.ALIGN_CENTER)
            drawRtl(canvas, br.label, smallPaint, slotW.toInt(), cx - slotW / 2f, plotBottom + 14f, Layout.Alignment.ALIGN_CENTER)
        }
        y += chartH + 12f

        // --- COMPONENT AVERAGES HORIZONTAL BARS ---
        y += drawRtl(canvas, "2) مقارنة متوسط مكونات التنقيط (من 20)", sectionPaint, CONTENT_W, MARGIN, y) + 6f
        val comps = listOf(
            Triple("التقويم المستمر", analytics.avgContinuous, Color.parseColor("#1976D2")),
            Triple("الفرض المحروس", analytics.avgTest, amber),
            Triple("الاختبار الفصلي", analytics.avgExam, emeraldMid),
            Triple("المعدل العام للقسم", analytics.classAverage, emerald)
        )
        val compBoxH = comps.size * 22f + 12f
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + compBoxH), 8f, 8f, fillStripe)
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + compBoxH), 8f, 8f, borderPaint)
        var cy = y + 8f
        comps.forEach { (label, value, color) ->
            val labelW = 115f
            val valW = 42f
            val trackW = CONTENT_W - labelW - valW - 28f
            val trackRight = PAGE_W - MARGIN - 10f - labelW
            val trackLeft = trackRight - trackW
            drawRtl(canvas, label, boldDark, labelW.toInt(), trackRight + 4f, cy + 1f)
            barPaint.color = Color.parseColor("#E3ECE8")
            canvas.drawRoundRect(RectF(trackLeft, cy + 4f, trackRight, cy + 13f), 5f, 5f, barPaint)
            val fillW = (trackW * (value / 20.0).toFloat().coerceIn(0f, 1f)).coerceAtLeast(3f)
            barPaint.color = color
            canvas.drawRoundRect(RectF(trackRight - fillW, cy + 4f, trackRight, cy + 13f), 5f, 5f, barPaint)
            drawRtl(canvas, fmt(value), boldDark, valW.toInt(), MARGIN + 6f, cy + 1f, Layout.Alignment.ALIGN_CENTER)
            cy += 22f
        }
        y += compBoxH + 12f

        // --- TOP 5 HONOR ROLL ---
        val top5 = analytics.rankedStudents.take(5)
        if (top5.isNotEmpty()) {
            ensureSpace(95f)
            y += drawRtl(canvas, "3) لوحة الشرف — التلاميذ الأوائل", sectionPaint, CONTENT_W, MARGIN, y) + 6f
            val honorLines = top5.mapIndexed { idx, (g, avg) ->
                val medal = when (idx) { 0 -> "المركز 1"; 1 -> "المركز 2"; 2 -> "المركز 3"; else -> "المركز ${idx + 1}" }
                "$medal: ${g.studentName} (${g.classGroup}) — ${fmt(avg)} / 20"
            }.joinToString("\n")
            val hH = measureH(honorLines, boldDark, CONTENT_W - 20) + 14f
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + hH), 8f, 8f, fillGoldSoft)
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + hH), 8f, 8f, borderPaint)
            drawRtl(canvas, honorLines, boldDark, CONTENT_W - 20, MARGIN + 10f, y + 7f)
            y += hH + 12f
        }

        // --- FULL TABLE OF MARKS & ESTIMATIONS ---
        ensureSpace(70f)
        y += drawRtl(canvas, "4) الكشف الكامل للنقاط والمعدلات والتقديرات", sectionPaint, CONTENT_W, MARGIN, y) + 6f

        // Column widths summing to CONTENT_W = 531 (RTL order: Right -> Left)
        val wIdx = 26f
        val wName = 128f
        val wCont = 46f
        val wTest = 46f
        val wExam = 48f
        val wAvg = 50f
        val wObs = CONTENT_W - (wIdx + wName + wCont + wTest + wExam + wAvg)

        fun drawTableHeader() {
            val h = 22f
            canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + h, fillEmerald)
            var rx = PAGE_W - MARGIN
            val cols = listOf("م" to wIdx, "الاسم واللقب" to wName, "التقويم" to wCont, "الفرض" to wTest, "الاختبار" to wExam, "المعدل" to wAvg, "التقدير والملاحظة" to wObs)
            val whiteSmall = TextPaint(smallPaint).apply { color = Color.WHITE; typeface = Typeface.create(headFont, Typeface.BOLD) }
            cols.forEach { (title, cw) ->
                rx -= cw
                drawRtl(canvas, title, whiteSmall, cw.toInt() - 4, rx + 2f, y + 5f, Layout.Alignment.ALIGN_CENTER)
            }
            y += h
        }

        drawTableHeader()
        analytics.rankedStudents.forEachIndexed { idx, (g, avg) ->
            val obs = g.observation.ifBlank { tone.generate(avg, g.continuousEval) }
            val nameH = measureH(g.studentName, bodyPaint, wName.toInt() - 6)
            val obsH = measureH(obs, smallPaint, wObs.toInt() - 6)
            val rowH = maxOf(20f, nameH + 8f, obsH + 8f)
            if (y + rowH > PAGE_H - 38f) {
                drawFooter()
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                canvas = page.canvas
                y = 28f
                drawTableHeader()
            }
            val bg = when {
                avg < 10.0 -> fillDangerSoft
                idx % 2 == 1 -> fillStripe
                else -> Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            }
            canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, bg)
            canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, borderPaint)

            var rx = PAGE_W - MARGIN
            rx -= wIdx
            drawRtl(canvas, "${idx + 1}", smallPaint, wIdx.toInt() - 2, rx + 1f, y + 5f, Layout.Alignment.ALIGN_CENTER)
            rx -= wName
            drawRtl(canvas, g.studentName, boldDark, wName.toInt() - 6, rx + 3f, y + 4f)
            rx -= wCont
            drawRtl(canvas, fmt(g.continuousEval), bodyPaint, wCont.toInt() - 2, rx + 1f, y + 5f, Layout.Alignment.ALIGN_CENTER)
            rx -= wTest
            drawRtl(canvas, fmt(g.testScore), bodyPaint, wTest.toInt() - 2, rx + 1f, y + 5f, Layout.Alignment.ALIGN_CENTER)
            rx -= wExam
            drawRtl(canvas, fmt(g.examScore), bodyPaint, wExam.toInt() - 2, rx + 1f, y + 5f, Layout.Alignment.ALIGN_CENTER)
            rx -= wAvg
            val avgPaint = TextPaint(boldDark).apply { color = if (avg < 10.0) danger else emerald }
            drawRtl(canvas, fmt(avg), avgPaint, wAvg.toInt() - 2, rx + 1f, y + 5f, Layout.Alignment.ALIGN_CENTER)
            rx -= wObs
            drawRtl(canvas, obs, smallPaint, wObs.toInt() - 6, rx + 3f, y + 4f)
            y += rowH
        }

        // --- REMEDIATION & SIGNATURES ---
        val failing = analytics.rankedStudents.filter { it.second < 10.0 }
        if (failing.isNotEmpty()) {
            y += 10f
            val remText = "التلاميذ المعنيون بالمعالجة البيداغوجية (< 10/20): " +
                failing.joinToString(" • ") { "${it.first.studentName} (${fmt(it.second)})" }
            val rH = measureH(remText, smallPaint, CONTENT_W - 18) + 12f
            ensureSpace(rH + 10f)
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + rH), 6f, 6f, fillDangerSoft)
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + rH), 6f, 6f, borderPaint)
            drawRtl(canvas, remText, smallPaint, CONTENT_W - 18, MARGIN + 9f, y + 6f)
            y += rH + 10f
        } else {
            y += 12f
        }

        ensureSpace(46f)
        val sigH = 38f
        val col3W = CONTENT_W / 3f
        listOf("إمضاء الأستاذ(ة):\n$teacherName", "ختم وتأشيرة المدير(ة):", "لجنة مجلس القسم:").forEachIndexed { idx, label ->
            val right = (PAGE_W - MARGIN) - idx * col3W
            val left = right - col3W
            canvas.drawRect(left, y, right, y + sigH, fillSoft)
            canvas.drawRect(left, y, right, y + sigH, borderPaint)
            drawRtl(canvas, label, smallPaint, col3W.toInt() - 8, left + 4f, y + 6f, Layout.Alignment.ALIGN_CENTER)
        }

        drawFooter()
        pdf.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeClass = classLabel.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_-]"), "_")
        val outFile = File(dir, "Noqta_Report_${safeClass}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()

        if (printDirectly) {
            val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            pm.print("Noqta_Report_$safeClass", object : PrintDocumentAdapter() {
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
                    val info = PrintDocumentInfo.Builder(outFile.name)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor?,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    try {
                        FileInputStream(outFile).use { input ->
                            FileOutputStream(destination!!.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.message)
                    }
                }
            }, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
        } else {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "نقطة — تقرير تحليل النتائج ($classLabel)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, "مشاركة تقرير نقطة لتحليل النتائج (PDF)")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        outFile
    }

    private fun fmt(v: Double): String = String.format(Locale.US, "%.2f", v)
}
