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
}
