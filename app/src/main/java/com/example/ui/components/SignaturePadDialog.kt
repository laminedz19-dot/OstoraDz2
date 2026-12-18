package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.SignatureHelper

@Composable
fun SignaturePreviewCanvas(
    serializedSignature: String,
    modifier: Modifier = Modifier,
    inkColor: Color = Color(0xFF0A3668)
) {
    val strokes = remember(serializedSignature) { SignatureHelper.decodeStrokes(serializedSignature) }
    Canvas(modifier = modifier) {
        val padX = size.width * 0.06f
        val padY = size.height * 0.12f
        val drawW = (size.width - padX * 2f).coerceAtLeast(1f)
        val drawH = (size.height - padY * 2f).coerceAtLeast(1f)
        strokes.forEach { pts ->
            if (pts.size >= 2) {
                val path = Path()
                path.moveTo(padX + pts.first().first * drawW, padY + pts.first().second * drawH)
                for (i in 1 until pts.size) {
                    path.lineTo(padX + pts[i].first * drawW, padY + pts[i].second * drawH)
                }
                drawPath(
                    path = path,
                    color = inkColor,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
fun SignaturePadDialog(
    initialSerialized: String,
    onDismiss: () -> Unit,
    onSaveSignature: (String) -> Unit
) {
    val completedStrokes = remember(initialSerialized) {
        mutableStateListOf<List<Pair<Float, Float>>>().apply {
            addAll(SignatureHelper.decodeStrokes(initialSerialized))
        }
    }
    var activeStroke by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Draw,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "التوقيع الإلكتروني الرسمي للأستاذ(ة)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ارسم توقيعك بإصبعك ليُدرج تلقائياً في المذكرات والكشوف (PDF / Word).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFAFDFB),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (completedStrokes.isEmpty() && activeStroke.isEmpty()) {
                            Text(
                                text = "وقّع هنا...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF7D938B),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Transparent)
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { offset: Offset ->
                                            val w = size.width.coerceAtLeast(1).toFloat()
                                            val h = size.height.coerceAtLeast(1).toFloat()
                                            val pt = (offset.x / w).coerceIn(0f, 1f) to (offset.y / h).coerceIn(0f, 1f)
                                            activeStroke = listOf(pt)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val w = size.width.coerceAtLeast(1).toFloat()
                                            val h = size.height.coerceAtLeast(1).toFloat()
                                            val pt = (change.position.x / w).coerceIn(0f, 1f) to
                                                (change.position.y / h).coerceIn(0f, 1f)
                                            activeStroke = activeStroke + pt
                                        },
                                        onDragEnd = {
                                            if (activeStroke.size >= 2) {
                                                completedStrokes.add(activeStroke)
                                            }
                                            activeStroke = emptyList()
                                        },
                                        onDragCancel = {
                                            activeStroke = emptyList()
                                        }
                                    )
                                }
                                .testTag("signature_canvas")
                        ) {
                            val drawStrokes: (List<Pair<Float, Float>>) -> Unit = { pts ->
                                if (pts.size >= 2) {
                                    val path = Path()
                                    path.moveTo(pts.first().first * size.width, pts.first().second * size.height)
                                    for (i in 1 until pts.size) {
                                        path.lineTo(pts[i].first * size.width, pts[i].second * size.height)
                                    }
                                    drawPath(
                                        path = path,
                                        color = Color(0xFF0A3668),
                                        style = Stroke(width = 3.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                            }
                            completedStrokes.forEach(drawStrokes)
                            drawStrokes(activeStroke)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (completedStrokes.isNotEmpty()) {
                                completedStrokes.removeAt(completedStrokes.lastIndex)
                            }
                        },
                        enabled = completedStrokes.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تراجع")
                    }
                    OutlinedButton(
                        onClick = {
                            completedStrokes.clear()
                            activeStroke = emptyList()
                        },
                        enabled = completedStrokes.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مسح الكل")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("إلغاء")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSaveSignature(SignatureHelper.encodeStrokes(completedStrokes.toList()))
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("save_signature_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ التوقيع")
                    }
                }
            }
        }
    }
}
