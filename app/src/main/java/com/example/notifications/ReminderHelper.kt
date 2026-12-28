package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.widget.QuickLaunchWidgetProvider
import java.util.Calendar

object ReminderHelper {
    const val CHANNEL_ID = "daily_practice_reminders"
    const val NOTIFICATION_ID = 4102
    const val EXTRA_LAUNCH_LIVE_VOICE = "com.example.EXTRA_LAUNCH_LIVE_VOICE"
    private const val REQUEST_CODE_ALARM = 4101
    private const val REQUEST_CODE_CONTENT = 4103
    private const val PREFS_NAME = "fluentai_widget_prefs"
    private const val KEY_STREAK = "streak_days"
    private const val KEY_DUE_CARDS = "due_cards"
    private const val KEY_TODAY_MINUTES = "today_minutes"
    private const val KEY_GOAL_MINUTES = "goal_minutes"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.reminder_channel_desc)
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleDailyReminder(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (!enabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        ensureChannel(context)
        val trigger = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            trigger.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent,
        )
    }

    fun showPracticeNotification(context: Context) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val streak = prefs.getInt(KEY_STREAK, 0)
        val dueCards = prefs.getInt(KEY_DUE_CARDS, 0)

        val title = if (streak > 0) {
            context.getString(R.string.reminder_notif_title_streak, streak)
        } else {
            context.getString(R.string.reminder_notif_title_default)
        }
        val body = if (dueCards > 0) {
            context.getString(R.string.reminder_notif_body_cards, dueCards)
        } else {
            context.getString(R.string.reminder_notif_body_default)
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_LAUNCH_LIVE_VOICE, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_CONTENT,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_fluentai)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            try {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            } catch (_: SecurityException) {
                // Notification permission may have been revoked concurrently.
            }
        }
    }

    fun updateWidgetStats(
        context: Context,
        streakDays: Int,
        dueCards: Int,
        todayMinutes: Int,
        goalMinutes: Int,
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_STREAK, streakDays)
            .putInt(KEY_DUE_CARDS, dueCards)
            .putInt(KEY_TODAY_MINUTES, todayMinutes)
            .putInt(KEY_GOAL_MINUTES, goalMinutes)
            .apply()
        QuickLaunchWidgetProvider.refreshAllWidgets(context)
    }

    fun readWidgetStats(context: Context): WidgetStats {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetStats(
            streakDays = prefs.getInt(KEY_STREAK, 0),
            dueCards = prefs.getInt(KEY_DUE_CARDS, 0),
            todayMinutes = prefs.getInt(KEY_TODAY_MINUTES, 0),
            goalMinutes = prefs.getInt(KEY_GOAL_MINUTES, 10),
        )
    }
}

data class WidgetStats(
    val streakDays: Int,
    val dueCards: Int,
    val todayMinutes: Int,
    val goalMinutes: Int,
)
