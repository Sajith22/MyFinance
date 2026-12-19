package com.sajith.myfinance.background

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sajith.myfinance.MyFinanceApp
import com.sajith.myfinance.domain.GoalCalculator
import com.sajith.myfinance.domain.ReminderTime
import com.sajith.myfinance.widget.BalanceWidget
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs once a day at the reminder time, even when the app is closed: adds recurring transactions
 * that are due and sends reminders.
 */
class DailyCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as MyFinanceApp
        try {
            check(app)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // One bad day mustn't stop the checks on all the days after it
            Log.e(TAG, "The daily check failed", e)
        }
        // Runs after this one finishes
        enqueueNext(app, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    private suspend fun check(app: MyFinanceApp) {
        val notifications = Notifications(app)
        val now = Calendar.getInstance()
        app.transactionRepository.awaitMigration()

        val added = app.recurringRepository.addDue()
        if (added > 0) notifications.showRecurringAdded(added)

        if (app.settingsRepository.settings.value.dailyReminder &&
            app.database.transactionDao().countCreatedSince(ReminderTime.startOfDay(now)) == 0
        ) {
            notifications.showDailyReminder()
        }

        val goalDao = app.database.goalDao()
        goalDao.getAll().filter { GoalCalculator.isReminderDue(it, now) }.forEach { goal ->
            notifications.showGoalReminder(goal, GoalCalculator.progressPercent(goal))
            goalDao.setLastReminded(goal.id, now.timeInMillis)
        }

        // A new month may have started since the widget last changed
        BalanceWidget.updateAll(app)
    }

    companion object {
        private const val TAG = "DailyCheckWorker"
        private const val NAME = "daily_check"

        /** Makes sure the daily check is planned. */
        fun schedule(app: MyFinanceApp) = enqueueNext(app, ExistingWorkPolicy.KEEP)

        /** Plans it again after the reminder time changed. */
        fun reschedule(app: MyFinanceApp) = enqueueNext(app, ExistingWorkPolicy.REPLACE)

        private fun enqueueNext(app: MyFinanceApp, policy: ExistingWorkPolicy) {
            val delay = ReminderTime.millisUntilNext(
                app.settingsRepository.settings.value.reminderMinutes, Calendar.getInstance()
            )
            WorkManager.getInstance(app).enqueueUniqueWork(
                NAME,
                policy,
                OneTimeWorkRequestBuilder<DailyCheckWorker>()
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                    .build()
            )
        }
    }
}
