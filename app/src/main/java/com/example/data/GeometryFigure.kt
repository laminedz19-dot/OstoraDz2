package com.example.data

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin

enum class GeometryShapeType(
    val code: String,
    val arabicLabel: String,
    val defaultLabels: String,
    val defaultDims: String
) {
    RIGHT_TRIANGLE(
        code = "RIGHT_TRI",
        arabicLabel = "مثلث قائم (فيثاغورس)",
        defaultLabels = "A,B,C",
        defaultDims = "AB=6cm,BC=8cm,AC=?"
    ),
    THALES_TRIANGLE(
        code = "THALES",
        arabicLabel = "شكل خاصية طالس",
        defaultLabels = "A,B,C,M,N",
        defaultDims = "(MN)//(BC),AM=3,AB=9"
    ),
    CIRCLE_TRIANGLE(
        code = "CIRCLE_TRI",
        arabicLabel = "دائرة ومثلث محيطي",
        defaultLabels = "O,A,B,C",
        defaultDims = "AB=10cm,AC=6cm"
    ),
    PARALLELOGRAM(
        code = "PARALLELOGRAM",
        arabicLabel = "متوازي أضلاع / مستطيل",
        defaultLabels = "A,B,C,D,O",
        defaultDims = "AB=7cm,AD=4cm"
    ),
    COORDINATE_PLANE(
        code = "COORD",
        arabicLabel = "معلم متعامد ومتجانس",
        defaultLabels = "O,I,J,A,B",
        defaultDims = "A(2;3),B(-2;1)"
    ),
    PARALLEL_TRANSVERSAL(
        code = "PARALLEL",
        arabicLabel = "متوازيان وقاطع (زوايا)",
        defaultLabels = "d1,d2,Δ,A,B",
        defaultDims = "(d1)//(d2),α=55°"
    ),
    LINEAR_AFFINE_FUNC(
        code = "FUNC_GRAPH",
        arabicLabel = "تمثيل دالة خطية / تآلفية",
        defaultLabels = "O,I,J,(d1),(d2)",
        defaultDims = "f(x)=2x-1,g(x)=-x+2"
    ),
    REGULAR_POLYGON(
        code = "REG_POLY",
        arabicLabel = "مضلع منتظم (مربع/سداسي)",
        defaultLabels = "O,A,B,C,D,E,F",
        defaultDims = "n=6,R=4cm"
    ),
    PYRAMID_CONE(
        code = "SOLID_3D",
        arabicLabel = "مجسم فضائي (هرم / مخروط)",
        defaultLabels = "S,O,A,B,C,D",
        defaultDims = "SO=8cm,AB=6cm,هرم"
    ),
    STAT_CHART(
        code = "STAT_CHART",
        arabicLabel = "تمثيل إحصائي (أعمدة/دائري/مضلع)",
        defaultLabels = "8,10,12,14,16",
        defaultDims = "BAR,3,6,9,7,4,TITLE=توزيع نقاط القسم"
    );

    companion object {
        fun fromCode(raw: String): GeometryShapeType =
            entries.firstOrNull { it.code == raw } ?: RIGHT_TRIANGLE
    }
}

data class GeometryFigureSpec(
    val type: GeometryShapeType,
    val labels: String = type.defaultLabels,
    val dims: String = type.defaultDims,
    val showMarkings: Boolean = true
) {
    fun toToken(): String {
        val safeLabels = labels.replace("|", " ").replace("]", "").trim()
        val safeDims = dims.replace("|", " ").replace("]", "").trim()
        return "[FIG:${type.code}|$safeLabels|$safeDims|${if (showMarkings) 1 else 0}]"
    }

    fun labelAt(index: Int, fallback: String): String {
        val parts = labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return parts.getOrNull(index) ?: fallback
    }

    fun dimAt(index: Int): String {
        val parts = dims.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return parts.getOrNull(index).orEmpty()
    }
}

object GeometryFigureParser {
    private val TOKEN_REGEX = Regex("\\[FIG:([A-Z_]+)\\|([^|\\]]*)\\|([^|\\]]*)\\|([01])\\]")

    fun extractFigures(text: String): List<GeometryFigureSpec> =
        TOKEN_REGEX.findAll(text).map { match ->
            val type = GeometryShapeType.fromCode(match.groupValues[1])
            val labels = match.groupValues[2].ifBlank { type.defaultLabels }
            val dims = match.groupValues[3]
            val markings = match.groupValues[4] != "0"
            GeometryFigureSpec(type, labels, dims, markings)
        }.toList()

    fun stripFigureTokens(text: String): String =
        TOKEN_REGEX.replace(text, "").replace(Regex("\n{3,}"), "\n\n").trim()
}

object GeometryFigureRenderer {

    fun draw(
        canvas: Canvas,
        spec: GeometryFigureSpec,
        left: Float,
        top: Float,
        width: Float,
        height: Float
    ) {
        canvas.save()
        canvas.translate(left, top)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FAFCFB")
            style = Paint.Style.FILL
        }
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBDAD3")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val accentStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B87B14")
            style = Paint.Style.STROKE
            strokeWidth = 2.1f
            strokeCap = Paint.Cap.ROUND
        }
        val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A786D")
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E3ECE8")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#09422F")
            style = Paint.Style.FILL
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D261D")
            textSize = (height * 0.088f).coerceIn(11f, 22f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9C6308")
            textSize = (height * 0.072f).coerceIn(10f, 18f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        canvas.drawRoundRect(0f, 0f, width, height, 12f, 12f, bgPaint)
        canvas.drawRoundRect(0f, 0f, width, height, 12f, 12f, framePaint)

        when (spec.type) {
            GeometryShapeType.RIGHT_TRIANGLE -> drawRightTriangle(
                canvas, spec, width, height, strokePaint, accentStrokePaint, dotPaint, labelPaint, dimPaint
            )
            GeometryShapeType.THALES_TRIANGLE -> drawThalesTriangle(
                canvas, spec, width, height, strokePaint, accentStrokePaint, dotPaint, labelPaint, dimPaint
            )
            GeometryShapeType.CIRCLE_TRIANGLE -> drawCircleTriangle(
                canvas, spec, width, height, strokePaint, accentStrokePaint, dashedPaint, dotPaint, labelPaint, dimPaint
            )
            GeometryShapeType.PARALLELOGRAM -> drawParallelogram(
                canvas, spec, width, height, strokePaint, accentStrokePaint, dashedPaint, dotPaint, labelPaint, dimPaint
            )
            GeometryShapeType.COORDINATE_PLANE -> drawCoordinatePlane(
                canvas, spec, width, height, gridPaint, strokePaint, accentStrokePaint, dotPaint, labelPaint, dimPaint
            )
            GeometryShapeType.PARALLEL_TRANSVERSAL -> drawParallelTransversal(
                canvas, spec, width, height, strokePaint, accentStrokePaint, dotPaint, labelPaint, dimPaint
            )
            GeometryShapeType.LINEAR_AFFINE_FUNC -> drawLinearAffineFunction(
                canvas, spec, width, height, gridPaint, strokePaint, accentStrokePaint, dashedPaint, dotPaint, labelPaint, dimPaint
            )
            GeometryShapeType.REGULAR_POLYGON -> drawRegularPolygon(
                canvas, spec, width, height, strokePaint, accentStrokePaint, dashedPaint, dotPaint, labelPaint, dimPaint
            )
            GeometryShapeType.PYRAMID_CONE -> drawPyramidOrCone(
                canvas, spec, width, height, strokePaint, accentStrokePaint, dashedPaint, dotPaint, labelPaint, dimPaint
            )
            GeometryShapeType.STAT_CHART -> drawStatChart(
                canvas, spec, width, height, gridPaint, strokePaint, accentStrokePaint, dotPaint, labelPaint, dimPaint
            )
        }

        canvas.restore()
    }

    private fun drawRightTriangle(
        canvas: Canvas,
        spec: GeometryFigureSpec,
        w: Float,
        h: Float,
        stroke: Paint,
        accent: Paint,
        dot: Paint,
        label: Paint,
        dim: Paint
    ) {
        val bx = w * 0.22f
        val by = h * 0.78f
        val ax = bx
        val ay = h * 0.22f
        val cx = w * 0.78f
        val cy = by

        val path = Path().apply {
            moveTo(ax, ay)
            lineTo(bx, by)
            lineTo(cx, cy)
            close()
        }
        canvas.drawPath(path, stroke)

        if (spec.showMarkings) {
            val sq = (minOf(w, h) * 0.08f).coerceIn(10f, 20f)
            canvas.drawLine(bx, by - sq, bx + sq, by - sq, accent)
            canvas.drawLine(bx + sq, by - sq, bx + sq, by, accent)
        }

        listOf(ax to ay, bx to by, cx to cy).forEach { (px, py) ->
            canvas.drawCircle(px, py, 3.8f, dot)
        }

        canvas.drawText(spec.labelAt(0, "A"), ax - 14f, ay + 4f, label)
        canvas.drawText(spec.labelAt(1, "B"), bx - 14f, by + 16f, label)
        canvas.drawText(spec.labelAt(2, "C"), cx + 14f, cy + 16f, label)

        spec.dimAt(0).takeIf { it.isNotBlank() }?.let {
            canvas.drawText(it, bx - w * 0.11f, (ay + by) / 2f, dim)
        }
        spec.dimAt(1).takeIf { it.isNotBlank() }?.let {
            canvas.drawText(it, (bx + cx) / 2f, by + h * 0.13f, dim)
        }
        spec.dimAt(2).takeIf { it.isNotBlank() }?.let {
            canvas.drawText(it, (ax + cx) / 2f + w * 0.10f, (ay + cy) / 2f - 8f, dim)
        }
    }

    private fun drawThalesTriangle(
        canvas: Canvas,
        spec: GeometryFigureSpec,
        w: Float,
        h: Float,
        stroke: Paint,
        accent: Paint,
        dot: Paint,
        label: Paint,
        dim: Paint
    ) {
        val ax = w * 0.50f
        val ay = h * 0.15f
        val bx = w * 0.20f
        val by = h * 0.80f
        val cx = w * 0.80f
        val cy = h * 0.80f

        val t = 0.52f
        val mx = ax + (bx - ax) * t
        val my = ay + (by - ay) * t
        val nx = ax + (cx - ax) * t
        val ny = ay + (cy - ay) * t

        val path = Path().apply {
            moveTo(ax, ay)
            lineTo(bx, by)
            lineTo(cx, cy)
            close()
        }
        canvas.drawPath(path, stroke)
        canvas.drawLine(mx, my, nx, ny, accent)

        listOf(ax to ay, bx to by, cx to cy, mx to my, nx to ny).forEach { (px, py) ->
            canvas.drawCircle(px, py, 3.6f, dot)
        }

        canvas.drawText(spec.labelAt(0, "A"), ax, ay - 6f, label)
        canvas.drawText(spec.labelAt(1, "B"), bx - 14f, by + 14f, label)
        canvas.drawText(spec.labelAt(2, "C"), cx + 14f, cy + 14f, label)
        canvas.drawText(spec.labelAt(3, "M"), mx - 16f, my + 4f, label)
        canvas.drawText(spec.labelAt(4, "N"), nx + 16f, ny + 4f, label)

        if (spec.showMarkings) {
            // Parallel chevron markers on MN and BC
            val midMnX = (mx + nx) / 2f
            canvas.drawLine(midMnX - 5f, my - 5f, midMnX + 2f, my, accent)
            canvas.drawLine(midMnX - 5f, my + 5f, midMnX + 2f, my, accent)
            val midBcX = (bx + cx) / 2f
            canvas.drawLine(midBcX - 5f, by - 5f, midBcX + 2f, by, accent)
            canvas.drawLine(midBcX - 5f, by + 5f, midBcX + 2f, by, accent)
        }

        val footerDim = listOf(spec.dimAt(0), spec.dimAt(1), spec.dimAt(2))
            .filter { it.isNotBlank() }
            .joinToString("  •  ")
        if (footerDim.isNotBlank()) {
            canvas.drawText(footerDim, w * 0.50f, h * 0.94f, dim)
        }
    }

    private fun drawCircleTriangle(
        canvas: Canvas,
        spec: GeometryFigureSpec,
        w: Float,
        h: Float,
        stroke: Paint,
        accent: Paint,
        dashed: Paint,
        dot: Paint,
        label: Paint,
        dim: Paint
    ) {
        val ox = w * 0.50f
        val oy = h * 0.52f
        val r = minOf(w, h) * 0.34f
        canvas.drawCircle(ox, oy, r, stroke)

        val ax = ox - r
        val ay = oy
        val bx = ox + r
        val by = oy
        val angleRad = Math.toRadians(-125.0)
        val cx = ox + (r * cos(angleRad)).toFloat()
        val cy = oy + (r * sin(angleRad)).toFloat()

        canvas.drawLine(ax, ay, bx, by, stroke)
        canvas.drawLine(ax, ay, cx, cy, accent)
        canvas.drawLine(cx, cy, bx, by, accent)
        if (spec.showMarkings) {
            canvas.drawLine(ox, oy, cx, cy, dashed)
        }

        listOf(ox to oy, ax to ay, bx to by, cx to cy).forEach { (px, py) ->
            canvas.drawCircle(px, py, 3.6f, dot)
        }

        canvas.drawText(spec.labelAt(0, "O"), ox, oy + 18f, label)
        canvas.drawText(spec.labelAt(1, "A"), ax - 14f, ay + 5f, label)
        canvas.drawText(spec.labelAt(2, "B"), bx + 14f, by + 5f, label)
        canvas.drawText(spec.labelAt(3, "C"), cx - 10f, cy - 8f, label)

        val footerDim = listOf(spec.dimAt(0), spec.dimAt(1)).filter { it.isNotBlank() }.joinToString("  •  ")
        if (footerDim.isNotBlank()) {
            canvas.drawText(footerDim, w * 0.50f, h * 0.94f, dim)
        }
    }

    private fun drawParallelogram(
        canvas: Canvas,
        spec: GeometryFigureSpec,
        w: Float,
        h: Float,
        stroke: Paint,
        accent: Paint,
        dashed: Paint,
        dot: Paint,
        label: Paint,
        dim: Paint
    ) {
        val ax = w * 0.28f
        val ay = h * 0.24f
        val bx = w * 0.80f
        val by = h * 0.24f
        val cx = w * 0.70f
        val cy = h * 0.76f
        val dx = w * 0.18f
        val dy = h * 0.76f
        val ox = (ax + cx) / 2f
        val oy = (ay + cy) / 2f

        val path = Path().apply {
            moveTo(ax, ay)
            lineTo(bx, by)
            lineTo(cx, cy)
            lineTo(dx, dy)
            close()
        }
        canvas.drawPath(path, stroke)

        if (spec.showMarkings) {
            canvas.drawLine(ax, ay, cx, cy, dashed)
            canvas.drawLine(bx, by, dx, dy, dashed)
            canvas.drawCircle(ox, oy, 3.4f, dot)
            canvas.drawText(spec.labelAt(4, "O"), ox + 12f, oy - 4f, label)
        }

        listOf(ax to ay, bx to by, cx to cy, dx to dy).forEach { (px, py) ->
            canvas.drawCircle(px, py, 3.6f, dot)
        }

        canvas.drawText(spec.labelAt(0, "A"), ax - 10f, ay - 6f, label)
        canvas.drawText(spec.labelAt(1, "B"), bx + 12f, by - 6f, label)
        canvas.drawText(spec.labelAt(2, "C"), cx + 12f, cy + 16f, label)
        canvas.drawText(spec.labelAt(3, "D"), dx - 12f, dy + 16f, label)

        spec.dimAt(0).takeIf { it.isNotBlank() }?.let {
            canvas.drawText(it, (ax + bx) / 2f, ay - 8f, dim)
        }
        spec.dimAt(1).takeIf { it.isNotBlank() }?.let {
            canvas.drawText(it, (ax + dx) / 2f - 28f, (ay + dy) / 2f, dim)
        }
    }

    private fun drawCoordinatePlane(
        canvas: Canvas,
        spec: GeometryFigureSpec,
        w: Float,
        h: Float,
        grid: Paint,
        stroke: Paint,
        accent: Paint,
        dot: Paint,
        label: Paint,
        dim: Paint
    ) {
        val ox = w * 0.50f
        val oy = h * 0.52f
        val step = minOf(w, h) * 0.095f

        for (i in -4..4) {
            val gx = ox + i * step
            val gy = oy + i * step
            if (gx in (w * 0.10f)..(w * 0.90f)) {
                canvas.drawLine(gx, h * 0.10f, gx, h * 0.86f, grid)
            }
            if (gy in (h * 0.10f)..(h * 0.86f)) {
                canvas.drawLine(w * 0.10f, gy, w * 0.90f, gy, grid)
            }
        }

        // X and Y axes
        canvas.drawLine(w * 0.10f, oy, w * 0.90f, oy, stroke)
        canvas.drawLine(ox, h * 0.86f, ox, h * 0.10f, stroke)
        // Arrow heads
        canvas.drawLine(w * 0.87f, oy - 5f, w * 0.90f, oy, stroke)
        canvas.drawLine(w * 0.87f, oy + 5f, w * 0.90f, oy, stroke)
        canvas.drawLine(ox - 5f, h * 0.14f, ox, h * 0.10f, stroke)
        canvas.drawLine(ox + 5f, h * 0.14f, ox, h * 0.10f, stroke)

        // Points A(2, 2) and B(-2, -1) illustrative vector/line
        val ax = ox + 2f * step
        val ay = oy - 2f * step
        val bx = ox - 2f * step
        val by = oy + 1f * step
        canvas.drawLine(bx, by, ax, ay, accent)
        canvas.drawCircle(ox, oy, 3f, dot)
        canvas.drawCircle(ox + step, oy, 2.8f, dot)
        canvas.drawCircle(ox, oy - step, 2.8f, dot)
        canvas.drawCircle(ax, ay, 4f, dot)
        canvas.drawCircle(bx, by, 4f, dot)

        canvas.drawText(spec.labelAt(0, "O"), ox - 10f, oy + 14f, label)
        canvas.drawText(spec.labelAt(1, "I"), ox + step, oy + 15f, label)
        canvas.drawText(spec.labelAt(2, "J"), ox - 12f, oy - step + 4f, label)
        canvas.drawText(spec.labelAt(3, "A"), ax + 12f, ay - 4f, label)
        canvas.drawText(spec.labelAt(4, "B"), bx - 12f, by + 14f, label)

        val footerDim = listOf(spec.dimAt(0), spec.dimAt(1)).filter { it.isNotBlank() }.joinToString("  •  ")
        if (footerDim.isNotBlank()) {
            canvas.drawText(footerDim, w * 0.50f, h * 0.95f, dim)
        }
    }

    private fun drawParallelTransversal(
        canvas: Canvas,
        spec: GeometryFigureSpec,
        w: Float,
        h: Float,
        stroke: Paint,
        accent: Paint,
        dot: Paint,
        label: Paint,
        dim: Paint
    ) {
        val y1 = h * 0.34f
        val y2 = h * 0.68f
        canvas.drawLine(w * 0.12f, y1, w * 0.88f, y1, stroke)
        canvas.drawLine(w * 0.12f, y2, w * 0.88f, y2, stroke)
        // Transversal
        canvas.drawLine(w * 0.32f, h * 0.86f, w * 0.68f, h * 0.12f, accent)

        val ax = w * 0.57f
        val bx = w * 0.41f
        canvas.drawCircle(ax, y1, 3.6f, dot)
        canvas.drawCircle(bx, y2, 3.6f, dot)

        canvas.drawText("(${spec.labelAt(0, "d1")})", w * 0.84f, y1 - 8f, label)
        canvas.drawText("(${spec.labelAt(1, "d2")})", w * 0.84f, y2 - 8f, label)
        canvas.drawText("(${spec.labelAt(2, "Δ")})", w * 0.72f, h * 0.18f, label)
        canvas.drawText(spec.labelAt(3, "A"), ax - 14f, y1 - 8f, label)
        canvas.drawText(spec.labelAt(4, "B"), bx - 14f, y2 + 16f, label)

        val footerDim = listOf(spec.dimAt(0), spec.dimAt(1)).filter { it.isNotBlank() }.joinToString("  •  ")
        if (footerDim.isNotBlank()) {
            canvas.drawText(footerDim, w * 0.50f, h * 0.94f, dim)
        }
    }

    private data class AffineEquation(val label: String, val a: Float, val b: Float)

    private fun parseAffineEquation(raw: String, fallbackLabel: String): AffineEquation? {
        val cleaned = raw.replace(" ", "").replace("×", "").replace("*", "")
        if (cleaned.isBlank()) return null
        val parts = cleaned.split("=")
        val expr = (if (parts.size >= 2) parts.last() else parts.first())
            .replace("X", "x")
            .replace("−", "-")
        val eqLabel = if (parts.size >= 2) raw.trim() else "$fallbackLabel=$expr"
        if (expr.isBlank()) return null

        val xIndex = expr.indexOf('x')
        if (xIndex == -1) {
            val bVal = parseFractionOrFloat(expr) ?: return null
            return AffineEquation(eqLabel, 0f, bVal)
        }
        val aStr = expr.substring(0, xIndex)
        val aVal = when (aStr) {
            "", "+" -> 1f
            "-" -> -1f
            else -> parseFractionOrFloat(aStr) ?: return null
        }
        val bStr = expr.substring(xIndex + 1)
        val bVal = if (bStr.isBlank()) 0f else parseFractionOrFloat(bStr) ?: 0f
        return AffineEquation(eqLabel, aVal, bVal)
    }

    private fun parseFractionOrFloat(raw: String): Float? {
        val normalized = raw.replace(',', '.').trim()
        if (normalized.contains('/')) {
            val segs = normalized.split('/')
            val num = segs.getOrNull(0)?.toFloatOrNull() ?: return null
            val den = segs.getOrNull(1)?.toFloatOrNull()?.takeIf { it != 0f } ?: return null
            return num / den
        }
        return normalized.toFloatOrNull()
    }

    private fun drawLinearAffineFunction(
        canvas: Canvas,
        spec: GeometryFigureSpec,
        w: Float,
        h: Float,
        grid: Paint,
        stroke: Paint,
        accent: Paint,
        dashed: Paint,
        dot: Paint,
        label: Paint,
        dim: Paint
    ) {
        val leftBound = w * 0.10f
        val rightBound = w * 0.90f
        val topBound = h * 0.10f
        val bottomBound = h * 0.84f
        val ox = (leftBound + rightBound) / 2f
        val oy = (topBound + bottomBound) / 2f
        val rangeUnits = 5
        val step = minOf((rightBound - leftBound) / (rangeUnits * 2f), (bottomBound - topBound) / (rangeUnits * 2f))

        fun toScreenX(x: Float) = ox + x * step
        fun toScreenY(y: Float) = oy - y * step

        val tickLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#546E64")
            textSize = (h * 0.055f).coerceIn(8f, 13f)
            textAlign = Paint.Align.CENTER
        }

        for (i in -rangeUnits..rangeUnits) {
            val gx = toScreenX(i.toFloat())
            val gy = toScreenY(i.toFloat())
            if (gx in leftBound..rightBound) {
                canvas.drawLine(gx, topBound, gx, bottomBound, grid)
                if (i != 0 && i % 2 == 0) {
                    canvas.drawText(i.toString(), gx, oy + tickLabelPaint.textSize + 3f, tickLabelPaint)
                }
            }
            if (gy in topBound..bottomBound) {
                canvas.drawLine(leftBound, gy, rightBound, gy, grid)
                if (i != 0 && i % 2 == 0) {
                    canvas.drawText(i.toString(), ox - 11f, gy + 4f, tickLabelPaint)
                }
            }
        }

        // X & Y axes
        canvas.drawLine(leftBound, oy, rightBound, oy, stroke)
        canvas.drawLine(ox, bottomBound, ox, topBound, stroke)
        canvas.drawLine(rightBound - 6f, oy - 4f, rightBound, oy, stroke)
        canvas.drawLine(rightBound - 6f, oy + 4f, rightBound, oy, stroke)
        canvas.drawLine(ox - 4f, topBound + 6f, ox, topBound, stroke)
        canvas.drawLine(ox + 4f, topBound + 6f, ox, topBound, stroke)

        canvas.drawCircle(ox, oy, 2.8f, dot)
        canvas.drawText(spec.labelAt(0, "O"), ox - 9f, oy + 13f, label)
        canvas.drawText(spec.labelAt(1, "I"), toScreenX(1f), oy + 14f, label)
        canvas.drawText(spec.labelAt(2, "J"), ox - 11f, toScreenY(1f) + 4f, label)

        val rawParts = spec.dims.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val eqs = rawParts.mapIndexedNotNull { idx, raw ->
            parseAffineEquation(raw, if (idx == 0) "f(x)" else "g(x)")
        }.ifEmpty {
            listOf(AffineEquation("f(x)=2x-1", 2f, -1f))
        }.take(2)

        val secondLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1565C0")
            style = Paint.Style.STROKE
            strokeWidth = 2.4f
            strokeCap = Paint.Cap.ROUND
        }

        canvas.save()
        canvas.clipRect(leftBound, topBound, rightBound, bottomBound)

        eqs.forEachIndexed { idx, eq ->
            val paint = if (idx == 0) accent else secondLinePaint
            val xMin = -rangeUnits.toFloat() - 0.5f
            val xMax = rangeUnits.toFloat() + 0.5f
            val y1 = eq.a * xMin + eq.b
            val y2 = eq.a * xMax + eq.b
            canvas.drawLine(toScreenX(xMin), toScreenY(y1), toScreenX(xMax), toScreenY(y2), paint)

            if (spec.showMarkings) {
                // Y-intercept point (0, b)
                if (eq.b in (-rangeUnits.toFloat())..(rangeUnits.toFloat())) {
                    canvas.drawCircle(toScreenX(0f), toScreenY(eq.b), 3.8f, dot)
                }
                // Secondary integer point (1, a+b)
                val yAt1 = eq.a + eq.b
                if (yAt1 in (-rangeUnits.toFloat())..(rangeUnits.toFloat())) {
                    canvas.drawCircle(toScreenX(1f), toScreenY(yAt1), 3.4f, dot)
                }
            }
        }

        // Mark intersection of 2 lines if non-parallel and inside viewport
        if (eqs.size == 2 && spec.showMarkings) {
            val e1 = eqs[0]
            val e2 = eqs[1]
            val denom = e1.a - e2.a
            if (kotlin.math.abs(denom) > 0.001f) {
                val ix = (e2.b - e1.b) / denom
                val iy = e1.a * ix + e1.b
                if (ix in (-rangeUnits.toFloat())..(rangeUnits.toFloat()) &&
                    iy in (-rangeUnits.toFloat())..(rangeUnits.toFloat())
                ) {
                    val sx = toScreenX(ix)
                    val sy = toScreenY(iy)
                    canvas.drawLine(sx, oy, sx, sy, dashed)
                    canvas.drawLine(ox, sy, sx, sy, dashed)
                    canvas.drawCircle(sx, sy, 4.5f, dot)
                }
            }
        }
        canvas.restore()

        val legend = eqs.mapIndexed { idx, eq ->
            val tag = spec.labelAt(3 + idx, "(d${idx + 1})")
            "$tag: ${eq.label}"
        }.joinToString("   •   ")
        canvas.drawText(legend, w * 0.50f, h * 0.94f, dim)
    }

    private fun drawRegularPolygon(
        canvas: Canvas,
        spec: GeometryFigureSpec,
        w: Float,
        h: Float,
        stroke: Paint,
        accent: Paint,
        dashed: Paint,
        dot: Paint,
        label: Paint,
        dim: Paint
    ) {
        val nMatch = Regex("n\\s*=\\s*(\\d+)").find(spec.dims)
        val sides = (nMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 6).coerceIn(3, 8)
        val cx = w * 0.50f
        val cy = h * 0.48f
        val r = minOf(w, h) * 0.34f

        if (spec.showMarkings) {
            canvas.drawCircle(cx, cy, r, dashed)
        }

        val vertices = (0 until sides).map { i ->
            val angle = Math.toRadians(-90.0 + i * (360.0 / sides))
            (cx + (r * cos(angle)).toFloat()) to (cy + (r * sin(angle)).toFloat())
        }

        val path = Path().apply {
            vertices.forEachIndexed { idx, (vx, vy) ->
                if (idx == 0) moveTo(vx, vy) else lineTo(vx, vy)
            }
            close()
        }
        canvas.drawPath(path, stroke)

        if (spec.showMarkings) {
            // Draw center O and two central radii forming the central angle
            canvas.drawCircle(cx, cy, 3.4f, dot)
            canvas.drawText(spec.labelAt(0, "O"), cx, cy + 16f, label)
            canvas.drawLine(cx, cy, vertices[0].first, vertices[0].second, accent)
            canvas.drawLine(cx, cy, vertices[1].first, vertices[1].second, accent)
        }

        val defaultLetters = listOf("A", "B", "C", "D", "E", "F", "G", "H")
        vertices.forEachIndexed { idx, (vx, vy) ->
            canvas.drawCircle(vx, vy, 3.6f, dot)
            val dx = vx - cx
            val dy = vy - cy
            val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
            val lx = vx + (dx / len) * 15f
            val ly = vy + (dy / len) * 15f + 4f
            canvas.drawText(spec.labelAt(idx + 1, defaultLetters[idx]), lx, ly, label)
        }

        val centralAngle = 360 / sides
        val footer = listOf(spec.dims.takeIf { it.isNotBlank() }, "الزاوية المركزية = $centralAngle°")
            .filterNotNull()
            .joinToString("  •  ")
        canvas.drawText(footer, w * 0.50f, h * 0.94f, dim)
    }

    private fun drawPyramidOrCone(
        canvas: Canvas,
        spec: GeometryFigureSpec,
        w: Float,
        h: Float,
        stroke: Paint,
        accent: Paint,
        dashed: Paint,
        dot: Paint,
        label: Paint,
        dim: Paint
    ) {
        val isCone = spec.dims.contains("مخروط") || spec.dims.contains("cone", ignoreCase = true)
        val sx = w * 0.50f
        val sy = h * 0.14f
        val ox = w * 0.50f
        val oy = h * 0.72f

        if (isCone) {
            val rx = w * 0.25f
            val ry = h * 0.11f
            // Front visible arc + dashed back arc
            val oval = android.graphics.RectF(ox - rx, oy - ry, ox + rx, oy + ry)
            canvas.drawArc(oval, 0f, 180f, false, stroke)
            canvas.drawArc(oval, 180f, 180f, false, dashed)
            // Slant edges
            canvas.drawLine(sx, sy, ox - rx, oy, stroke)
            canvas.drawLine(sx, sy, ox + rx, oy, stroke)
            if (spec.showMarkings) {
                canvas.drawLine(sx, sy, ox, oy, dashed)
                canvas.drawLine(ox, oy, ox + rx, oy, accent)
                val sq = 10f
                canvas.drawLine(ox, oy - sq, ox + sq, oy - sq, accent)
                canvas.drawLine(ox + sq, oy - sq, ox + sq, oy, accent)
            }
            listOf(sx to sy, ox to oy, (ox + rx) to oy).forEach { (px, py) ->
                canvas.drawCircle(px, py, 3.5f, dot)
            }
            canvas.drawText(spec.labelAt(0, "S"), sx, sy - 6f, label)
            canvas.drawText(spec.labelAt(1, "O"), ox - 12f, oy + 6f, label)
            canvas.drawText(spec.labelAt(2, "A"), ox + rx + 14f, oy + 5f, label)
        } else {
            // Square-base regular pyramid SABCD
            val ax = w * 0.24f
            val ay = h * 0.78f
            val bx = w * 0.66f
            val by = h * 0.78f
            val cx = w * 0.78f
            val cy = h * 0.63f
            val dx = w * 0.36f
            val dy = h * 0.63f
            val centerX = (ax + cx) / 2f
            val centerY = (ay + cy) / 2f

            // Visible edges
            canvas.drawLine(ax, ay, bx, by, stroke)
            canvas.drawLine(bx, by, cx, cy, stroke)
            canvas.drawLine(sx, sy, ax, ay, stroke)
            canvas.drawLine(sx, sy, bx, by, stroke)
            canvas.drawLine(sx, sy, cx, cy, stroke)
            // Hidden edges
            canvas.drawLine(ax, ay, dx, dy, dashed)
            canvas.drawLine(dx, dy, cx, cy, dashed)
            canvas.drawLine(sx, sy, dx, dy, dashed)

            if (spec.showMarkings) {
                canvas.drawLine(sx, sy, centerX, centerY, accent)
                canvas.drawCircle(centerX, centerY, 3.2f, dot)
                val sq = 9f
                canvas.drawLine(centerX, centerY - sq, centerX + sq, centerY - sq, accent)
                canvas.drawLine(centerX + sq, centerY - sq, centerX + sq, centerY, accent)
                canvas.drawText(spec.labelAt(1, "O"), centerX - 12f, centerY + 12f, label)
            }
            listOf(sx to sy, ax to ay, bx to by, cx to cy, dx to dy).forEach { (px, py) ->
                canvas.drawCircle(px, py, 3.5f, dot)
            }
            canvas.drawText(spec.labelAt(0, "S"), sx, sy - 6f, label)
            canvas.drawText(spec.labelAt(2, "A"), ax - 12f, ay + 12f, label)
            canvas.drawText(spec.labelAt(3, "B"), bx + 12f, by + 12f, label)
            canvas.drawText(spec.labelAt(4, "C"), cx + 14f, cy + 4f, label)
            canvas.drawText(spec.labelAt(5, "D"), dx - 14f, dy - 2f, label)
        }

        if (spec.dims.isNotBlank()) {
            canvas.drawText(spec.dims, w * 0.50f, h * 0.94f, dim)
        }
    }

    private fun drawStatChart(
        canvas: Canvas,
        spec: GeometryFigureSpec,
        w: Float,
        h: Float,
        grid: Paint,
        stroke: Paint,
        accent: Paint,
        dot: Paint,
        label: Paint,
        dim: Paint
    ) {
        val rawLabels = spec.labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val rawDims = spec.dims.split(",").map { it.trim() }.filter { it.isNotEmpty() }

        val firstStyle = rawDims.firstOrNull()?.let { token ->
            StatChartStyle.entries.firstOrNull { it.code.equals(token, ignoreCase = true) }
        }
        val style = firstStyle ?: StatChartStyle.BAR
        val titleToken = rawDims.firstOrNull { it.startsWith("TITLE=", ignoreCase = true) }
            ?.substringAfter("=")
            ?.trim()
            .orEmpty()
        val counts = rawDims
            .drop(if (firstStyle != null) 1 else 0)
            .filterNot { it.startsWith("TITLE=", ignoreCase = true) }
            .mapNotNull { it.toIntOrNull()?.coerceAtLeast(0) }

        val pairCount = minOf(rawLabels.size, counts.size).coerceAtLeast(1)
        val entries = (0 until pairCount).map { idx ->
            (rawLabels.getOrNull(idx) ?: "${idx + 1}") to (counts.getOrNull(idx) ?: (idx + 2))
        }
        val total = entries.sumOf { it.second }.coerceAtLeast(1)

        if (titleToken.isNotBlank()) {
            canvas.drawText(titleToken, w * 0.50f, h * 0.11f, label)
        }

        val palette = listOf(
            Color.parseColor("#0B4F39"),
            Color.parseColor("#D9820B"),
            Color.parseColor("#1B7A58"),
            Color.parseColor("#2B6CB0"),
            Color.parseColor("#9C4221"),
            Color.parseColor("#6B46C1"),
            Color.parseColor("#0D9488")
        )

        if (style == StatChartStyle.PIE) {
            val cx = w * 0.36f
            val cy = h * 0.54f
            val radius = minOf(w * 0.25f, h * 0.32f)
            val oval = android.graphics.RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.FILL }
            val sepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                this.style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            val legendPaint = Paint(label).apply {
                textAlign = Paint.Align.LEFT
                textSize = (h * 0.068f).coerceIn(10f, 15f)
            }
            var startAngle = -90f
            entries.forEachIndexed { idx, (lbl, cnt) ->
                val sweep = (cnt * 360f) / total.toFloat()
                fillPaint.color = palette[idx % palette.size]
                canvas.drawArc(oval, startAngle, sweep, true, fillPaint)
                canvas.drawArc(oval, startAngle, sweep, true, sepPaint)

                if (idx < 6) {
                    val ly = h * 0.24f + idx * (h * 0.11f)
                    val lx = w * 0.68f
                    canvas.drawRect(lx - 14f, ly - 9f, lx - 2f, ly + 3f, fillPaint)
                    val pct = (cnt * 100) / total
                    val deg = ((cnt * 360.0) / total).toInt()
                    val legendText = if (spec.showMarkings) "$lbl ($pct% • $deg°)" else "$lbl ($cnt)"
                    canvas.drawText(legendText, lx + 4f, ly + 2f, legendPaint)
                }
                startAngle += sweep
            }
            canvas.drawCircle(cx, cy, radius, stroke)
            return
        }

        // Cartesian plot area for BAR or POLYGON
        val left = w * 0.14f
        val right = w * 0.92f
        val bottom = h * 0.79f
        val top = h * 0.20f
        val chartW = (right - left).coerceAtLeast(40f)
        val chartH = (bottom - top).coerceAtLeast(40f)
        val maxVal = (entries.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

        // Horizontal gridlines
        for (step in 1..4) {
            val gy = bottom - chartH * (step / 4f)
            canvas.drawLine(left, gy, right, gy, grid)
            val tickVal = ((maxVal * step) / 4f).toInt()
            canvas.drawText(tickVal.toString(), left - 14f, gy + 4f, dim)
        }
        // Axes
        canvas.drawLine(left, top, left, bottom, stroke)
        canvas.drawLine(left, bottom, right, bottom, stroke)

        val slotW = chartW / entries.size.toFloat()
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.FILL }
        val points = mutableListOf<Pair<Float, Float>>()

        entries.forEachIndexed { idx, (lbl, cnt) ->
            val ratio = cnt.toFloat() / maxVal.toFloat()
            val cx = left + slotW * (idx + 0.5f)
            val cy = bottom - chartH * ratio
            points.add(cx to cy)

            if (style == StatChartStyle.BAR) {
                val barHalfW = (slotW * 0.30f).coerceIn(6f, 28f)
                fillPaint.color = palette[idx % palette.size]
                canvas.drawRect(cx - barHalfW, cy, cx + barHalfW, bottom, fillPaint)
                canvas.drawRect(cx - barHalfW, cy, cx + barHalfW, bottom, stroke)
            }

            if (spec.showMarkings) {
                canvas.drawText(cnt.toString(), cx, cy - 8f, dim)
            }
            val shortLbl = if (lbl.length > 8) lbl.take(7) + "…" else lbl
            canvas.drawText(shortLbl, cx, bottom + 18f, label)
        }

        if (style == StatChartStyle.POLYGON && points.size >= 2) {
            for (i in 0 until points.lastIndex) {
                canvas.drawLine(
                    points[i].first,
                    points[i].second,
                    points[i + 1].first,
                    points[i + 1].second,
                    accent
                )
            }
            points.forEach { (px, py) ->
                canvas.drawCircle(px, py, 4.5f, dot)
            }
        }
    }
}
