package com.sajith.myfinance.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.sajith.myfinance.MainActivity
import com.sajith.myfinance.MyFinanceApp
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.FinanceCalculator
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.ui.localized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

/** Home-screen widget: the balance, this month's spending, and a button to add an expense. */
class BalanceWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Keeps the app alive until the data has been read
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val HIDDEN = "••••"

        suspend fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return // Some devices have no widgets
            val ids = manager.getAppWidgetIds(ComponentName(context, BalanceWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, build(context.applicationContext as MyFinanceApp))
        }

        private suspend fun build(app: MyFinanceApp): RemoteViews {
            val settings = app.settingsRepository.settings.value
            val transactions = app.transactionRepository.observeAll().first()
            val accounts = app.database.accountDao().observeAll().first()
            val balance = FinanceCalculator.accountBalances(accounts, transactions).values.sum()
            val spent = FinanceCalculator.expensesInMonth(transactions, Calendar.getInstance())

            // With the app lock on, the home screen mustn't give the amounts away
            fun money(amount: Double) = if (settings.appLock) HIDDEN else formatMoney(amount, settings.currency)

            val context = app.localized()
            return RemoteViews(app.packageName, R.layout.widget_balance).apply {
                setTextViewText(R.id.widgetBalanceLabel, context.getString(R.string.current_balance))
                setTextViewText(R.id.widgetBalance, money(balance))
                setTextViewText(R.id.widgetSpent, context.getString(R.string.spent_this_month, money(spent)))
                setContentDescription(R.id.widgetAdd, context.getString(R.string.quick_add_title))
                setOnClickPendingIntent(R.id.widgetRoot, openApp(app, null))
                setOnClickPendingIntent(R.id.widgetAdd, openApp(app, MainActivity.ACTION_QUICK_ADD))
            }
        }

        private fun openApp(context: Context, action: String?) = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
