package com.sajith.myfinance.background

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sajith.myfinance.MainActivity
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.BudgetAlert
import com.sajith.myfinance.models.Goal
import com.sajith.myfinance.ui.BudgetNotice
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.localized

/** Every notification the app sends. */
class Notifications(context: Context) {

    private val context = context.localized()

    fun showBudgetNotice(notice: BudgetNotice) {
        val isOver = notice.alert == BudgetAlert.OVER_LIMIT
        val text = if (notice.category == null) {
            context.getString(if (isOver) R.string.budget_over else R.string.budget_near)
        } else {
            context.getString(
                if (isOver) R.string.category_budget_over else R.string.category_budget_near,
                context.categoryLabel(notice.category)
            )
        }
        show(
            channelId = "budget_alert_channel",
            channelName = R.string.budget_alerts,
            tag = "budget:${notice.category.orEmpty()}",
            title = context.getString(R.string.budget_alert),
            text = text
        )
    }

    fun showDailyReminder() = showReminder(
        "daily",
        context.getString(R.string.daily_reminder_title),
        context.getString(R.string.daily_reminder_text)
    )

    fun showGoalReminder(goal: Goal, percent: Int) = showReminder(
        "goal:${goal.id}",
        context.getString(R.string.goal_reminder_title, goal.name),
        context.getString(R.string.goal_reminder_text, percent)
    )

    fun showRecurringAdded(count: Int) = showReminder(
        "recurring",
        context.getString(R.string.recurring_title),
        context.resources.getQuantityString(R.plurals.recurring_added_count, count, count)
    )

    private fun showReminder(tag: String, title: String, text: String) =
        show("reminder_channel", R.string.reminders, tag, title, text)

    private fun show(
        channelId: String,
        @StringRes channelName: Int,
        /** A newer notification with the same tag replaces the old one. */
        tag: String,
        title: String,
        text: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = NotificationManagerCompat.from(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    channelId, context.getString(channelName), NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val openApp = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        manager.notify(
            tag, 0,
            NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_app_logo)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()
        )
    }
}
