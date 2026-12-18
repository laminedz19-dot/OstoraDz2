package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.NoqtaClassAnalytics
import com.example.data.NoqtaIssueSeverity
import com.example.data.NoqtaRemarkTone
import com.example.data.StudentGrade

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoqtaAuditAndRemarksTab(
    analytics: NoqtaClassAnalytics,
    grades: List<StudentGrade>,
    selectedTone: NoqtaRemarkTone,
    onSelectTone: (NoqtaRemarkTone) -> Unit,
    onApplyRemarksAll: () -> Unit,
    onApplyRemarksMissingOnly: () -> Unit,
    onCopyRaqmanaText: () -> Unit,
    onExportExcel: () -> Unit,
    onExportCsv: () -> Unit,
    onFixStudent: (StudentGrade) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("noqta_audit_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Remark Tone & Auto-Insertion Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "إدراج التقديرات والملاحظات تلقائياً",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "اختر صيغة التقديرات الجاهزة لنظام الرقمنة وكشوف النقاط",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NoqtaRemarkTone.entries.forEach { tone ->
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { onSelectTone(tone) },
                                label = { Text(tone.arabicLabel) },
                                modifier = Modifier.testTag("noqta_tone_${tone.code}")
                            )
                        }
                    }

                    // Sample preview box
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "معاينة أسلوب «${selectedTone.arabicLabel}»:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text("• 16.5/20 ← ${selectedTone.generate(16.5)}", style = MaterialTheme.typography.bodySmall)
                            Text("• 12.0/20 ← ${selectedTone.generate(12.0)}", style = MaterialTheme.typography.bodySmall)
                            Text("• 08.5/20 ← ${selectedTone.generate(8.5)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onApplyRemarksAll,
                            enabled = grades.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("noqta_apply_remarks_all_btn")
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تطبيق على الكل", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = onApplyRemarksMissingOnly,
                            enabled = grades.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("noqta_apply_remarks_missing_btn")
                        ) {
                            Text("الناقصة فقط", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCopyRaqmanaText,
                            enabled = grades.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("نسخ", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = onExportExcel,
                            enabled = grades.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1.1f)
                        ) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Excel (.xlsx)", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = onExportCsv,
                            enabled = grades.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV الرقمنة", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Audit Summary Banner
        item {
            val allClean = analytics.issues.isEmpty()
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = when {
                    allClean -> Color(0xFFE6F4EE)
                    analytics.errorCount > 0 -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    else -> Color(0xFFFFF4DC)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = when {
                            allClean -> Icons.Rounded.CheckCircle
                            analytics.errorCount > 0 -> Icons.Rounded.ErrorOutline
                            else -> Icons.Rounded.WarningAmber
                        },
                        contentDescription = null,
                        tint = when {
                            allClean -> Color(0xFF0E6B4D)
                            analytics.errorCount > 0 -> MaterialTheme.colorScheme.error
                            else -> Color(0xFFB87B14)
                        }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (allClean) {
                                "كشف النقاط سليم وخالٍ من الأخطاء ✓"
                            } else {
                                "التدقيق الذكي: ${analytics.errorCount} أخطاء • ${analytics.warningCount} تنبيهات"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (allClean) {
                                "جميع العلامات ضمن المجال (0–20)، ولا توجد أسماء مكررة أو ملاحظات ناقصة."
                            } else {
                                "اضغط «تصحيح» بجانب أي سجل لفتحه ومعالجة الملاحظة فوراً."
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        // Detected Issues List
        items(analytics.issues, key = { "${it.grade.id}_${it.tag}_${it.message}" }) { issue ->
            val isError = issue.severity == NoqtaIssueSeverity.ERROR
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isError) MaterialTheme.colorScheme.errorContainer else Color(0xFFFFF4DC)
                    ) {
                        Text(
                            text = issue.tag,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isError) MaterialTheme.colorScheme.error else Color(0xFF9E6900),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${issue.grade.studentName} (${issue.grade.classGroup})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = issue.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { onFixStudent(issue.grade) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تصحيح", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
