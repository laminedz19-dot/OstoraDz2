package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AcademicTerm
import com.example.data.MathLevel
import com.example.data.StudentGrade
import com.example.data.StudentTermComparison
import com.example.data.TeacherProfile
import com.example.data.WordDocxExportHelper
import com.example.ui.AiGenerationState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TermComparisonSection(
    grades: List<StudentGrade>,
    profile: TeacherProfile?,
    aiState: AiGenerationState = AiGenerationState.Idle,
    onGenerateRemediation: (String, MathLevel, AcademicTerm, List<StudentGrade>, String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedClass by remember { mutableStateOf<String?>(null) }
    var trendFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Improved, 2 = Declined

    val availableClasses = remember(grades) {
        grades.map { it.classGroup }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val scopedGrades = remember(grades, selectedClass) {
        grades.filter { selectedClass == null || it.classGroup == selectedClass }
    }

    val termStats = remember(scopedGrades) {
        AcademicTerm.entries.map { term ->
            val list = scopedGrades.filter { it.term == term.code }
            val avgs = list.map { it.computeTermAverage() }
            val mean = if (avgs.isEmpty()) null else avgs.average()
            val passRate = if (avgs.isEmpty()) null else (avgs.count { it >= 10.0 } * 100) / avgs.size
            Triple(term, mean, passRate)
        }
    }

    val comparisons = remember(scopedGrades) {
        scopedGrades
            .groupBy { "${it.studentName.trim().lowercase(Locale.ROOT)}|${it.classGroup.trim().lowercase(Locale.ROOT)}" }
            .values
            .mapNotNull { entries ->
                val sample = entries.firstOrNull() ?: return@mapNotNull null
                val t1 = entries.firstOrNull { it.term == AcademicTerm.T1.code }?.computeTermAverage()
                val t2 = entries.firstOrNull { it.term == AcademicTerm.T2.code }?.computeTermAverage()
                val t3 = entries.firstOrNull { it.term == AcademicTerm.T3.code }?.computeTermAverage()
                StudentTermComparison(
                    studentName = sample.studentName,
                    classGroup = sample.classGroup,
                    level = sample.level,
                    t1Avg = t1,
                    t2Avg = t2,
                    t3Avg = t3
                )
            }
            .sortedByDescending { it.latestDelta ?: it.latestAvg }
    }

    val improvedCount = remember(comparisons) { comparisons.count { (it.latestDelta ?: 0.0) > 0.25 } }
    val declinedItems = remember(comparisons) { comparisons.filter { (it.latestDelta ?: 0.0) < -0.25 } }
    val stableCount = remember(comparisons, improvedCount, declinedItems) {
        (comparisons.size - improvedCount - declinedItems.size).coerceAtLeast(0)
    }

    val displayedComparisons = remember(comparisons, trendFilter) {
        when (trendFilter) {
            1 -> comparisons.filter { (it.latestDelta ?: 0.0) > 0.25 }
            2 -> comparisons.filter { (it.latestDelta ?: 0.0) < -0.25 }
            else -> comparisons
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("term_comparison_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (availableClasses.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedClass == null,
                            onClick = { selectedClass = null },
                            label = { Text("كل الأقسام") }
                        )
                    }
                    items(availableClasses) { cls ->
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = { selectedClass = if (selectedClass == cls) null else cls },
                            label = { Text(cls) }
                        )
                    }
                }
            }
        }

        // Tri-term grouped visual chart & summary card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "مقارنة الفصول الثلاثة — ${selectedClass ?: "جميع الأقسام"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        termStats.forEach { (term, mean, passRate) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = term.arabicLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = mean?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = passRate?.let { "نجاح $it%" } ?: "بدون بيانات",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    TriTermBarAndTrendChart(
                        termStats = termStats,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("$improvedCount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("متحسنون (+)", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("${declinedItems.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("متراجعون (-)", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("$stableCount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("مستقرون", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    if (comparisons.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                WordDocxExportHelper.exportAndShareTermComparisonDocx(
                                    context = context,
                                    classLabel = selectedClass ?: "جميع الأقسام",
                                    comparisons = comparisons,
                                    profile = profile
                                ).onFailure { onMessage("تعذر تصدير مقارنة الفصول Word: ${it.localizedMessage}") }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_term_comparison_word_btn")
                        ) {
                            Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تصدير مقارنة الفصول الثلاثة (Word)")
                        }
                    }
                }
            }
        }

        if (declinedItems.isNotEmpty()) {
            item {
                val isLoadingAi = aiState is AiGenerationState.Loading
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "رصد التراجع الفصلي (${declinedItems.size} تلاميذ)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = declinedItems.take(5).joinToString(" • ") {
                                "${it.studentName} (${String.format(Locale.US, "%.2f", it.latestDelta ?: 0.0)})"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(
                            onClick = {
                                val declinedNames = declinedItems.map { it.studentName.trim().lowercase(Locale.ROOT) }.toSet()
                                val targetGrades = scopedGrades.filter {
                                    it.studentName.trim().lowercase(Locale.ROOT) in declinedNames
                                }
                                val sampleLevel = MathLevel.fromCode(declinedItems.first().level)
                                val latestTerm = when {
                                    scopedGrades.any { it.term == AcademicTerm.T3.code } -> AcademicTerm.T3
                                    scopedGrades.any { it.term == AcademicTerm.T2.code } -> AcademicTerm.T2
                                    else -> AcademicTerm.T1
                                }
                                onGenerateRemediation(
                                    selectedClass ?: "جميع الأقسام",
                                    sampleLevel,
                                    latestTerm,
                                    targetGrades,
                                    "معالجة التراجع المسجل بين الفصول في الكفاءات الأساسية للرياضيات"
                                )
                            },
                            enabled = !isLoadingAi,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("declined_remediation_ai_btn")
                        ) {
                            if (isLoadingAi) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("جارٍ إعداد خطة الدعم...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("خطة دعم ذكية للمتراجعين")
                            }
                        }
                    }
                }
            }
        }

        // Trend filter chips
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = trendFilter == 0,
                    onClick = { trendFilter = 0 },
                    label = { Text("الكل (${comparisons.size})") }
                )
                FilterChip(
                    selected = trendFilter == 1,
                    onClick = { trendFilter = 1 },
                    label = { Text("المتحسنون ($improvedCount)") }
                )
                FilterChip(
                    selected = trendFilter == 2,
                    onClick = { trendFilter = 2 },
                    label = { Text("المتراجعون (${declinedItems.size})") }
                )
            }
        }

        if (displayedComparisons.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (grades.isEmpty()) {
                            "أضف نقاط التلاميذ في الفصل الأول والفصل الثاني لتظهر مقارنة التطوّر هنا تلقائياً."
                        } else {
                            "لا توجد نتائج مطابقة للفلتر المحدد حالياً."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    )
                }
            }
        } else {
            items(displayedComparisons, key = { "${it.studentName}_${it.classGroup}" }) { item ->
                val delta = item.latestDelta
                val isImproved = delta != null && delta > 0.25
                val isDeclined = delta != null && delta < -0.25
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.studentName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${item.classGroup} • ${MathLevel.fromCode(item.level).shortLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (delta != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = when {
                                        isImproved -> MaterialTheme.colorScheme.primaryContainer
                                        isDeclined -> MaterialTheme.colorScheme.errorContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                isImproved -> Icons.Rounded.TrendingUp
                                                isDeclined -> Icons.Rounded.TrendingDown
                                                else -> Icons.Rounded.TrendingFlat
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = (if (delta > 0) "+" else "") + String.format(Locale.US, "%.2f", delta),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TermMiniPill("ف1", item.t1Avg, Modifier.weight(1f))
                            TermMiniPill("ف2", item.t2Avg, Modifier.weight(1f))
                            TermMiniPill("ف3", item.t3Avg, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TermMiniPill(label: String, value: Double?, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun TriTermBarAndTrendChart(
    termStats: List<Triple<AcademicTerm, Double?, Int?>>,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val passColor = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val w = size.width
            val h = size.height
            val slotW = w / 3f
            val barW = (slotW * 0.24f).coerceAtLeast(18f)
            val points = mutableListOf<Offset>()

            termStats.forEachIndexed { idx, (_, mean, passRate) ->
                val centerX = slotW * idx + slotW / 2f
                // Background rail
                drawRoundRect(
                    color = trackColor.copy(alpha = 0.45f),
                    topLeft = Offset(centerX - barW - 4f, 6f),
                    size = Size(barW, h - 12f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = trackColor.copy(alpha = 0.45f),
                    topLeft = Offset(centerX + 4f, 6f),
                    size = Size(barW, h - 12f),
                    cornerRadius = CornerRadius(6f, 6f)
                )

                val meanRatio = ((mean ?: 0.0) / 20.0).toFloat().coerceIn(0f, 1f)
                val meanH = ((h - 16f) * meanRatio).coerceAtLeast(if (mean != null) 6f else 0f)
                if (mean != null) {
                    val topY = h - 6f - meanH
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(centerX - barW - 4f, topY),
                        size = Size(barW, meanH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    points.add(Offset(centerX - barW / 2f - 4f, topY))
                }

                val passRatio = ((passRate ?: 0) / 100f).coerceIn(0f, 1f)
                val passH = ((h - 16f) * passRatio).coerceAtLeast(if (passRate != null) 6f else 0f)
                if (passRate != null) {
                    drawRoundRect(
                        color = passColor,
                        topLeft = Offset(centerX + 4f, h - 6f - passH),
                        size = Size(barW, passH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }

            if (points.size >= 2) {
                val path = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        lineTo(points[i].x, points[i].y)
                    }
                }
                drawPath(
                    path = path,
                    color = Color(0xFFB87B14),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
                points.forEach { pt ->
                    drawCircle(color = Color(0xFFB87B14), radius = 5.5f, center = pt)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "■ المعدل /20   ■ نسبة النجاح %   ● منحنى التطوّر",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
