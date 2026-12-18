package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.MathLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AttendanceTab(
    records: List<AttendanceRecord>,
    onSaveRecord: (AttendanceRecord, () -> Unit) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onSyncToGradebook: (AttendanceRecord) -> Unit,
    onSyncAllToGradebook: (List<AttendanceRecord>) -> Unit = {}
) {
    var selectedTerm by remember { mutableStateOf(AcademicTerm.T1.code) }
    var selectedClass by remember { mutableStateOf<String?>(null) }
    var editingRecord by remember { mutableStateOf<AttendanceRecord?>(null) }
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    val availableClasses = remember(records, selectedTerm) {
        records.filter { it.term == selectedTerm }
            .map { it.classGroup }
            .distinct()
            .sorted()
    }

    val filtered = remember(records, selectedTerm, selectedClass) {
        records.filter { r ->
            r.term == selectedTerm && (selectedClass == null || r.classGroup == selectedClass)
        }
    }

    val totalAbsences = filtered.sumOf { it.absencesCount }
    val avgContinuous = if (filtered.isEmpty()) 0.0 else filtered.map { it.computeContinuousEvalScore() }.average()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("attendance_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.HowToReg,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "دفتر الغيابات والمشاركة الصفيّة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = "يحسب نقطة التقويم المستمر تلقائياً (سلوك 40% + مشاركة 40% + مواظبة 20%) مع ترحيلها لدفتر التنقيط بنقرة واحدة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "التلاميذ: ${filtered.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "مجموع الغيابات: $totalAbsences",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "متوسط التقويم: ${String.format(Locale.US, "%.1f", avgContinuous)}/20",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (filtered.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { onSyncAllToGradebook(filtered) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sync_all_attendance_gradebook_btn")
                            ) {
                                Icon(Icons.Rounded.SyncAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ترحيل القسم كاملاً لدفتر التنقيط (${filtered.size})")
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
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
                                Icons.Rounded.HowToReg,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "لا توجد سجلات حضور ومشاركة بعد",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "أضف التلاميذ لمتابعة الغيابات والتأخرات والمشاركة اليومية وترحيل نقطة التقويم المستمر إلى دفتر التنقيط.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { rec ->
                    val evalScore = rec.computeContinuousEvalScore()
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingRecord = rec }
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
                                        text = rec.studentName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "القسم: ${rec.classGroup} • ${MathLevel.fromCode(rec.level).shortLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "تقويم: ${String.format(Locale.US, "%.1f", evalScore)}/20",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    IconButton(onClick = { onDeleteRecord(rec.id) }) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            // Quick interactive steppers right on the card
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QuickCounterPill(
                                    label = "غياب",
                                    count = rec.absencesCount,
                                    onIncrement = {
                                        onSaveRecord(
                                            rec.copy(
                                                absencesCount = (rec.absencesCount + 1L).coerceAtMost(60L),
                                                lastSessionDate = todayStr
                                            )
                                        ) {}
                                    },
                                    onDecrement = {
                                        if (rec.absencesCount > 0L) {
                                            onSaveRecord(rec.copy(absencesCount = rec.absencesCount - 1L)) {}
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                QuickCounterPill(
                                    label = "تأخر",
                                    count = rec.latesCount,
                                    onIncrement = {
                                        onSaveRecord(
                                            rec.copy(
                                                latesCount = (rec.latesCount + 1L).coerceAtMost(60L),
                                                lastSessionDate = todayStr
                                            )
                                        ) {}
                                    },
                                    onDecrement = {
                                        if (rec.latesCount > 0L) {
                                            onSaveRecord(rec.copy(latesCount = rec.latesCount - 1L)) {}
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                QuickCounterPill(
                                    label = "مشاركة /20",
                                    count = rec.participationPoints,
                                    onIncrement = {
                                        onSaveRecord(
                                            rec.copy(
                                                participationPoints = (rec.participationPoints + 1L).coerceAtMost(20L),
                                                lastSessionDate = todayStr
                                            )
                                        ) {}
                                    },
                                    onDecrement = {
                                        if (rec.participationPoints > 0L) {
                                            onSaveRecord(rec.copy(participationPoints = rec.participationPoints - 1L)) {}
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "السلوك: ${rec.behaviorScore}/20" +
                                        if (rec.note.isNotBlank()) " • ${rec.note}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                FilledTonalButton(
                                    onClick = { onSyncToGradebook(rec) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("sync_attendance_grade_${rec.id}")
                                ) {
                                    Icon(Icons.Rounded.SyncAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ترحيل للتقويم", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingRecord = AttendanceRecord(
                    classGroup = selectedClass ?: "4م1",
                    level = MathLevel.AM4.code,
                    term = selectedTerm,
                    lastSessionDate = todayStr
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_attendance_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "إضافة تلميذ للغيابات")
        }
    }

    if (editingRecord != null) {
        AttendanceEditorDialog(
            initial = editingRecord!!,
            onDismiss = { editingRecord = null },
            onSave = { updated ->
                onSaveRecord(updated) { editingRecord = null }
            }
        )
    }
}

@Composable
private fun QuickCounterPill(
    label: String,
    count: Long,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "نقص $label", modifier = Modifier.size(16.dp))
                }
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "زيادة $label", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttendanceEditorDialog(
    initial: AttendanceRecord,
    onDismiss: () -> Unit,
    onSave: (AttendanceRecord) -> Unit
) {
    var studentName by remember { mutableStateOf(initial.studentName) }
    var classGroup by remember { mutableStateOf(initial.classGroup) }
    var level by remember { mutableStateOf(initial.level) }
    var term by remember { mutableStateOf(initial.term) }
    var absences by remember { mutableLongStateOf(initial.absencesCount) }
    var lates by remember { mutableLongStateOf(initial.latesCount) }
    var participation by remember { mutableLongStateOf(initial.participationPoints) }
    var behavior by remember { mutableLongStateOf(initial.behaviorScore) }
    var note by remember { mutableStateOf(initial.note) }

    val previewScore = initial.copy(
        absencesCount = absences,
        latesCount = lates,
        participationPoints = participation,
        behaviorScore = behavior
    ).computeContinuousEvalScore()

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
                    text = if (initial.id.isBlank()) "إضافة تلميذ لدفتر المتابعة" else "تعديل سجل المتابعة",
                    style = MaterialTheme.typography.headlineSmall
                )
                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it },
                    label = { Text("الاسم واللقب *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("attendance_student_name_input")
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
                    QuickCounterPill(
                        label = "الغيابات",
                        count = absences,
                        onIncrement = { absences = (absences + 1L).coerceAtMost(60L) },
                        onDecrement = { if (absences > 0L) absences -= 1L },
                        modifier = Modifier.weight(1f)
                    )
                    QuickCounterPill(
                        label = "التأخرات",
                        count = lates,
                        onIncrement = { lates = (lates + 1L).coerceAtMost(60L) },
                        onDecrement = { if (lates > 0L) lates -= 1L },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickCounterPill(
                        label = "المشاركة /20",
                        count = participation,
                        onIncrement = { participation = (participation + 1L).coerceAtMost(20L) },
                        onDecrement = { if (participation > 0L) participation -= 1L },
                        modifier = Modifier.weight(1f)
                    )
                    QuickCounterPill(
                        label = "السلوك /20",
                        count = behavior,
                        onIncrement = { behavior = (behavior + 1L).coerceAtMost(20L) },
                        onDecrement = { if (behavior > 0L) behavior -= 1L },
                        modifier = Modifier.weight(1f)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "نقطة التقويم المستمر المقترحة: ${String.format(Locale.US, "%.1f", previewScore)} / 20",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظة سلوكية أو بيداغوجية") },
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
                                initial.copy(
                                    studentName = studentName,
                                    classGroup = classGroup,
                                    level = level,
                                    term = term,
                                    absencesCount = absences,
                                    latesCount = lates,
                                    participationPoints = participation,
                                    behaviorScore = behavior,
                                    note = note
                                )
                            )
                        },
                        enabled = studentName.isNotBlank() && classGroup.isNotBlank(),
                        modifier = Modifier.testTag("save_attendance_button")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        }
    }
}
