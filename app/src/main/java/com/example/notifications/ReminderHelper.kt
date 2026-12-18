package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.SchoolDay
import com.example.data.SubscriptionStatus
import com.example.data.TeacherProfile
import com.example.data.TimetableSlot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "تذكير بيداغوجي — OstoraDz" }
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty().ifBlank { "حان موعد النشاط المبرمج في قسمك." }
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 1001)
        ReminderScheduler.showImmediateNotification(context, title, body, notifId)
    }

    companion object {
        const val EXTRA_TITLE = "extra_reminder_title"
        const val EXTRA_BODY = "extra_reminder_body"
        const val EXTRA_NOTIF_ID = "extra_reminder_notif_id"
    }
}

object ReminderScheduler {
    private const val TAG = "ReminderScheduler"
    private const val CHANNEL_ID = "ostoradz_pedagogical_reminders"
    private const val CHANNEL_NAME = "تنبيهات الحصص والمهام التربوية"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "إشعارات مواعيد الحصص الأسبوعية، الفروض، ومراقبة الكراريس"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun showImmediateNotification(
        context: Context,
        title: String,
        body: String,
        notificationId: Int = 2001
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (se: SecurityException) {
            Log.w(TAG, "Notification permission missing at notify time", se)
        }
    }

    fun scheduleClassReminders(
        context: Context,
        slots: List<TimetableSlot>,
        leadMinutes: Int
    ): Int {
        if (slots.isEmpty()) return 0
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return 0
        var scheduledCount = 0

        slots.take(30).forEachIndexed { idx, slot ->
            val triggerMillis = computeNextTriggerMillis(slot, leadMinutes) ?: return@forEachIndexed
            val reqCode = 4000 + (slot.id.hashCode().and(0x0FFF)) + idx
            val title = "تذكير بحصة: ${slot.classGroup}"
            val roomLabel = if (slot.room.isNotBlank()) " — ${slot.room}" else ""
            val body = "${slot.linkedNoteTitle.ifBlank { "حصة رياضيات" }}$roomLabel على الساعة ${slot.startTime} (بعد $leadMinutes د)"

            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra(ReminderReceiver.EXTRA_TITLE, title)
                putExtra(ReminderReceiver.EXTRA_BODY, body)
                putExtra(ReminderReceiver.EXTRA_NOTIF_ID, reqCode)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // Use battery-friendly inexact alarm API (Play-compliant without SCHEDULE_EXACT_ALARM)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            scheduledCount += 1
        }
        return scheduledCount
    }

    private fun computeNextTriggerMillis(slot: TimetableSlot, leadMinutes: Int): Long? {
        val parts = slot.startTime.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull()?.coerceIn(0, 23) ?: return null
        val minute = parts[1].toIntOrNull()?.coerceIn(0, 59) ?: return null

        val targetDayOfWeek = when (slot.dayOfWeek) {
            SchoolDay.SUNDAY.index -> Calendar.SUNDAY
            SchoolDay.MONDAY.index -> Calendar.MONDAY
            SchoolDay.TUESDAY.index -> Calendar.TUESDAY
            SchoolDay.WEDNESDAY.index -> Calendar.WEDNESDAY
            SchoolDay.THURSDAY.index -> Calendar.THURSDAY
            else -> Calendar.SUNDAY
        }

        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, targetDayOfWeek)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, -leadMinutes)
        }
        if (target.timeInMillis <= now.timeInMillis) {
            target.add(Calendar.WEEK_OF_YEAR, 1)
        }
        return target.timeInMillis
    }

    private const val SUB_REMINDER_PREFS = "ostora_sub_reminder_prefs_v1"
    private const val KEY_LAST_EXPIRY_NOTICE_DAY = "last_expiry_notice_day"
    private const val SUB_EXPIRY_NOTIF_ID = 5055

    /**
     * Notifies the teacher at most once per calendar day when:
     * - Active paid subscription has 1..7 days remaining, OR
     * - Free trial has 1 day remaining.
     */
    fun maybeNotifySubscriptionExpiry(
        context: Context,
        profile: TeacherProfile?,
        isAdmin: Boolean
    ) {
        if (isAdmin || profile == null) return
        if (!hasNotificationPermission(context)) return

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val prefs = context.applicationContext.getSharedPreferences(SUB_REMINDER_PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_EXPIRY_NOTICE_DAY, null) == today) return

        val effective = profile.effectiveStatus()
        val messagePair: Pair<String, String>? = when {
            effective == SubscriptionStatus.ACTIVE -> {
                val daysLeft = profile.activeDaysRemaining()
                if (daysLeft != null && daysLeft in 1..7) {
                    val title = "تذكير بتجديد اشتراك OstoraDz Pro"
                    val body = if (daysLeft == 1) {
                        "يتبقى يوم واحد على انتهاء اشتراكك. جدّد الآن عبر رمز التفعيل أو بريدي موب لضمان استمرار تصدير PDF و Word."
                    } else {
                        "يتبقى $daysLeft أيام على انتهاء اشتراكك. يمكنك التجديد مبكراً من صفحة الاشتراك."
                    }
                    title to body
                } else null
            }
            profile.isTrialActive() && profile.trialDaysRemaining() == 1 -> {
                "اليوم الأخير من الفترة التجريبية" to
                    "تنتهي الفترة التجريبية المجانية غداً. فعّل باقتك للاستمرار في إنشاء وتصدير المذكرات والفروض بلا حدود."
            }
            else -> null
        }

        if (messagePair != null) {
            showImmediateNotification(
                context = context,
                title = messagePair.first,
                body = messagePair.second,
                notificationId = SUB_EXPIRY_NOTIF_ID
            )
            prefs.edit().putString(KEY_LAST_EXPIRY_NOTICE_DAY, today).apply()
        }
    }
}
