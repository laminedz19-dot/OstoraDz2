package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.ostoraPrefsDataStore by preferencesDataStore(name = "ostora_settings")

enum class AppThemeMode(val code: String, val arabicLabel: String) {
    SYSTEM("SYSTEM", "تلقائي (حسب الجهاز)"),
    LIGHT("LIGHT", "الوضع النهاري"),
    DARK("DARK", "الوضع الليلي");

    companion object {
        fun fromCode(raw: String?): AppThemeMode =
            entries.firstOrNull { it.code == raw } ?: SYSTEM
    }
}

enum class TaskCategory(val code: String, val arabicLabel: String) {
    EXAM("EXAM", "فرض / اختبار"),
    NOTEBOOK("NOTEBOOK", "مراقبة الكراريس"),
    SUMMONS("SUMMONS", "استدعاء ولي أمر"),
    PREP("PREP", "تحضير مذكرة"),
    COUNCIL("COUNCIL", "مجلس قسم");

    companion object {
        fun fromCode(raw: String): TaskCategory =
            entries.firstOrNull { it.code == raw } ?: PREP
    }
}

data class PedagogicalTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: TaskCategory = TaskCategory.PREP,
    val classGroup: String = "",
    val dueLabel: String = "",
    val completed: Boolean = false
)

data class OstoraUserPrefs(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val classRemindersEnabled: Boolean = true,
    val reminderLeadMinutes: Int = 10,
    val tasks: List<PedagogicalTask> = emptyList(),
    val teacherSignatureData: String = "",
    val biometricLockEnabled: Boolean = false
)

class AppPreferencesRepository(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CLASS_REMINDERS_ENABLED = booleanPreferencesKey("class_reminders_enabled")
        val REMINDER_LEAD_MINUTES = intPreferencesKey("reminder_lead_minutes")
        val TASKS_SERIALIZED = stringPreferencesKey("pedagogical_tasks_v1")
        val TEACHER_SIGNATURE_DATA = stringPreferencesKey("teacher_signature_data_v1")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled_v1")
    }

    val preferencesFlow: Flow<OstoraUserPrefs> = appContext.ostoraPrefsDataStore.data.map { prefs ->
        OstoraUserPrefs(
            themeMode = AppThemeMode.fromCode(prefs[Keys.THEME_MODE]),
            classRemindersEnabled = prefs[Keys.CLASS_REMINDERS_ENABLED] ?: true,
            reminderLeadMinutes = prefs[Keys.REMINDER_LEAD_MINUTES] ?: 10,
            tasks = decodeTasks(prefs[Keys.TASKS_SERIALIZED].orEmpty()),
            teacherSignatureData = prefs[Keys.TEACHER_SIGNATURE_DATA].orEmpty(),
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        appContext.ostoraPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.code
        }
    }

    suspend fun setClassReminders(enabled: Boolean, leadMinutes: Int) {
        appContext.ostoraPrefsDataStore.edit { prefs ->
            prefs[Keys.CLASS_REMINDERS_ENABLED] = enabled
            prefs[Keys.REMINDER_LEAD_MINUTES] = leadMinutes.coerceIn(5, 60)
        }
    }

    suspend fun saveTasks(tasks: List<PedagogicalTask>) {
        appContext.ostoraPrefsDataStore.edit { prefs ->
            prefs[Keys.TASKS_SERIALIZED] = encodeTasks(tasks)
        }
    }

    suspend fun setTeacherSignature(signatureData: String) {
        appContext.ostoraPrefsDataStore.edit { prefs ->
            prefs[Keys.TEACHER_SIGNATURE_DATA] = signatureData.take(24_000)
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        appContext.ostoraPrefsDataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = enabled
        }
    }

    private fun encodeTasks(tasks: List<PedagogicalTask>): String {
        return tasks.take(60).joinToString("\n") { task ->
            val safeId = sanitizeField(task.id)
            val safeTitle = sanitizeField(task.title)
            val safeCls = sanitizeField(task.classGroup)
            val safeDue = sanitizeField(task.dueLabel)
            listOf(
                safeId,
                safeTitle,
                task.category.code,
                safeCls,
                safeDue,
                if (task.completed) "1" else "0"
            ).joinToString("\u001F")
        }
    }

    private fun decodeTasks(raw: String): List<PedagogicalTask> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split("\u001F")
                if (parts.size < 6) return@mapNotNull null
                val title = parts[1].trim()
                if (title.isEmpty()) return@mapNotNull null
                PedagogicalTask(
                    id = parts[0].ifBlank { UUID.randomUUID().toString() },
                    title = title,
                    category = TaskCategory.fromCode(parts[2]),
                    classGroup = parts[3],
                    dueLabel = parts[4],
                    completed = parts[5] == "1"
                )
            }
            .toList()
    }

    private fun sanitizeField(value: String): String =
        value.replace("\u001F", " ").replace("\n", " ").replace("\r", " ").trim()
}
