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
import com.example.notifications.ReminderHelper

class QuickLaunchWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun refreshAllWidgets(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, QuickLaunchWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                ids.forEach { id -> updateWidget(context, manager, id) }
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
        ) {
            val stats = ReminderHelper.readWidgetStats(context)
            val views = RemoteViews(context.packageName, R.layout.widget_quick_launch)

            val subtitle = when {
                stats.streakDays > 0 && stats.dueCards > 0 ->
                    context.getString(R.string.widget_stats_both, stats.streakDays, stats.dueCards)
                stats.streakDays > 0 ->
                    context.getString(R.string.widget_stats_streak, stats.streakDays, stats.todayMinutes, stats.goalMinutes)
                stats.dueCards > 0 ->
                    context.getString(R.string.widget_stats_cards, stats.dueCards)
                else ->
                    context.getString(R.string.widget_stats_default, stats.goalMinutes)
            }
            views.setTextViewText(R.id.widget_subtitle, subtitle)

            val launchLiveIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(ReminderHelper.EXTRA_LAUNCH_LIVE_VOICE, true)
            }
            val livePendingIntent = PendingIntent.getActivity(
                context,
                widgetId,
                launchLiveIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_live_button, livePendingIntent)
            views.setOnClickPendingIntent(R.id.widget_root, livePendingIntent)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
