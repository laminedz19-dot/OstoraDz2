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
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.AlgerianCurriculumCatalog
import com.example.data.LessonNote
import com.example.data.MathLevel
import com.example.data.SchoolDay
import com.example.data.TeacherProfile
import com.example.data.TimetableSlot
import com.example.data.WordDocxExportHelper
import java.util.Calendar
import java.util.Locale

@Composable
fun TimetableTab(
    slots: List<TimetableSlot>,
    notes: List<LessonNote>,
    profile: TeacherProfile? = null,
    onSaveSlot: (TimetableSlot, () -> Unit) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onLogSlotToDaily: (TimetableSlot, String, String, String?) -> Unit,
    onOpenReminders: () -> Unit = {},
    onMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val todayDay = remember {
        SchoolDay.fromCalendarDayOfWeek(Calendar.getInstance().get(Calendar.DAY_OF_WEEK))
    }
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Daily, 1 = Full Week
    var selectedDayIndex by remember { mutableLongStateOf(todayDay.index) }
    var editingSlot by remember { mutableStateOf<TimetableSlot?>(null) }
    var loggingSlot by remember { mutableStateOf<TimetableSlot?>(null) }

    val daySlots = remember(slots, selectedDayIndex) {
        slots.filter { it.dayOfWeek == selectedDayIndex }.sortedBy { it.startTime }
    }

    val nextTodaySlot = remember(slots, todayDay) {
        val now = Calendar.getInstance()
        val nowStr = String.format(Locale.US, "%02d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
        val todayList = slots.filter { it.dayOfWeek == todayDay.index }.sortedBy { it.startTime }
        todayList.firstOrNull { it.endTime >= nowStr } ?: todayList.firstOrNull()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("timetable_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header summary, next class reminder & Word export
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "جدول التوقيت الأسبوعي (الأحد – الخميس)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "إجمالي الحصص المسجلة: ${slots.size} حصة أسبوعياً",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = onOpenReminders,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("timetable_reminders_btn")
                                ) {
                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تذكيرات", style = MaterialTheme.typography.labelSmall)
                                }
                                if (slots.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = {
                                            WordDocxExportHelper.exportAndShareTimetableDocx(context, slots, profile)
                                                .onFailure { onMessage("تعذر تصدير جدول التوقيت: ${it.localizedMessage}") }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("export_timetable_word_btn")
                                    ) {
                                        Icon(Icons.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Word", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        if (nextTodaySlot != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "حصة اليوم (${todayDay.arabicLabel}): ${nextTodaySlot.startTime} - ${nextTodaySlot.endTime} • القسم ${nextTodaySlot.classGroup}" +
                                            (if (nextTodaySlot.room.isNotBlank()) " (${nextTodaySlot.room})" else ""),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = viewMode == 0,
                                onClick = { viewMode = 0 },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) {
                                Text("عرض يومي")
                            }
                            SegmentedButton(
                                selected = viewMode == 1,
                                onClick = { viewMode = 1 },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) {
                                Text("الأسبوع الكامل")
                            }
                        }
                    }
                }
            }

            if (viewMode == 1) {
                // Full Week Summary Grid (Sun - Thu)
                items(SchoolDay.entries) { day ->
                    val listForDay = slots.filter { it.dayOfWeek == day.index }.sortedBy { it.startTime }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = day.arabicLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${listForDay.size} حصص",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (listForDay.isEmpty()) {
                                Text(
                                    text = "لا توجد حصص مبرمجة في هذا اليوم",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                listForDay.forEach { slot ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { loggingSlot = slot }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${slot.startTime} - ${slot.endTime}  •  ${slot.classGroup}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (slot.linkedNoteTitle.isNotBlank()) {
                                                    Text(
                                                        text = slot.linkedNoteTitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "ترحيل ←",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Daily Filter Chips
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SchoolDay.entries) { day ->
                            val count = slots.count { it.dayOfWeek == day.index }
                            FilterChip(
                                selected = selectedDayIndex == day.index,
                                onClick = { selectedDayIndex = day.index },
                                label = {
                                    Text(if (count > 0) "${day.arabicLabel} ($count)" else day.arabicLabel)
                                }
                            )
                        }
                    }
                }

                if (daySlots.isEmpty()) {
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
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "لا توجد حصص مسجلة ليوم ${SchoolDay.fromIndex(selectedDayIndex).arabicLabel}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "أضف حصصك الأسبوعية واربط كل حصة بمذكرتها لترحيلها إلى دفتر النصوص وتحديث التدرج السنوي تلقائياً.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(daySlots, key = { it.id }) { slot ->
                        TimetableSlotCard(
                            slot = slot,
                            onEdit = { editingSlot = slot },
                            onDelete = { onDeleteSlot(slot.id) },
                            onLog = { loggingSlot = slot }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingSlot = TimetableSlot(
                    dayOfWeek = selectedDayIndex,
                    startTime = "08:00",
                    endTime = "09:00",
                    classGroup = "4م1",
                    level = MathLevel.AM4.code
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_timetable_slot_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "إضافة حصة في جدول التوقيت")
        }
    }

    if (editingSlot != null) {
        TimetableSlotEditorDialog(
            initial = editingSlot!!,
            notes = notes,
            onDismiss = { editingSlot = null },
            onSave = { updated ->
                onSaveSlot(updated) { editingSlot = null }
            }
        )
    }

    if (loggingSlot != null) {
        LogSlotToNotebookDialog(
            slot = loggingSlot!!,
            completedResources = profile?.completedResources.orEmpty().toSet(),
            onDismiss = { loggingSlot = null },
            onConfirm = { homework, obs, resourceKey ->
                val target = loggingSlot!!
                loggingSlot = null
                onLogSlotToDaily(target, homework, obs, resourceKey)
            }
        )
    }
}

@Composable
private fun TimetableSlotCard(
    slot: TimetableSlot,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLog: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${slot.startTime} - ${slot.endTime}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "القسم ${slot.classGroup}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = MathLevel.fromCode(slot.level).arabicLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (slot.room.isNotBlank()) {
                    Text(
                        text = "القاعة: ${slot.room}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (slot.linkedNoteTitle.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "المذكرة المرتبطة: ${slot.linkedNoteTitle}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            FilledTonalButton(
                onClick = onLog,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("log_slot_to_daily_${slot.id}")
            ) {
                Icon(Icons.Rounded.Book, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("ترحيل لدفتر النصوص وتحديث التدرج", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogSlotToNotebookDialog(
    slot: TimetableSlot,
    completedResources: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (homework: String, observation: String, markResourceKey: String?) -> Unit
) {
    var homework by remember { mutableStateOf("") }
    var observation by remember { mutableStateOf("") }
    val level = MathLevel.fromCode(slot.level)
    val remainingResources = remember(level, completedResources) {
        AlgerianCurriculumCatalog.allResourcesForLevel(level)
            .filter { it.key !in completedResources }
            .take(6)
    }
    var selectedResourceKey by remember { mutableStateOf<String?>(null) }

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
                    text = "ترحيل حصة ${slot.classGroup} إلى دفتر النصوص",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "العنوان: ${slot.linkedNoteTitle.ifBlank { "حصة رياضيات (${slot.startTime} - ${slot.endTime})" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = homework,
                    onValueChange = { homework = it },
                    label = { Text("الواجب المنزلي / التمارين المقترحة (اختياري)") },
                    placeholder = { Text("مثال: تمرين 4 و 5 ص 26 من الكتاب المدرسي") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = observation,
                    onValueChange = { observation = it },
                    label = { Text("ملاحظة حول سير الحصة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (remainingResources.isNotEmpty()) {
                    Text(
                        text = "تحديث التدرج السنوي تلقائياً (تأشير مورد منجز لـ ${level.shortLabel}):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        remainingResources.forEach { res ->
                            FilterChip(
                                selected = selectedResourceKey == res.key,
                                onClick = {
                                    selectedResourceKey = if (selectedResourceKey == res.key) null else res.key
                                },
                                leadingIcon = if (selectedResourceKey == res.key) {
                                    { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                label = {
                                    Text(
                                        text = res.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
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
                        onClick = { onConfirm(homework, observation, selectedResourceKey) },
                        modifier = Modifier.testTag("confirm_log_slot_btn")
                    ) {
                        Text("تسجيل في دفتر النصوص")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimetableSlotEditorDialog(
    initial: TimetableSlot,
    notes: List<LessonNote>,
    onDismiss: () -> Unit,
    onSave: (TimetableSlot) -> Unit
) {
    var dayOfWeek by remember { mutableLongStateOf(initial.dayOfWeek) }
    var startTime by remember { mutableStateOf(initial.startTime) }
    var endTime by remember { mutableStateOf(initial.endTime) }
    var classGroup by remember { mutableStateOf(initial.classGroup) }
    var level by remember { mutableStateOf(initial.level) }
    var room by remember { mutableStateOf(initial.room) }
    var linkedNoteId by remember { mutableStateOf(initial.linkedNoteId) }
    var linkedNoteTitle by remember { mutableStateOf(initial.linkedNoteTitle) }

    val quickTimes = listOf("08:00" to "09:00", "09:00" to "10:00", "10:15" to "11:15", "11:15" to "12:15", "14:00" to "15:00", "15:00" to "16:00")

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
                    text = if (initial.id.isBlank()) "إضافة حصة في جدول التوقيت" else "تعديل الحصة",
                    style = MaterialTheme.typography.headlineSmall
                )

                Text("اليوم", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SchoolDay.entries.forEach { d ->
                        FilterChip(
                            selected = dayOfWeek == d.index,
                            onClick = { dayOfWeek = d.index },
                            label = { Text(d.arabicLabel) }
                        )
                    }
                }

                Text("التوقيت السريع", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickTimes.forEach { (st, en) ->
                        FilterChip(
                            selected = startTime == st && endTime == en,
                            onClick = {
                                startTime = st
                                endTime = en
                            },
                            label = { Text("$st - $en", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("من *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("إلى *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = classGroup,
                        onValueChange = { classGroup = it },
                        label = { Text("القسم (مثلاً 4م1) *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("slot_class_input")
                    )
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it },
                        label = { Text("القاعة / المخبر") },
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

                OutlinedTextField(
                    value = linkedNoteTitle,
                    onValueChange = {
                        linkedNoteTitle = it
                        linkedNoteId = ""
                    },
                    label = { Text("عنوان الدرس / المذكرة المرتبطة") },
                    modifier = Modifier.fillMaxWidth()
                )

                val matchingNotes = notes.filter { it.level == level }.ifEmpty { notes }.take(6)
                if (matchingNotes.isNotEmpty()) {
                    Text(
                        text = "أو اربط مباشرة بمذكرة من مكتبتك:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        matchingNotes.forEach { note ->
                            FilterChip(
                                selected = linkedNoteId == note.id,
                                onClick = {
                                    linkedNoteId = note.id
                                    linkedNoteTitle = note.resourceTitle
                                },
                                label = {
                                    Text(
                                        text = note.resourceTitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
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
                        onClick = {
                            onSave(
                                initial.copy(
                                    dayOfWeek = dayOfWeek,
                                    startTime = startTime,
                                    endTime = endTime,
                                    classGroup = classGroup,
                                    level = level,
                                    room = room,
                                    linkedNoteId = linkedNoteId,
                                    linkedNoteTitle = linkedNoteTitle
                                )
                            )
                        },
                        enabled = classGroup.isNotBlank() && startTime.isNotBlank() && endTime.isNotBlank(),
                        modifier = Modifier.testTag("save_timetable_slot_button")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        }
    }
}
