package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.GeometryFigureRenderer
import com.example.data.GeometryFigureSpec
import com.example.data.GeometryShapeType

@Composable
fun GeometryFigureCanvas(
    spec: GeometryFigureSpec,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawIntoCanvas { composeCanvas ->
            GeometryFigureRenderer.draw(
                canvas = composeCanvas.nativeCanvas,
                spec = spec,
                left = 0f,
                top = 0f,
                width = size.width,
                height = size.height
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeometrySketcherDialog(
    onDismiss: () -> Unit,
    onInsertFigureToken: (String) -> Unit
) {
    var selectedType by remember { mutableStateOf(GeometryShapeType.RIGHT_TRIANGLE) }
    var labels by remember(selectedType) { mutableStateOf(selectedType.defaultLabels) }
    var dims by remember(selectedType) { mutableStateOf(selectedType.defaultDims) }
    var showMarkings by remember { mutableStateOf(true) }

    val spec = remember(selectedType, labels, dims, showMarkings) {
        GeometryFigureSpec(
            type = selectedType,
            labels = labels.ifBlank { selectedType.defaultLabels },
            dims = dims,
            showMarkings = showMarkings
        )
    }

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
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Architecture,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "مرسم الأشكال الهندسية المدمج",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "يُعرض الشكل تلقائياً داخل المعاينة وملف PDF",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GeometryShapeType.entries.forEach { shape ->
                        FilterChip(
                            selected = selectedType == shape,
                            onClick = { selectedType = shape },
                            label = { Text(shape.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // Live crisp vector preview
                GeometryFigureCanvas(
                    spec = spec,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .testTag("geometry_preview_canvas")
                )

                // Smart contextual presets for functions, polygons, and 3D solids
                val presets: List<Pair<String, String>> = when (selectedType) {
                    GeometryShapeType.LINEAR_AFFINE_FUNC -> listOf(
                        "دالة خطية" to "f(x)=2x",
                        "دالة تآلفية" to "f(x)=2x-1",
                        "تقاطع دالتين" to "f(x)=2x-1,g(x)=-x+2",
                        "دالة متناقصة" to "f(x)=-1.5x+3"
                    )
                    GeometryShapeType.REGULAR_POLYGON -> listOf(
                        "مثلث متقايس" to "n=3,R=4cm",
                        "مربع" to "n=4,R=4cm",
                        "خماسي منتظم" to "n=5,R=4cm",
                        "سداسي منتظم" to "n=6,R=4cm"
                    )
                    GeometryShapeType.PYRAMID_CONE -> listOf(
                        "هرم منتظم" to "SO=8cm,AB=6cm,هرم",
                        "مخروط دوران" to "SO=9cm,OA=4cm,مخروط"
                    )
                    else -> emptyList()
                }
                if (presets.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEach { (title, presetDims) ->
                            FilterChip(
                                selected = dims == presetDims,
                                onClick = { dims = presetDims },
                                label = { Text(title, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = labels,
                    onValueChange = { labels = it },
                    label = { Text("تسمية الرؤوس والنقاط (مفصولة بفاصلة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val dimsLabel = when (selectedType) {
                    GeometryShapeType.LINEAR_AFFINE_FUNC -> "عبارة الدالة أو الدالتين (مثلاً: f(x)=2x-1,g(x)=-x+2)"
                    GeometryShapeType.REGULAR_POLYGON -> "عدد الأضلاع والمعطيات (مثلاً: n=6,R=4cm)"
                    GeometryShapeType.PYRAMID_CONE -> "الأبعاد ونوع المجسم (اكتب «هرم» أو «مخروط»)"
                    else -> "الأطوال والمعطيات (مثلاً: AB=6cm,BC=8cm)"
                }
                OutlinedTextField(
                    value = dims,
                    onValueChange = { dims = it },
                    label = { Text(dimsLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "إظهار الترميز الهندسي (زاوية قائمة / توازي / أقطار)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = showMarkings,
                        onCheckedChange = { showMarkings = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("إلغاء")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onInsertFigureToken(spec.toToken()) },
                        modifier = Modifier.testTag("insert_geometry_figure_btn")
                    ) {
                        Text("إدراج الشكل الهندسي")
                    }
                }
            }
        }
    }
}
