package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.AttendanceRecord
import com.example.data.GradeCsvHelper
import com.example.data.MathLevel
import com.example.data.NoqtaAnalysisEngine
import com.example.data.NoqtaExcelHelper
import com.example.data.NoqtaIssueSeverity
import com.example.data.NoqtaPdfReportHelper
import com.example.data.NoqtaRemarkTone
import com.example.data.NoqtaWeights
import com.example.data.StudentGrade
import com.example.data.TeacherProfile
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
    onGenerateRemediation: (String, MathLevel, AcademicTerm, List<StudentGrade>, String) -> Unit = { _, _, _, _, _ -> },
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    // 0 = Sheet (إدراج وتعديل), 1 = Analytics & Podium, 2 = Audit & Auto-Remarks, 3 = Tri-Term Comparison
    var noqtaMode by remember { mutableIntStateOf(0) }
    var selectedTerm by remember { mutableStateOf(AcademicTerm.T1.code) }
    var selectedClass by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Issues, 2 = Passed, 3 = Failed
    var searchQuery by remember { mutableStateOf("") }

    var weights by remember { mutableStateOf(NoqtaWeights.load(context)) }
    var remarkTone by remember { mutableStateOf(NoqtaWeights.loadTone(context)) }

    var editingGrade by remember { mutableStateOf<StudentGrade?>(null) }
    var reportCardGrade by remember { mutableStateOf<StudentGrade?>(null) }
    var showExcelImportDialog by remember { mutableStateOf(false) }
    var showWeightsDialog by remember { mutableStateOf(false) }
    var showRemediationDialog by remember { mutableStateOf(false) }

    val availableClasses = remember(grades, selectedTerm) {
        grades.filter { it.term == selectedTerm }
            .map { it.classGroup }
            .distinct()
            .sorted()
    }

    val scopedGrades = remember(grades, selectedTerm, selectedClass) {
        grades.filter { g ->
            g.term == selectedTerm && (selectedClass == null || g.classGroup == selectedClass)
        }
    }

    val analytics = remember(scopedGrades, weights) {
        NoqtaAnalysisEngine.analyze(scopedGrades, weights)
    }

    val displayedGrades = remember(analytics, statusFilter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        analytics.rankedStudents.filter { (g, avg) ->
            val matchQuery = q.isEmpty() || g.studentName.lowercase(Locale.ROOT).contains(q) || g.classGroup.lowercase(Locale.ROOT).contains(q)
            val hasIssue = !analytics.issuesByGradeId[g.id].isNullOrEmpty()
            val matchStatus = when (statusFilter) {
                1 -> hasIssue
                2 -> avg >= 10.0
                3 -> avg < 10.0
                else -> true
            }
            matchQuery && matchStatus
        }
    }

    val needsRemediation = remember(analytics) {
        analytics.rankedStudents.filter { it.second < 10.0 }.map { it.first }
    }

    val classDisplayLabel = selectedClass ?: "جميع الأقسام"
    val termDisplayLabel = AcademicTerm.fromCode(selectedTerm).arabicLabel

    fun exportPdf(printDirectly: Boolean) {
        if (scopedGrades.isEmpty()) {
            onMessage("أضف نقاط التلاميذ أولاً لتوليد تقرير نقطة.")
            return
        }
        NoqtaPdfReportHelper.exportNoqtaReport(
            context = context,
            classLabel = classDisplayLabel,
            termLabel = termDisplayLabel,
            grades = scopedGrades,
            weights = weights,
            tone = remarkTone,
            profile = profile,
            printDirectly = printDirectly
        ).onFailure { onMessage("تعذر تصدير تقرير نقطة PDF: ${it.localizedMessage}") }
    }

    fun exportExcel() {
        if (scopedGrades.isEmpty()) {
            onMessage("لا توجد نقاط لتصديرها إلى Excel.")
            return
        }
        NoqtaExcelHelper.exportAndShareNoqtaXlsx(
            context = context,
            classLabel = classDisplayLabel,
            termLabel = termDisplayLabel,
            grades = scopedGrades,
            weights = weights,
            tone = remarkTone,
            profile = profile
        ).onFailure { onMessage("تعذر تصدير ملف Excel: ${it.localizedMessage}") }
    }

    fun applyRemarks(onlyMissing: Boolean) {
        val targets = scopedGrades.mapNotNull { g ->
            if (onlyMissing && g.observation.isNotBlank()) return@mapNotNull null
            val avg = weights.computeAverage(g)
            val newObs = remarkTone.generate(avg, g.continuousEval)
            if (g.observation == newObs) null else g.copy(observation = newObs)
        }
        if (targets.isEmpty()) {
            onMessage("جميع التقديرات محدّثة بالفعل.")
            return
        }
        onImportGradesBatch(targets) {
            onMessage("تم إدراج تقديرات «${remarkTone.arabicLabel}» لـ ${targets.size} تلميذ ✓")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Noqta 4-mode navigation bar
            val modes = listOf(
                "إدراج النقاط",
                "التحليل والأوائل",
                if (analytics.errorCount > 0) "الأخطاء (${analytics.errorCount})" else "الأخطاء والتقديرات",
                "مقارنة الفصول"
            )
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("noqta_mode_switcher"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(modes) { idx, label ->
                    FilterChip(
                        selected = noqtaMode == idx,
                        onClick = { noqtaMode = idx },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (noqtaMode == idx) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.testTag("noqta_mode_$idx")
                    )
                }
            }

            if (noqtaMode != 3) {
                // Shared Term & Class filters
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                    if (availableClasses.isNotEmpty()) {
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

            when (noqtaMode) {
                1 -> NoqtaAnalyticsTab(
                    classLabel = classDisplayLabel,
                    analytics = analytics,
                    weights = weights,
                    onExportPdf = { exportPdf(printDirectly = false) },
                    onPrintPdf = { exportPdf(printDirectly = true) },
                    onExportExcel = { exportExcel() }
                )
                2 -> NoqtaAuditAndRemarksTab(
                    analytics = analytics,
                    grades = scopedGrades,
                    selectedTone = remarkTone,
                    onSelectTone = { tone ->
                        remarkTone = tone
                        NoqtaWeights.saveTone(context, tone)
                    },
                    onApplyRemarksAll = { applyRemarks(onlyMissing = false) },
                    onApplyRemarksMissingOnly = { applyRemarks(onlyMissing = true) },
                    onCopyRaqmanaText = {
                        val text = GradeCsvHelper.buildRaqmanaCopyText(
                            classLabel = classDisplayLabel,
                            termLabel = termDisplayLabel,
                            grades = scopedGrades
                        )
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Noqta", text))
                        onMessage("تم نسخ كشف الملاحظات والتقديرات للصبّ في الأرضية الرقمية")
                    },
                    onExportExcel = { exportExcel() },
                    onExportCsv = {
                        GradeCsvHelper.exportAndShareRaqmanaCsv(
                            context = context,
                            classLabel = classDisplayLabel,
                            termLabel = termDisplayLabel,
                            grades = scopedGrades
                        ).onFailure { onMessage("تعذر تصدير ملف الرقمنة: ${it.localizedMessage}") }
                    },
                    onFixStudent = { g -> editingGrade = g }
                )
                3 -> TermComparisonSection(
                    grades = grades,
                    profile = profile,
                    aiState = aiState,
                    onGenerateRemediation = onGenerateRemediation,
                    onMessage = onMessage
                )
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("noqta_sheet_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Branded "نقطة" Hero Card
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("noqta_hero_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.primary
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Analytics,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier
                                                    .padding(8.dp)
                                                    .size(22.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "نقطة — إدراج التقديرات وتحليل النتائج",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                text = "$classDisplayLabel • $termDisplayLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { showWeightsDialog = true },
                                        modifier = Modifier.testTag("noqta_weights_btn")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Tune,
                                            contentDescription = "تخصيص المعاملات",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                // Formula pill
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showWeightsDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "المعاملات: ${weights.presetLabel()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "اضغط للتعديل",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // KPI Strip
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NoqtaMiniKpi("المعدل", String.format(Locale.US, "%.2f", analytics.classAverage), Modifier.weight(1f))
                                    NoqtaMiniKpi("النجاح", "${analytics.passRatePercent}%", Modifier.weight(1f))
                                    NoqtaMiniKpi("التلاميذ", "${analytics.totalStudents}", Modifier.weight(1f))
                                    NoqtaMiniKpi(
                                        "التنبيهات",
                                        "${analytics.issues.size}",
                                        Modifier.weight(1f),
                                        highlightError = analytics.errorCount > 0
                                    )
                                }

                                // Quick Actions Row: Import Excel / Export Excel / Report PDF
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showExcelImportDialog = true },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1.25f)
                                            .testTag("noqta_import_excel_btn")
                                    ) {
                                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("استيراد Excel", style = MaterialTheme.typography.labelSmall)
                                    }
                                    FilledTonalButton(
                                        onClick = { exportExcel() },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("noqta_quick_xlsx_btn")
                                    ) {
                                        Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Excel", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = { exportPdf(printDirectly = false) },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("noqta_quick_pdf_btn")
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("PDF", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    // Error Detection Quick Banner
                    if (analytics.errorCount > 0 || analytics.warningCount > 0) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (analytics.errorCount > 0) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                                } else {
                                    Color(0xFFFFF4DC)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { noqtaMode = 2 }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (analytics.errorCount > 0) Icons.Rounded.ErrorOutline else Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (analytics.errorCount > 0) MaterialTheme.colorScheme.error else Color(0xFF9E6900)
                                    )
                                    Text(
                                        text = "رصد ذكي: ${analytics.errorCount} أخطاء • ${analytics.warningCount} تنبيهات — اضغط للمراجعة والتصحيح",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Search & Status Filter Strip
                    if (scopedGrades.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("ابحث عن اسم تلميذ أو قسم...") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    trailingIcon = if (searchQuery.isNotBlank()) {
                                        {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Rounded.Clear, contentDescription = "مسح")
                                            }
                                        }
                                    } else null,
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("noqta_search_input")
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        FilterChip(
                                            selected = statusFilter == 0,
                                            onClick = { statusFilter = 0 },
                                            label = { Text("الكل (${scopedGrades.size})") }
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = statusFilter == 1,
                                            onClick = { statusFilter = 1 },
                                            label = { Text("أخطاء/تنبيهات (${analytics.issuesByGradeId.size})") }
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = statusFilter == 2,
                                            onClick = { statusFilter = 2 },
                                            label = { Text("ناجحون (${analytics.passCount})") }
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = statusFilter == 3,
                                            onClick = { statusFilter = 3 },
                                            label = { Text("راسبون (${analytics.failCount})") }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Remediation Suggestion Card
                    if (needsRemediation.isNotEmpty() && statusFilter != 2) {
                        item {
                            val isGeneratingAi = aiState is AiGenerationState.Loading
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "قائمة المعالجة البيداغوجية (${needsRemediation.size} تلاميذ)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { showRemediationDialog = true },
                                            enabled = !isGeneratingAi,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("generate_remediation_ai_btn")
                                        ) {
                                            if (isGeneratingAi) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                                Spacer(Modifier.width(6.dp))
                                                Text("جارٍ التوليد...")
                                            } else {
                                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("بطاقة معالجة ذكية")
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val report = buildString {
                                                    appendLine("قائمة المعالجة البيداغوجية — $classDisplayLabel")
                                                    needsRemediation.forEachIndexed { idx, s ->
                                                        appendLine("${idx + 1}. ${s.studentName} — ${String.format(Locale.US, "%.2f", weights.computeAverage(s))}/20")
                                                    }
                                                }
                                                val cm = context.getSystemService(ClipboardManager::class.java)
                                                cm?.setPrimaryClip(ClipData.newPlainText("قائمة المعالجة", report))
                                                onMessage("تم نسخ قائمة المعالجة البيداغوجية")
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ القائمة", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Empty state or student cards
                    if (displayedGrades.isEmpty()) {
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
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
                                    Text(
                                        text = if (scopedGrades.isEmpty()) "نقطة جاهز لاستقبال نتائجك" else "لا توجد نتائج مطابقة للبحث",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (scopedGrades.isEmpty()) {
                                            "استورد ملف Excel (.xlsx) أو CSV من نظام الرقمنة أو أضف التلاميذ يدوياً لتحليل النتائج وتوليد التقديرات وتقرير PDF."
                                        } else {
                                            "غيّر الفلتر أو عبارة البحث لعرض التلاميذ."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(displayedGrades, key = { it.first.id }) { (grade, avg) ->
                            val studentIssues = analytics.issuesByGradeId[grade.id].orEmpty()
                            val hasError = studentIssues.any { it.severity == NoqtaIssueSeverity.ERROR }
                            val hasWarn = studentIssues.any { it.severity == NoqtaIssueSeverity.WARNING }
                            val passed = avg >= 10.0

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        hasError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
                                        hasWarn -> Color(0xFFFFFBF0)
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                ),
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

                                    if (studentIssues.isNotEmpty()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            studentIssues.take(2).forEach { issue ->
                                                val err = issue.severity == NoqtaIssueSeverity.ERROR
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (err) MaterialTheme.colorScheme.errorContainer else Color(0xFFFFF0C7)
                                                ) {
                                                    Text(
                                                        text = issue.tag,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (err) MaterialTheme.colorScheme.error else Color(0xFF8C5A00),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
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
                                            text = "التقدير: ${grade.observation}",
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
            }
        }

        if (noqtaMode == 0) {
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
    }

    if (editingGrade != null) {
        StudentGradeEditorDialog(
            initial = editingGrade!!,
            weights = weights,
            remarkTone = remarkTone,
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

    if (showExcelImportDialog) {
        NoqtaExcelImportDialog(
            defaultClass = selectedClass ?: "4م1",
            defaultTerm = selectedTerm,
            onDismiss = { showExcelImportDialog = false },
            onImport = { parsedList ->
                onImportGradesBatch(parsedList) { showExcelImportDialog = false }
            },
            onError = onMessage
        )
    }

    if (showWeightsDialog) {
        NoqtaWeightsDialog(
            initialWeights = weights,
            onDismiss = { showWeightsDialog = false },
            onSave = { newWeights ->
                weights = newWeights
                NoqtaWeights.save(context, newWeights)
                showWeightsDialog = false
                onMessage("تم اعتماد معاملات «${newWeights.presetLabel()}» في نقطة ✓")
            }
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
                onGenerateRemediation(
                    selectedClass ?: needsRemediation.first().classGroup,
                    defaultLevel,
                    AcademicTerm.fromCode(selectedTerm),
                    needsRemediation,
                    focusTopics
                )
            }
        )
    }
}

@Composable
private fun NoqtaMiniKpi(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlightError: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlightError) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlightError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlightError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RemediationFocusDialog(
    classLabel: String,
    strugglingCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var focusTopics by remember { mutableStateOf("") }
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
                    text = "سيتم تصميم حصة معالجة متدرجة (4 أنشطة مع الحل النموذجي) مخصصة لـ $strugglingCount تلاميذ متعثرين (<10/20).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
private fun StudentGradeEditorDialog(
    initial: StudentGrade,
    weights: NoqtaWeights,
    remarkTone: NoqtaRemarkTone,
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
    val previewGrade = initial.copy(continuousEval = cont, testScore = test, examScore = exam)
    val liveAvg = weights.computeAverage(previewGrade)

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
                    text = if (initial.id.isBlank()) "إضافة نقاط تلميذ" else "تعديل وتصحيح نقاط التلميذ",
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

                OutlinedTextField(
                    value = classGroup,
                    onValueChange = { classGroup = it },
                    label = { Text("القسم (مثلاً 4م1) *") },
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
                        text = "المعدل المحسوب (${weights.presetLabel()}): ${String.format(Locale.US, "%.2f", liveAvg)} / 20",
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
                    label = { Text("التقدير والملاحظة (${remarkTone.arabicLabel})") },
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
                    onClick = { observation = remarkTone.generate(liveAvg, cont) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("اقتراح تقدير تلقائي (${remarkTone.arabicLabel})", style = MaterialTheme.typography.labelMedium)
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
