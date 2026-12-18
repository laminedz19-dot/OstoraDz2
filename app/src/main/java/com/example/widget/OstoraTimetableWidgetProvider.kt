package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.SchoolDay
import com.example.data.TimetableSlot
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class OstoraTimetableWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidgetInstance(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private const val PREFS_NAME = "ostora_widget_snapshot_v1"
        private const val KEY_TEACHER_NAME = "teacher_name"
        private const val KEY_SLOTS_JSON = "slots_json"

        fun updateSnapshot(
            context: Context,
            teacherName: String,
            slots: List<TimetableSlot>
        ) {
            val appContext = context.applicationContext
            val arr = JSONArray()
            slots.take(40).forEach { slot ->
                arr.put(
                    JSONObject().apply {
                        put("dayOfWeek", slot.dayOfWeek)
                        put("startTime", slot.startTime)
                        put("endTime", slot.endTime)
                        put("classGroup", slot.classGroup)
                        put("room", slot.room)
                        put("linkedNoteTitle", slot.linkedNoteTitle)
                    }
                )
            }
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_TEACHER_NAME, teacherName.trim())
                .putString(KEY_SLOTS_JSON, arr.toString())
                .apply()

            refreshAllWidgets(appContext)
        }

        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, OstoraTimetableWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                for (id in ids) {
                    updateWidgetInstance(context, manager, id)
                }
            }
        }

        private fun updateWidgetInstance(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val teacherName = prefs.getString(KEY_TEACHER_NAME, "").orEmpty()
            val rawJson = prefs.getString(KEY_SLOTS_JSON, "[]").orEmpty()
            val slots = parseSlots(rawJson)
            val next = findNextSlot(slots)

            val views = RemoteViews(context.packageName, R.layout.widget_timetable)

            val headerText = if (teacherName.isNotBlank()) {
                "OstoraDz • أ. $teacherName"
            } else {
                "OstoraDz • حصتي القادمة"
            }
            views.setTextViewText(R.id.widget_header_title, headerText)

            if (next == null) {
                views.setTextViewText(R.id.widget_day_badge, "جدول التوقيت")
                views.setTextViewText(R.id.widget_class_title, "لا توجد حصص مضافة بعد")
                views.setTextViewText(R.id.widget_time_room, "اضغط لإضافة حصصك الأسبوعية في التطبيق")
                views.setTextViewText(R.id.widget_note_subtitle, "")
            } else {
                val (slot, isToday) = next
                val dayLabel = if (isToday) "اليوم • ${SchoolDay.fromIndex(slot.dayOfWeek).arabicLabel}"
                else SchoolDay.fromIndex(slot.dayOfWeek).arabicLabel
                val roomPart = if (slot.room.isNotBlank()) "  •  ${slot.room}" else ""
                views.setTextViewText(R.id.widget_day_badge, dayLabel)
                views.setTextViewText(R.id.widget_class_title, "القسم: ${slot.classGroup}")
                views.setTextViewText(
                    R.id.widget_time_room,
                    "${slot.startTime} - ${slot.endTime}$roomPart"
                )
                views.setTextViewText(
                    R.id.widget_note_subtitle,
                    slot.linkedNoteTitle.ifBlank { "اضغط لفتح المذكرة أو تسجيل الدرس" }
                )
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                9100,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            manager.updateAppWidget(appWidgetId, views)
        }

        private data class CachedSlot(
            val dayOfWeek: Long,
            val startTime: String,
            val endTime: String,
            val classGroup: String,
            val room: String,
            val linkedNoteTitle: String
        )

        private fun parseSlots(rawJson: String): List<CachedSlot> {
            return runCatching {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            CachedSlot(
                                dayOfWeek = obj.optLong("dayOfWeek", 0L),
                                startTime = obj.optString("startTime", "08:00"),
                                endTime = obj.optString("endTime", "09:00"),
                                classGroup = obj.optString("classGroup", "قسم"),
                                room = obj.optString("room", ""),
                                linkedNoteTitle = obj.optString("linkedNoteTitle", "")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        private fun findNextSlot(slots: List<CachedSlot>): Pair<CachedSlot, Boolean>? {
            if (slots.isEmpty()) return null
            val cal = Calendar.getInstance()
            val todaySchoolIdx = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SUNDAY -> SchoolDay.SUNDAY.index
                Calendar.MONDAY -> SchoolDay.MONDAY.index
                Calendar.TUESDAY -> SchoolDay.TUESDAY.index
                Calendar.WEDNESDAY -> SchoolDay.WEDNESDAY.index
                Calendar.THURSDAY -> SchoolDay.THURSDAY.index
                else -> -1L
            }
            val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

            fun toMinutes(hhmm: String): Int {
                val parts = hhmm.trim().split(":")
                if (parts.size != 2) return 0
                val h = parts[0].toIntOrNull() ?: 0
                val m = parts[1].toIntOrNull() ?: 0
                return h * 60 + m
            }

            if (todaySchoolIdx >= 0L) {
                val remainingToday = slots
                    .filter { it.dayOfWeek == todaySchoolIdx && toMinutes(it.endTime) >= nowMinutes }
                    .minByOrNull { toMinutes(it.startTime) }
                if (remainingToday != null) {
                    return remainingToday to true
                }
            }

            val startSearch = if (todaySchoolIdx >= 0L) todaySchoolIdx else -1L
            val nextUpcoming = slots.minByOrNull { slot ->
                val rawDelta = ((slot.dayOfWeek - startSearch + 7) % 7).let { d ->
                    if (d <= 0L) 7L else d
                }
                rawDelta * 1440L + toMinutes(slot.startTime)
            }
            return nextUpcoming?.let { it to (it.dayOfWeek == todaySchoolIdx) }
        }
    }
}
