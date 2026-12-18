package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.AcademicTerm
import com.example.data.AlgerianCurriculumCatalog
import com.example.data.AssessmentDoc
import com.example.data.AttendanceRecord
import com.example.data.LessonNote
import com.example.data.LogActivityType
import com.example.data.MathLevel
import com.example.data.PdfExportHelper
import com.example.data.PedagogicalLog
import com.example.data.StudentGrade
import com.example.data.TeacherProfile
import com.example.data.TimetableSlot
import com.example.data.WordDocxExportHelper
import com.example.ui.AiGenerationState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PedagogicalHubScreen(
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    profile: TeacherProfile?,
    logs: List<PedagogicalLog>,
    grades: List<StudentGrade>,
    timetableSlots: List<TimetableSlot>,
    attendanceRecords: List<AttendanceRecord> = emptyList(),
    notes: List<LessonNote>,
    assessments: List<AssessmentDoc> = emptyList(),
    aiState: AiGenerationState = AiGenerationState.Idle,
    onToggleResource: (String) -> Unit,
    onToggleTenureItem: (String) -> Unit,
    onSaveLog: (PedagogicalLog, String?, () -> Unit) -> Unit,
    onDeleteLog: (String) -> Unit,
    onSaveGrade: (StudentGrade, () -> Unit) -> Unit,
    onDeleteGrade: (String) -> Unit,
    onImportGradesBatch: (List<StudentGrade>, () -> Unit) -> Unit = { _, _ -> },
    onAutoFillObservations: (List<StudentGrade>) -> Unit = {},
    onGenerateRemediation: (String, MathLevel, AcademicTerm, List<StudentGrade>, String) -> Unit = { _, _, _, _, _ -> },
    onSaveTimetableSlot: (TimetableSlot, () -> Unit) -> Unit,
    onDeleteTimetableSlot: (String) -> Unit,
    onLogSlotToDaily: (TimetableSlot, String, String, String?) -> Unit,
    onSaveAttendance: (AttendanceRecord, () -> Unit) -> Unit = { _, _ -> },
    onDeleteAttendance: (String) -> Unit = {},
    onSyncAttendanceToGradebook: (AttendanceRecord) -> Unit = {},
    onSyncAllAttendanceToGradebook: (List<AttendanceRecord>) -> Unit = {},
    onCreateAssessmentWithChart: (AssessmentDoc) -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onMessage: (String) -> Unit
) {
    var editingLog by remember { mutableStateOf<PedagogicalLog?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)) {
                Text(
                    text = "الدفاتر البيداغوجية والتنقيط والتوقيت",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(Modifier.height(10.dp))
                val tabs = listOf(
                    "التدرج السنوي",
                    "دفتر النصوص",
                    "نقطة — التنقيط",
                    "جدول التوقيت",
                    "الغيابات والمشاركة",
                    "قسم الترسيم",
                    "أدوات القسم"
                )
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pedagogy_subtabs"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(tabs) { index, label ->
                        FilterChip(
                            selected = selectedSubTab == index,
                            onClick = { onSelectSubTab(index) },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selectedSubTab == index) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("pedagogy_tab_$index")
                        )
                    }
                }
            }

            when (selectedSubTab) {
                0 -> AnnualProgressionTab(
                    profile = profile,
                    logs = logs,
                    completedResources = profile?.completedResources.orEmpty().toSet(),
                    onToggleResource = onToggleResource,
                    onMessage = onMessage
                )
                1 -> DailyLogTab(
                    profile = profile,
                    logs = logs,
                    onEdit = { editingLog = it },
                    onDelete = onDeleteLog,
                    onMessage = onMessage
                )
                2 -> GradebookTab(
                    grades = grades,
                    attendanceRecords = attendanceRecords,
                    profile = profile,
                    aiState = aiState,
                    onSaveGrade = onSaveGrade,
                    onDeleteGrade = onDeleteGrade,
                    onImportGradesBatch = onImportGradesBatch,
                    onAutoFillObservations = onAutoFillObservations,
                    onGenerateRemediation = onGenerateRemediation,
                    onMessage = onMessage
                )
                3 -> TimetableTab(
                    slots = timetableSlots,
                    notes = notes,
                    profile = profile,
                    onSaveSlot = onSaveTimetableSlot,
                    onDeleteSlot = onDeleteTimetableSlot,
                    onLogSlotToDaily = onLogSlotToDaily,
                    onOpenReminders = onOpenReminders,
                    onMessage = onMessage
                )
                4 -> AttendanceTab(
                    records = attendanceRecords,
                    onSaveRecord = onSaveAttendance,
                    onDeleteRecord = onDeleteAttendance,
                    onSyncToGradebook = onSyncAttendanceToGradebook,
                    onSyncAllToGradebook = onSyncAllAttendanceToGradebook
                )
                5 -> TenurePrepTab(
                    profile = profile,
                    completedChecklist = profile?.tenureChecklist.orEmpty().toSet(),
                    notes = notes,
                    assessments = assessments,
                    logs = logs,
                    grades = grades,
                    timetableSlots = timetableSlots,
                    attendanceRecords = attendanceRecords,
                    onToggleItem = onToggleTenureItem,
                    onMessage = onMessage
                )
                else -> ClassroomToolkitTab(
                    attendanceRecords = attendanceRecords,
                    grades = grades,
                    onAwardParticipation = { updatedRec -> onSaveAttendance(updatedRec) {} },
                    onCreateAssessmentWithChart = onCreateAssessmentWithChart,
                    onMessage = onMessage
                )
            }
        }

        if (selectedSubTab == 1) {
            FloatingActionButton(
                onClick = {
                    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    editingLog = PedagogicalLog(
                        classGroup = "4م1",
                        level = MathLevel.AM4.code,
                        sessionDate = today,
                        activityType = LogActivityType.LESSON.code
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("add_pedagogical_log_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_add_log)
                )
            }
        }
    }

    if (editingLog != null) {
        PedagogicalLogEditorDialog(
            initialLog = editingLog!!,
            completedResources = profile?.completedResources.orEmpty().toSet(),
            onDismiss = { editingLog = null },
            onSave = { updated, resKey ->
                onSaveLog(updated, resKey) { editingLog = null }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnnualProgressionTab(
    profile: TeacherProfile?,
    logs: List<PedagogicalLog>,
    completedResources: Set<String>,
    onToggleResource: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedLevel by remember { mutableStateOf(MathLevel.AM4) }
    val sequences = AlgerianCurriculumCatalog.sequencesByLevel[selectedLevel].orEmpty()
    val allLevelResources = AlgerianCurriculumCatalog.allResourcesForLevel(selectedLevel)
    val doneInLevel = allLevelResources.count { it.key in completedResources }
    val percent = if (allLevelResources.isEmpty()) 0 else (doneInLevel * 100) / allLevelResources.size
    val expectedPercent = remember { computeExpectedAnnualPercent() }
    val pacingDelta = percent - expectedPercent
    val pacingStatusText = when {
        pacingDelta >= 5 -> "متقدم على التدرج (+$pacingDelta%)"
        pacingDelta <= -8 -> "متأخر عن التدرج ($pacingDelta%)"
        else -> "مطابق للتدرج الوزاري"
    }
    val levelLogsCount = remember(logs, selectedLevel) {
        logs.count { it.level == selectedLevel.code }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("annual_progression_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MathLevel.entries.forEach { lvl ->
                    FilterChip(
                        selected = selectedLevel == lvl,
                        onClick = { selectedLevel = lvl },
                        label = { Text(lvl.shortLabel) }
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "التدرج السنوي — ${selectedLevel.arabicLabel}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "تم إنجاز $doneInLevel من أصل ${allLevelResources.size} مورد معرفي وزاري • حصص دفتر النصوص: $levelLogsCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (allLevelResources.isEmpty()) 0f
                            else (doneInLevel.toFloat() / allLevelResources.size.toFloat()).coerceIn(0f, 1f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "الوتيرة المتوقعة حالياً: $expectedPercent%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = pacingStatusText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    pacingDelta <= -8 -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = {
                            PdfExportHelper.exportAndShareAnnualProgressionPdf(
                                context = context,
                                level = selectedLevel,
                                completedResources = completedResources,
                                profile = profile
                            ).onFailure { onMessage("تعذر تصدير بطاقة التدرج: ${it.localizedMessage}") }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_progression_pdf_btn")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تصدير بطاقة التدرج السنوي للتأشير (PDF)")
                    }
                }
            }
        }

        items(sequences, key = { it.id }) { seq ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = seq.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    seq.resources.forEachIndexed { idx, res ->
                        val isDone = res.key in completedResources
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleResource(res.key) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isDone,
                                onCheckedChange = { onToggleResource(res.key) }
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = res.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${res.term.arabicLabel} • ${res.domain}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (idx < seq.resources.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyLogTab(
    profile: TeacherProfile?,
    logs: List<PedagogicalLog>,
    onEdit: (PedagogicalLog) -> Unit,
    onDelete: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("daily_logs_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (logs.isNotEmpty()) {
            item {
                FilledTonalButton(
                    onClick = {
                        PdfExportHelper.exportAndShareDailyLogsPdf(
                            context = context,
                            logs = logs,
                            profile = profile
                        ).onFailure { onMessage("تعذر تصدير دفتر النصوص: ${it.localizedMessage}") }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_daily_logs_pdf_btn")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تصدير دفتر النصوص الرسمي للتأشير (PDF)")
                }
            }
        }
        if (logs.isEmpty()) {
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
                            imageVector = Icons.Rounded.Book,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "دفتر النصوص فارغ حالياً",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "سجّل حصصك اليومية، الأقسام، والواجبات المنزلية لتبقى منظماً ومستعداً للتفتيش.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(logs, key = { it.id }) { log ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEdit(log) }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "القسم: ${log.classGroup}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = LogActivityType.fromCode(log.activityType).arabicLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = log.sessionDate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                IconButton(onClick = { onDelete(log.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = log.lessonTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (log.homeworkNote.isNotBlank()) {
                            Text(
                                text = "الواجب: ${log.homeworkNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (log.observation.isNotBlank()) {
                            Text(
                                text = "ملاحظة: ${log.observation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TenurePrepTab(
    profile: TeacherProfile?,
    completedChecklist: Set<String>,
    notes: List<LessonNote>,
    assessments: List<AssessmentDoc>,
    logs: List<PedagogicalLog>,
    grades: List<StudentGrade>,
    timetableSlots: List<TimetableSlot>,
    attendanceRecords: List<AttendanceRecord>,
    onToggleItem: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val items = AlgerianCurriculumCatalog.tenureChecklistItems
    val doneCount = items.count { it.key in completedChecklist }
    var expandedGuideId by remember { mutableStateOf<String?>(AlgerianCurriculumCatalog.tenureGuides.first().id) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tenure_prep_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "حقيبة الأستاذ المقبل على الترسيم",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "تم تحضير $doneCount من ${items.size} عناصر من ملف التثبيت",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (doneCount.toFloat() / items.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                PdfExportHelper.exportAndShareTenurePortfolioPdf(
                                    context = context,
                                    completedChecklist = completedChecklist,
                                    profile = profile
                                ).onFailure { onMessage("تعذر تصدير ملف الترسيم: ${it.localizedMessage}") }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_tenure_pdf_btn")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ملف الترسيم PDF", style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = {
                                WordDocxExportHelper.exportAndShareTenurePortfolioDocx(
                                    context = context,
                                    completedChecklist = completedChecklist,
                                    profile = profile
                                ).onFailure { onMessage("تعذر تصدير ملف Word: ${it.localizedMessage}") }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_tenure_docx_btn")
                        ) {
                            Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("عرض حال Word", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Complete 1-Click Inspection Binder Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inspection_binder_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "الحقيبة التفتيشية الشاملة بضغطة واحدة",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "ملف تجميعي رسمي يضم: الهوية، نسبة التدرج (1م–4م)، ملف الترسيم، فهرس المذكرات (${notes.size}) والفروض (${assessments.size})، إحصائيات النتائج، ودفتر النصوص (${logs.size}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                PdfExportHelper.exportAndShareInspectionBinder(
                                    context = context,
                                    profile = profile,
                                    notes = notes,
                                    assessments = assessments,
                                    logs = logs,
                                    grades = grades,
                                    timetableSlots = timetableSlots,
                                    attendanceRecords = attendanceRecords
                                ).onFailure { onMessage("تعذر تصدير الحقيبة PDF: ${it.localizedMessage}") }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_inspection_binder_pdf_btn")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تصدير PDF شامل", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = {
                                WordDocxExportHelper.exportAndShareInspectionBinderDocx(
                                    context = context,
                                    profile = profile,
                                    notes = notes,
                                    assessments = assessments,
                                    logs = logs,
                                    grades = grades,
                                    timetableSlots = timetableSlots,
                                    attendanceRecords = attendanceRecords
                                ).onFailure { onMessage("تعذر تصدير الحقيبة Word: ${it.localizedMessage}") }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_inspection_binder_word_btn")
                        ) {
                            Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تصدير Word شامل", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "قائمة تفقد وثائق الترسيم",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(items, key = { it.key }) { item ->
            val checked = item.key in completedChecklist
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleItem(item.key) }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = checked, onCheckedChange = { onToggleItem(item.key) })
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                        )
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            TenureSimulatorCard()
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "شروحات ودلائل عملية ليوم الترسيم",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(AlgerianCurriculumCatalog.tenureGuides, key = { it.id }) { guide ->
            val isExpanded = expandedGuideId == guide.id
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandedGuideId = if (isExpanded) null else guide.id }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = guide.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = guide.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null
                        )
                    }
                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = guide.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            guide.bullets.forEach { b ->
                                Text(
                                    text = "• $b",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PedagogicalLogEditorDialog(
    initialLog: PedagogicalLog,
    completedResources: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onSave: (PedagogicalLog, String?) -> Unit
) {
    var classGroup by remember { mutableStateOf(initialLog.classGroup) }
    var level by remember { mutableStateOf(initialLog.level) }
    var sessionDate by remember { mutableStateOf(initialLog.sessionDate) }
    var activityType by remember { mutableStateOf(initialLog.activityType) }
    var lessonTitle by remember { mutableStateOf(initialLog.lessonTitle) }
    var homeworkNote by remember { mutableStateOf(initialLog.homeworkNote) }
    var observation by remember { mutableStateOf(initialLog.observation) }
    var selectedResourceKey by remember { mutableStateOf<String?>(null) }

    val pendingResources = remember(level, completedResources) {
        AlgerianCurriculumCatalog.allResourcesForLevel(MathLevel.fromCode(level))
            .filter { it.key !in completedResources }
            .take(12)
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
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (initialLog.id.isBlank()) "تسجيل حصة في دفتر النصوص" else "تعديل الحصة",
                    style = MaterialTheme.typography.headlineSmall
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MathLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = level == lvl.code,
                            onClick = {
                                level = lvl.code
                                selectedResourceKey = null
                            },
                            label = { Text(lvl.shortLabel) }
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LogActivityType.entries.forEach { act ->
                        FilterChip(
                            selected = activityType == act.code,
                            onClick = { activityType = act.code },
                            label = { Text(act.arabicLabel) }
                        )
                    }
                }

                if (pendingResources.isNotEmpty() && activityType == LogActivityType.LESSON.code) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "ربط تلقائي بمورد من التدرج السنوي (يؤشَّر عند الحفظ):",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(pendingResources, key = { it.key }) { res ->
                                FilterChip(
                                    selected = selectedResourceKey == res.key,
                                    onClick = {
                                        if (selectedResourceKey == res.key) {
                                            selectedResourceKey = null
                                        } else {
                                            selectedResourceKey = res.key
                                            lessonTitle = res.title
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = res.title,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = classGroup,
                        onValueChange = { classGroup = it },
                        label = { Text("القسم (مثلاً 4م1) *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sessionDate,
                        onValueChange = { sessionDate = it },
                        label = { Text("التاريخ *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = lessonTitle,
                    onValueChange = { lessonTitle = it },
                    label = { Text("عنوان المورد المعرفي / النشاط *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("log_lesson_title_input")
                )

                OutlinedTextField(
                    value = homeworkNote,
                    onValueChange = { homeworkNote = it },
                    label = { Text("الواجب المنزلي المسند") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = observation,
                    onValueChange = { observation = it },
                    label = { Text("ملاحظات بيداغوجية") },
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
                        onClick = {
                            onSave(
                                initialLog.copy(
                                    classGroup = classGroup,
                                    level = level,
                                    sessionDate = sessionDate,
                                    activityType = activityType,
                                    lessonTitle = lessonTitle,
                                    homeworkNote = homeworkNote,
                                    observation = observation
                                ),
                                selectedResourceKey
                            )
                        },
                        enabled = classGroup.isNotBlank() && sessionDate.isNotBlank() && lessonTitle.isNotBlank(),
                        modifier = Modifier.testTag("save_log_button")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        }
    }
}

private fun computeExpectedAnnualPercent(): Int {
    val cal = java.util.Calendar.getInstance()
    val month = cal.get(java.util.Calendar.MONTH) + 1 // 1..12
    val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
    // Approximate Algerian school year progression: mid-September (~9.5) to end of May (~17.8)
    val schoolMonthsElapsed = when {
        month >= 9 -> (month - 9) + (day / 30f) - 0.35f
        month <= 6 -> (month + 3) + (day / 30f) - 0.35f
        else -> 8.5f // Summer break: 100% expected
    }
    return ((schoolMonthsElapsed / 8.5f) * 100f).toInt().coerceIn(5, 100)
}

