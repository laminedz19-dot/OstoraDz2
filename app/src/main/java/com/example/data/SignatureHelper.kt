package com.example.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path

/**
 * Serializes, decodes, and renders a teacher's digital ink signature from normalized [0..1] strokes.
 */
object SignatureHelper {

    fun encodeStrokes(strokes: List<List<Pair<Float, Float>>>): String {
        return strokes
            .filter { it.size >= 2 }
            .take(40)
            .joinToString("|") { stroke ->
                stroke.take(250).joinToString(";") { (x, y) ->
                    val cx = x.coerceIn(0f, 1f)
                    val cy = y.coerceIn(0f, 1f)
                    "${((cx * 1000f).toInt() / 1000f)},${((cy * 1000f).toInt() / 1000f)}"
                }
            }
    }

    fun decodeStrokes(raw: String): List<List<Pair<Float, Float>>> {
        if (raw.isBlank()) return emptyList()
        return raw.split("|")
            .mapNotNull { strokeStr ->
                val pts = strokeStr.split(";")
                    .mapNotNull { ptStr ->
                        val xy = ptStr.split(",")
                        if (xy.size != 2) return@mapNotNull null
                        val x = xy[0].toFloatOrNull() ?: return@mapNotNull null
                        val y = xy[1].toFloatOrNull() ?: return@mapNotNull null
                        x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
                    }
                if (pts.size >= 2) pts else null
            }
    }

    fun renderSignatureBitmap(
        raw: String,
        widthPx: Int = 360,
        heightPx: Int = 120,
        inkColor: Int = Color.parseColor("#0A3668")
    ): Bitmap? {
        val strokes = decodeStrokes(raw)
        if (strokes.isEmpty()) return null
        val safeW = widthPx.coerceIn(80, 1200)
        val safeH = heightPx.coerceIn(40, 600)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.STROKE
            strokeWidth = (safeH * 0.055f).coerceIn(2.6f, 7f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val padX = safeW * 0.06f
        val padY = safeH * 0.10f
        val drawW = (safeW - padX * 2f).coerceAtLeast(1f)
        val drawH = (safeH - padY * 2f).coerceAtLeast(1f)

        strokes.forEach { pts ->
            val path = Path()
            val first = pts.first()
            path.moveTo(padX + first.first * drawW, padY + first.second * drawH)
            for (i in 1 until pts.size) {
                val p = pts[i]
                path.lineTo(padX + p.first * drawW, padY + p.second * drawH)
            }
            canvas.drawPath(path, paint)
        }
        return bitmap
    }
}
