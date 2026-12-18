package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.ExerciseItem
import com.example.data.GeometryFigureSpec
import com.example.data.GeometryShapeType
import com.example.data.MathLevel
import com.example.data.MisconceptionsAndStatsCatalog
import com.example.data.StatChartStyle
import com.example.ui.components.GeometryFigureCanvas
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatisticsLabSection(
    onCreateAssessmentWithChart: (AssessmentDoc) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedPresetId by remember { mutableStateOf(MisconceptionsAndStatsCatalog.statPresets[1].id) }
    var chartTitle by remember { mutableStateOf("توزيع نقاط فرض الرياضيات") }
    var rawInput by remember { mutableStateOf(MisconceptionsAndStatsCatalog.statPresets[1].rawPairs) }
    var chartStyle by remember { mutableStateOf(StatChartStyle.BAR) }
    var selectedLevel by remember { mutableStateOf(MathLevel.AM3) }

    val entries = remember(rawInput) { MisconceptionsAndStatsCatalog.parseEntries(rawInput) }
    val summary = remember(entries) { MisconceptionsAndStatsCatalog.computeStats(entries) }

    val figureToken = remember(chartStyle, chartTitle, entries) {
        if (entries.isEmpty()) ""
        else MisconceptionsAndStatsCatalog.buildStatFigureToken(chartStyle, chartTitle, entries)
    }

    val previewSpec = remember(chartStyle, chartTitle, entries) {
        val labelsStr = entries.joinToString(",") { it.label.replace(",", " ") }
            .ifBlank { "A,B,C" }
        val countsStr = if (entries.isEmpty()) "4,7,5" else entries.joinToString(",") { it.count.toString() }
        val safeTitle = chartTitle.replace(",", " ").replace("|", " ").trim()
        GeometryFigureSpec(
            type = GeometryShapeType.STAT_CHART,
            labels = labelsStr,
            dims = "${chartStyle.code},$countsStr,TITLE=$safeTitle",
            showMarkings = true
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("statistics_lab_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "مختبر الإحصاء والتمثيلات البيانية (1م–4م)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ارسم الأعمدة والمخطط الدائري والمضلع التكراري مع الحساب الآلي للتكرارات والمؤشرات.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = "نماذج جاهزة من المنهاج:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MisconceptionsAndStatsCatalog.statPresets) { preset ->
                        FilterChip(
                            selected = selectedPresetId == preset.id,
                            onClick = {
                                selectedPresetId = preset.id
                                chartTitle = preset.title.substringAfter("— ").trim()
                                rawInput = preset.rawPairs
                                chartStyle = preset.defaultStyle
                                selectedLevel = preset.level
                            },
                            label = { Text(preset.title, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = chartTitle,
                    onValueChange = { chartTitle = it.take(80) },
                    label = { Text("عنوان التمثيل البياني") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = rawInput,
                    onValueChange = { rawInput = it.take(400) },
                    label = { Text("البيانات (الفئة أو القيمة : التكرار)") },
                    supportingText = { Text("مثال: [0-8[:4, [8-10[:6, [10-12[:10 أو 8:3, 10:6, 12:9") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stat_lab_data_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatChartStyle.entries.forEach { style ->
                        FilterChip(
                            selected = chartStyle == style,
                            onClick = { chartStyle = style },
                            label = { Text(style.arabicLabel) }
                        )
                    }
                }

                // Live Chart Preview Canvas
                GeometryFigureCanvas(
                    spec = previewSpec,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                )

                if (summary != null) {
                    // Key KPIs Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatKpiBox(
                            modifier = Modifier.weight(1f),
                            label = "التكرار الكلي N",
                            value = "${summary.totalCount}"
                        )
                        StatKpiBox(
                            modifier = Modifier.weight(1f),
                            label = "الوسط الحسابي",
                            value = summary.mean?.let { String.format(Locale.US, "%.2f", it) } ?: "—"
                        )
                        StatKpiBox(
                            modifier = Modifier.weight(1f),
                            label = "الوسيط",
                            value = summary.medianLabel
                        )
                    }

                    // Statistical Table
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("الفئة/القيمة", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f))
                                Text("ت", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(0.6f))
                                Text("ت.م.ص", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(0.7f))
                                Text("نسبة %", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(0.8f))
                                Text("الزاوية", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                            }
                            HorizontalDivider()
                            summary.rows.forEach { row ->
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(row.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.3f))
                                    Text("${row.count}", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.weight(0.6f))
                                    Text("${row.cumulativeUp}", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.weight(0.7f))
                                    Text(String.format(Locale.US, "%.1f%%", row.relativeFreqPercent), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.weight(0.8f))
                                    Text(String.format(Locale.US, "%.0f°", row.sectorAngleDeg), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                                }
                            }
                        }
                    }

                    // Step-by-step pedagogical explanation
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "خطوات الحل النموذجي:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            summary.stepsExplanation.forEach { line ->
                                Text(text = line, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val doc = AssessmentDoc(
                                    title = "تمرين إحصاء: $chartTitle",
                                    docType = AssessmentType.SUPPORT_SERIES.code,
                                    level = selectedLevel.code,
                                    durationLabel = "30 دقيقة",
                                    totalPoints = 8L,
                                    exercises = listOf(
                                        ExerciseItem(
                                            title = "التمرين (تنظيم ومعالجة معطيات)",
                                            points = 8L,
                                            statement = buildString {
                                                append("يمثّل المخطط المرفق معطيات: $chartTitle.\n")
                                                append("$figureToken\n\n")
                                                append("1) أنقل وأتمم جدول التكرارات والتكرارات المجمّعة الصاعدة والتواترات.\n")
                                                append("2) احسب الوسط الحسابي والوسيط والمنوال لهذه السلسلة.")
                                            },
                                            solution = summary.stepsExplanation.joinToString("\n")
                                        )
                                    )
                                )
                                onCreateAssessmentWithChart(doc)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("insert_stat_chart_assessment_button")
                        ) {
                            Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إدراج الرسم في تمرين")
                        }

                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("OstoraDz Chart Token", figureToken))
                                onMessage("تم نسخ رمز الرسم البياني — الصقه داخل أي مذكرة أو فرض")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("نسخ رمز الرسم")
                        }
                    }
                } else {
                    Text(
                        text = "أدخل أزواجاً بصيغة (الاسم : العدد) مفصولة بفاصلة لعرض الرسم والنتائج.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun StatKpiBox(
    modifier: Modifier = Modifier,
    label: String,
    value: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
