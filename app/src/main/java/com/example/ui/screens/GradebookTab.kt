package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.AcademicTerm
import com.example.data.GradeCsvHelper
import com.example.data.MathLevel
import com.example.data.PdfExportHelper
import com.example.data.AttendanceRecord
import com.example.data.StudentGrade
import com.example.data.TeacherProfile
import com.example.data.WordDocxExportHelper
import com.example.ui.AiGenerationState
import java.util.Locale

@Composable
fun GradebookTab(
    grades: List<StudentGrade>,
    attendanceRecords: List<AttendanceRecord> = emptyList(),
    profile: TeacherProfile?,
    aiState: AiGenerationState = AiGenerationState.Idle,
    onSaveGrade: (StudentGrade, () -> Unit) -> Unit,
    onDeleteGrade: (String) -> Unit,
    onImportGradesBatch: (List<StudentGrade>, () -> Unit) -> Unit = { _, _ -> },
    onAutoFillObservations: (List<StudentGrade>) -> Unit = {},
    onGenerateRemediation: (String, MathLevel, AcademicTerm, String) -> Unit = { _, _, _, _ -> },
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTerm by remember { mutableStateOf(AcademicTerm.T1.code) }
    var selectedClass by remember { mutableStateOf<String?>(null) }
    var editingGrade by remember { mutableStateOf<StudentGrade?>(null) }
    var reportCardGrade by remember { mutableStateOf<StudentGrade?>(null) }
    var showCsvImportDialog by remember { mutableStateOf(false) }
    var showRemediationDialog by remember { mutableStateOf(false) }

    val availableClasses = remember(grades, selectedTerm) {
        grades.filter { it.term == selectedTerm }
            .map { it.classGroup }
            .distinct()
            .sorted()
    }

    val filteredGrades = remember(grades, selectedTerm, selectedClass) {
        grades.filter { g ->
            g.term == selectedTerm && (selectedClass == null || g.classGroup == selectedClass)
        }.sortedByDescending { it.computeTermAverage() }
    }

    val averages = remember(filteredGrades) { filteredGrades.map { it.computeTermAverage() } }
    val classAvg = if (averages.isEmpty()) 0.0 else averages.average()
    val passCount = averages.count { it >= 10.0 }
    val passRate = if (averages.isEmpty()) 0 else (passCount * 100) / averages.size
    val needsRemediation = remember(filteredGrades) {
        filteredGrades.filter { it.computeTermAverage() < 10.0 }
    }

    val bracketFail = averages.count { it < 10.0 }
    val bracketMid = averages.count { it >= 10.0 && it < 12.0 }
    val bracketGood = averages.count { it >= 12.0 && it < 15.0 }
    val bracketTop = averages.count { it >= 15.0 }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("gradebook_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Term & Class filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AcademicTerm.entries) { term ->
                            FilterChip(
                                selected = selectedTerm == term.code,
                                onClick = {
                                    selectedTerm = term.code
                                    selectedClass = null
                                },
                                label = { Text(term.arabicLabel) }
                            )
                        }
                    }
                    if (availableClasses.isNotEmpty()) {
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
            }

            // Analytics Summary & Distribution Bar Chart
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "تحليل نتائج القسم — ${selectedClass ?: "جميع الأقسام"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "المعدل الفصلي = (التقويم + الفرض + الاختبار × 2) ÷ 4",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Export PDF + Excel/CSV Import & Export toolbar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showCsvImportDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_grades_csv_button")
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("استيراد CSV", style = MaterialTheme.typography.labelSmall)
                            }
                            if (filteredGrades.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        WordDocxExportHelper.exportAndShareClassCouncilReportDocx(
                                            context = context,
                                            classLabel = selectedClass ?: "جميع الأقسام",
                                            termLabel = AcademicTerm.fromCode(selectedTerm).arabicLabel,
                                            grades = filteredGrades,
                                            profile = profile
                                        ).onFailure { onMessage("تعذر تصدير تقرير مجلس القسم Word: ${it.localizedMessage}") }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .testTag("export_council_word_button")
                                ) {
                                    Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تقرير Word", style = MaterialTheme.typography.labelSmall)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        PdfExportHelper.exportAndShareGradebookReport(
                                            context = context,
                                            classLabel = selectedClass ?: "جميع الأقسام",
                                            termLabel = AcademicTerm.fromCode(selectedTerm).arabicLabel,
                                            grades = filteredGrades,
                                            profile = profile
                                        ).onFailure { onMessage("تعذر تصدير تقرير النتائج: ${it.localizedMessage}") }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_gradebook_pdf_button")
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("كشف PDF", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GradeKpiPill(
                                label = "معدل القسم",
                                value = String.format(Locale.US, "%.2f", classAvg),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            GradeKpiPill(
                                label = "نسبة النجاح",
                                value = "$passRate%",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            GradeKpiPill(
                                label = "للمعالجة (<10)",
                                value = "${needsRemediation.size}",
                                containerColor = if (needsRemediation.isNotEmpty()) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                },
                                contentColor = if (needsRemediation.isNotEmpty()) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (filteredGrades.isNotEmpty()) {
                            val highest = filteredGrades.firstOrNull()
                            val lowest = filteredGrades.lastOrNull()
                            if (highest != null && lowest != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "أعلى معدل: ${String.format(Locale.US, "%.2f", highest.computeTermAverage())} (${highest.studentName})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "أدنى: ${String.format(Locale.US, "%.2f", lowest.computeTermAverage())}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            GradeDistributionChart(
                                failCount = bracketFail,
                                midCount = bracketMid,
                                goodCount = bracketGood,
                                topCount = bracketTop
                            )
                        }
                    }
                }
            }

            // Raqmana (الأرضية الرقمية) Assistant Card
            if (filteredGrades.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "مساعد الأرضية الرقمية والملاحظات الفصلية",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "توليد ملاحظات كشوف النقاط تلقائياً حسب المعدل الفصلي لكل تلميذ، أو نسخها وتصديرها جاهزة للصبّ في الأرضية الرقمية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { onAutoFillObservations(filteredGrades) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .testTag("raqmana_autofill_btn")
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("توليد الملاحظات", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val text = GradeCsvHelper.buildRaqmanaCopyText(
                                            classLabel = selectedClass ?: "جميع الأقسام",
                                            termLabel = AcademicTerm.fromCode(selectedTerm).arabicLabel,
                                            grades = filteredGrades
                                        )
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Raqmana", text))
                                        onMessage("تم نسخ كشف الملاحظات للصبّ السريع في الأرضية الرقمية")
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(0.9f)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("نسخ", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        GradeCsvHelper.exportAndShareRaqmanaCsv(
                                            context = context,
                                            classLabel = selectedClass ?: "جميع الأقسام",
                                            termLabel = AcademicTerm.fromCode(selectedTerm).arabicLabel,
                                            grades = filteredGrades
                                        ).onFailure { onMessage("تعذر تصدير ملف الرقمنة: ${it.localizedMessage}") }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .testTag("export_raqmana_csv_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ملف الرقمنة", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Remediation suggestion card
            if (needsRemediation.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "توصية المعالجة البيداغوجية (${needsRemediation.size} تلاميذ)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Text(
                                text = "التلاميذ المعنيون بحصص الدعم: " + needsRemediation.joinToString(" • ") {
                                    "${it.studentName} (${String.format(Locale.US, "%.2f", it.computeTermAverage())})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(Modifier.height(6.dp))
                            val isGeneratingAi = aiState is AiGenerationState.Loading
                            Button(
                                onClick = { showRemediationDialog = true },
                                enabled = !isGeneratingAi,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("generate_remediation_ai_btn")
                            ) {
                                if (isGeneratingAi) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("جارٍ توليد بطاقة المعالجة البيداغوجية...")
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("توليد بطاقة معالجة بيداغوجية بالذكاء الاصطناعي")
                                }
                            }
                        }
                    }
                }
            }

            if (filteredGrades.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Assessment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "دفتر التنقيط فارغ لهذا الفصل",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "أضف نقاط التلاميذ لحساب المعدل الفصلي ونسبة النجاح تلقائياً وتصدير كشف مجلس القسم.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredGrades, key = { it.id }) { grade ->
                    val avg = grade.computeTermAverage()
                    val passed = avg >= 10.0
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingGrade = grade }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = grade.studentName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "القسم: ${grade.classGroup} • ${MathLevel.fromCode(grade.level).shortLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (passed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Text(
                                            text = "${String.format(Locale.US, "%.2f", avg)} / 20",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (passed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    IconButton(onClick = { onDeleteGrade(grade.id) }) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("تقويم: ${grade.continuousEval}", style = MaterialTheme.typography.bodySmall)
                                Text("فرض: ${grade.testScore}", style = MaterialTheme.typography.bodySmall)
                                Text("اختبار: ${grade.examScore}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                            if (grade.observation.isNotBlank()) {
                                Text(
                                    text = "ملاحظة: ${grade.observation}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { reportCardGrade = grade },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("student_report_card_btn_${grade.id}")
                                ) {
                                    Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("بطاقة التلميذ / استدعاء الولي", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingGrade = StudentGrade(
                    classGroup = selectedClass ?: "4م1",
                    level = MathLevel.AM4.code,
                    term = selectedTerm
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_student_grade_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "إضافة نقطة تلميذ")
        }
    }

    if (editingGrade != null) {
        StudentGradeEditorDialog(
            initial = editingGrade!!,
            onDismiss = { editingGrade = null },
            onSave = { updated ->
                onSaveGrade(updated) { editingGrade = null }
            }
        )
    }

    if (reportCardGrade != null) {
        val target = reportCardGrade!!
        val matchedAtt = attendanceRecords.firstOrNull {
            it.classGroup.equals(target.classGroup, ignoreCase = true) &&
                it.studentName.trim().equals(target.studentName.trim(), ignoreCase = true) &&
                it.term == target.term
        }
        StudentReportCardDialog(
            grade = target,
            attendance = matchedAtt,
            profile = profile,
            onDismiss = { reportCardGrade = null },
            onMessage = onMessage
        )
    }

    if (showCsvImportDialog) {
        CsvGradeImportDialog(
            defaultClass = selectedClass ?: "4م1",
            defaultTerm = selectedTerm,
            onDismiss = { showCsvImportDialog = false },
            onImport = { parsedList ->
                onImportGradesBatch(parsedList) { showCsvImportDialog = false }
            },
            onError = onMessage
        )
    }

    if (showRemediationDialog && needsRemediation.isNotEmpty()) {
        val defaultLevel = MathLevel.fromCode(needsRemediation.first().level)
        RemediationFocusDialog(
            classLabel = selectedClass ?: needsRemediation.first().classGroup,
            strugglingCount = needsRemediation.size,
            onDismiss = { showRemediationDialog = false },
            onConfirm = { focusTopics ->
                showRemediationDialog = false
                val safeTopics = sanitizeRemediationTopics(
                    focusTopics,
                    filteredGrades.map { it.studentName } + listOfNotNull(selectedClass)
                )
                if (safeTopics != focusTopics.trim()) onMessage("حُذفت من النص أسماء أو معرّفات شخصية واضحة قبل إرساله.")
                onGenerateRemediation(
                    selectedClass ?: needsRemediation.first().classGroup,
                    defaultLevel,
                    AcademicTerm.fromCode(selectedTerm),
                    safeTopics
                )
            }
        )
    }
}

private fun sanitizeRemediationTopics(input: String, sensitiveNames: List<String>): String {
    var safe = input.trim().take(500)
    sensitiveNames.asSequence()
        .map(String::trim)
        .filter { it.length >= 2 }
        .distinctBy { it.lowercase(Locale.ROOT) }
        .sortedByDescending { it.length }
        .forEach { name -> safe = safe.replace(Regex(Regex.escape(name), RegexOption.IGNORE_CASE), "تلميذ") }
    safe = safe.replace(Regex("""[\w.%+-]+@[\w.-]+\.[A-Za-z]{2,}"""), "[بيانات محذوفة]")
    safe = safe.replace(Regex("""(?i)\b\d+(?:[.,]\d+)?\s*(?:/|من)\s*20\b"""), "[علامة محذوفة]")
    safe = safe.replace(Regex("""(?<!\d)(?:\+?\d[\d ().-]{7,}\d)(?!\d)"""), "[معرّف محذوف]")
    return safe.take(500)
}

@Composable
private fun RemediationFocusDialog(
    classLabel: String,
    strugglingCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var focusTopics by remember { mutableStateOf("") }
    var consentToShareAggregate by remember { mutableStateOf(false) }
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
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "توليد بطاقة معالجة لقسم $classLabel",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "سيتم تصميم حصة معالجة متدرجة (4 أنشطة مع الحل النموذجي) مخصصة لـ $strugglingCount تلاميذ متعثرين (<10/20) وفتحها مباشرة للتصدير PDF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = consentToShareAggregate,
                        onCheckedChange = { consentToShareAggregate = it }
                    )
                    Text(
                        "سيُرسل المستوى والفصل ومحاور الصعوبة التي تكتبها إلى خدمة الذكاء الاصطناعي. تُزال الأسماء المعروفة والبريد/الهاتف وبعض صيغ العلامات الواضحة؛ لا تكتب أي بيانات شخصية أو حساسة، فالتنقية الآلية ليست مضمونة بالكامل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = focusTopics,
                    onValueChange = { focusTopics = it },
                    label = { Text("الصعوبات المرصودة (اختياري)") },
                    placeholder = { Text("مثال: الجذور التربيعية، خاصية طالس، الإشارات في النشر...") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(focusTopics) },
                        enabled = consentToShareAggregate,
                        modifier = Modifier.testTag("confirm_remediation_ai_btn")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("توليد البطاقة")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CsvGradeImportDialog(
    defaultClass: String,
    defaultTerm: String,
    onDismiss: () -> Unit,
    onImport: (List<StudentGrade>) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    var classGroup by remember { mutableStateOf(defaultClass) }
    var level by remember { mutableStateOf(MathLevel.AM4.code) }
    var rawText by remember { mutableStateOf("") }

    val openCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            GradeCsvHelper.readTextFromUri(context, uri)
                .onSuccess { text -> rawText = text }
                .onFailure { onError("تعذر قراءة الملف: ${it.localizedMessage}") }
        }
    }

    val parsedPreview = remember(rawText, classGroup, level, defaultTerm) {
        if (rawText.isBlank()) emptyList()
        else GradeCsvHelper.parseCsvText(rawText, classGroup.ifBlank { "4م1" }, level, defaultTerm)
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
                .padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "استيراد قائمة التلاميذ والنقاط (CSV / Excel)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "اختر ملف CSV من جهازك أو الصق الأسماء والنقاط مباشرة (سطر لكل تلميذ: الاسم، التقويم، الفرض، الاختبار).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FilledTonalButton(
                    onClick = {
                        openCsvLauncher.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_csv_file_btn")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("اختيار ملف CSV من الهاتف")
                }

                OutlinedTextField(
                    value = classGroup,
                    onValueChange = { classGroup = it },
                    label = { Text("القسم الافتراضي (مثلاً 4م1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MathLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = level == lvl.code,
                            onClick = { level = lvl.code },
                            label = { Text(lvl.shortLabel) }
                        )
                    }
                }

                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("محتوى القائمة أو CSV") },
                    placeholder = { Text("بن علي ياسين, 15, 13.5, 16\nمرابط سارة, 12, 10, 9.5") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("csv_paste_input")
                )

                if (parsedPreview.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "تم التعرّف على ${parsedPreview.size} تلميذ جاهز للاستيراد والحفظ السحابي.",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onImport(parsedPreview) },
                        enabled = parsedPreview.isNotEmpty(),
                        modifier = Modifier.testTag("confirm_csv_import_btn")
                    ) {
                        Text("استيراد (${parsedPreview.size})")
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeKpiPill(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun GradeDistributionChart(
    failCount: Int,
    midCount: Int,
    goodCount: Int,
    topCount: Int
) {
    val items = listOf(
        Triple("< 10", failCount, Color(0xFFD32F2F)),
        Triple("10 - 12", midCount, Color(0xFFF57C00)),
        Triple("12 - 15", goodCount, Color(0xFF1976D2)),
        Triple("15 - 20", topCount, Color(0xFF0E6B4D))
    )
    val maxVal = items.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "توزيع فئات المعدلات",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            val barSlotWidth = size.width / items.size
            val barWidth = barSlotWidth * 0.52f
            items.forEachIndexed { index, (_, count, color) ->
                val ratio = count.toFloat() / maxVal.toFloat()
                val barHeight = (size.height - 12f) * ratio.coerceAtLeast(0.06f)
                val left = index * barSlotWidth + (barSlotWidth - barWidth) / 2f
                val top = size.height - barHeight
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            items.forEach { (label, count, color) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentGradeEditorDialog(
    initial: StudentGrade,
    onDismiss: () -> Unit,
    onSave: (StudentGrade) -> Unit
) {
    var studentName by remember { mutableStateOf(initial.studentName) }
    var classGroup by remember { mutableStateOf(initial.classGroup) }
    var level by remember { mutableStateOf(initial.level) }
    var term by remember { mutableStateOf(initial.term) }
    var contText by remember { mutableStateOf(if (initial.id.isBlank()) "14" else initial.continuousEval.toString()) }
    var testText by remember { mutableStateOf(if (initial.id.isBlank()) "12" else initial.testScore.toString()) }
    var examText by remember { mutableStateOf(if (initial.id.isBlank()) "13" else initial.examScore.toString()) }
    var observation by remember { mutableStateOf(initial.observation) }

    val cont = contText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: 0.0
    val test = testText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: 0.0
    val exam = examText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 20.0) ?: 0.0
    val liveAvg = ((cont + test + 2.0 * exam) / 4.0).coerceIn(0.0, 20.0)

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
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (initial.id.isBlank()) "إضافة نقاط تلميذ" else "تعديل نقاط التلميذ",
                    style = MaterialTheme.typography.headlineSmall
                )

                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it },
                    label = { Text("الاسم واللقب *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grade_student_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = classGroup,
                        onValueChange = { classGroup = it },
                        label = { Text("القسم (مثلاً 4م1) *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MathLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = level == lvl.code,
                            onClick = { level = lvl.code },
                            label = { Text(lvl.shortLabel) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AcademicTerm.entries.forEach { t ->
                        FilterChip(
                            selected = term == t.code,
                            onClick = { term = t.code },
                            label = { Text(t.arabicLabel) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = contText,
                        onValueChange = { contText = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                        label = { Text("التقويم /20") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = testText,
                        onValueChange = { testText = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                        label = { Text("الفرض /20") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = examText,
                        onValueChange = { examText = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                        label = { Text("الاختبار /20") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "المعدل الفصلي المحسوب تلقائياً: ${String.format(Locale.US, "%.2f", liveAvg)} / 20",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = observation,
                    onValueChange = { observation = it },
                    label = { Text("ملاحظة بيداغوجية (الأرضية الرقمية)") },
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
                    onClick = {
                        observation = GradeCsvHelper.generateAutoObservation(liveAvg, cont)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("اقتراح ملاحظة الرقمنة تلقائياً حسب المعدل", style = MaterialTheme.typography.labelMedium)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                initial.copy(
                                    studentName = studentName,
                                    classGroup = classGroup,
                                    level = level,
                                    term = term,
                                    continuousEval = cont,
                                    testScore = test,
                                    examScore = exam,
                                    observation = observation
                                )
                            )
                        },
                        enabled = studentName.isNotBlank() && classGroup.isNotBlank(),
                        modifier = Modifier.testTag("save_student_grade_button")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        }
    }
}
