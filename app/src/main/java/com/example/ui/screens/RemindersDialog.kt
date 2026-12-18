package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.OstoraUserPrefs
import com.example.data.PedagogicalTask
import com.example.data.TaskCategory
import com.example.data.TimetableSlot
import com.example.notifications.ReminderScheduler

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemindersDialog(
    prefs: OstoraUserPrefs,
    timetableSlots: List<TimetableSlot>,
    onUpdateClassReminders: (Boolean, Int) -> Unit,
    onSaveTasks: (List<PedagogicalTask>) -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var remindersEnabled by remember(prefs.classRemindersEnabled) { mutableStateOf(prefs.classRemindersEnabled) }
    var leadMinutes by remember(prefs.reminderLeadMinutes) { mutableIntStateOf(prefs.reminderLeadMinutes) }
    var hasPermission by remember { mutableStateOf(ReminderScheduler.hasNotificationPermission(context)) }

    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskCategory by remember { mutableStateOf(TaskCategory.EXAM) }
    var newTaskClass by remember { mutableStateOf("") }
    var newTaskDue by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) {
            ReminderScheduler.ensureChannel(context)
            onMessage("تم تفعيل إذن الإشعارات بنجاح")
        } else {
            onMessage("لم يتم منح إذن الإشعارات — يمكنك تفعيله من إعدادات التطبيق")
        }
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
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "التنبيهات والمهام التربوية",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_reminders_dialog")) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel))
                    }
                }

                if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "إذن الإشعارات غير مفعّل بعد على هذا الجهاز.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Button(
                                onClick = {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("request_notifications_perm_btn")
                            ) {
                                Text("السماح بالإشعارات")
                            }
                        }
                    }
                }

                // Class Reminders Config Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تذكير الحصص الأسبوعية",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "تنبيه تلقائي قبل بداية الحصة حسب جدول التوقيت (${timetableSlots.size} حصة)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = remindersEnabled,
                                onCheckedChange = { checked ->
                                    remindersEnabled = checked
                                    onUpdateClassReminders(checked, leadMinutes)
                                },
                                modifier = Modifier.testTag("toggle_class_reminders_switch")
                            )
                        }

                        Text(
                            text = "التنبيه قبل الحصة بـ:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15).forEach { mins ->
                                FilterChip(
                                    selected = leadMinutes == mins,
                                    onClick = {
                                        leadMinutes = mins
                                        onUpdateClassReminders(remindersEnabled, mins)
                                    },
                                    label = { Text("$mins دقائق") }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@FilledTonalButton
                                    }
                                    if (timetableSlots.isEmpty()) {
                                        onMessage("أضف حصصك في جدول التوقيت أولاً ثم قم بالجدولة.")
                                    } else {
                                        val count = ReminderScheduler.scheduleClassReminders(
                                            context = context,
                                            slots = timetableSlots,
                                            leadMinutes = leadMinutes
                                        )
                                        onUpdateClassReminders(true, leadMinutes)
                                        remindersEnabled = true
                                        onMessage("تمت جدولة تنبيهات $count حصة أسبوعية (قبل $leadMinutes د)")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("schedule_class_reminders_btn")
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("جدولة الحصص الآن", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@OutlinedButton
                                    }
                                    ReminderScheduler.showImmediateNotification(
                                        context = context,
                                        title = "OstoraDz — تجربة التنبيه",
                                        body = "إشعارات الحصص والمهام البيداغوجية تعمل بنجاح على جهازك."
                                    )
                                    onMessage("تم إرسال إشعار تجريبي")
                                },
                                modifier = Modifier
                                    .weight(0.9f)
                                    .heightIn(min = 48.dp)
                                    .testTag("test_notification_btn")
                            ) {
                                Text("تجربة إشعار", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Pedagogical Tasks Section
                Text(
                    text = "قائمة مهام الأستاذ التربوية (${prefs.tasks.count { !it.completed }} متبقية)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = newTaskTitle,
                    onValueChange = { newTaskTitle = it.take(100) },
                    label = { Text("عنوان المهمة (مثلاً: مراقبة كراريس 4م1)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_task_title_input")
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = newTaskCategory == cat,
                            onClick = { newTaskCategory = cat },
                            label = { Text(cat.arabicLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTaskClass,
                        onValueChange = { newTaskClass = it.take(20) },
                        label = { Text("القسم (اختياري)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newTaskDue,
                        onValueChange = { newTaskDue = it.take(24) },
                        label = { Text("الموعد (مثلاً: غداً)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        val trimmed = newTaskTitle.trim()
                        if (trimmed.isNotEmpty()) {
                            val updated = listOf(
                                PedagogicalTask(
                                    title = trimmed,
                                    category = newTaskCategory,
                                    classGroup = newTaskClass.trim(),
                                    dueLabel = newTaskDue.trim()
                                )
                            ) + prefs.tasks
                            onSaveTasks(updated)
                            newTaskTitle = ""
                            newTaskClass = ""
                            newTaskDue = ""
                            onMessage("تمت إضافة المهمة التربوية")
                        }
                    },
                    enabled = newTaskTitle.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("add_pedagogical_task_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إضافة مهمة جديدة")
                }

                if (prefs.tasks.isEmpty()) {
                    Text(
                        text = "لا توجد مهام مسجلة حالياً — أضف مواعيد الفروض أو تصحيح الكراريس أعلاه.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        prefs.tasks.forEach { task ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = task.completed,
                                        onCheckedChange = { checked ->
                                            val updated = prefs.tasks.map {
                                                if (it.id == task.id) it.copy(completed = checked) else it
                                            }
                                            onSaveTasks(updated)
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                        val meta = buildList {
                                            add(task.category.arabicLabel)
                                            if (task.classGroup.isNotBlank()) add(task.classGroup)
                                            if (task.dueLabel.isNotBlank()) add(task.dueLabel)
                                        }.joinToString(" • ")
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onSaveTasks(prefs.tasks.filterNot { it.id == task.id })
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("إغلاق")
                    }
                }
            }
        }
    }
}
