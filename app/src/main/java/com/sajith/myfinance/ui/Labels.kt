package com.sajith.myfinance.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.StringRes
import com.sajith.myfinance.MyFinanceApp
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.TimeFrame
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.AccountType
import com.sajith.myfinance.models.Frequency
import com.sajith.myfinance.models.GoalReminder
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import java.util.Locale

// How stored values are shown in the user's language. The database always holds the English names
// of built-in categories, so changing the language never changes the data.

private val categoryNames = mapOf(
    "Salary" to R.string.category_salary,
    "Freelance" to R.string.category_freelance,
    "Investments" to R.string.category_investments,
    "Gift" to R.string.category_gift,
    "Food" to R.string.category_food,
    "Transport" to R.string.category_transport,
    "Bills" to R.string.category_bills,
    "Entertainment" to R.string.category_entertainment,
    "Shopping" to R.string.category_shopping,
    "Health" to R.string.category_health,
    "Education" to R.string.category_education,
    "Other" to R.string.category_other
)

/** The user's own categories are shown as they typed them. */
fun Context.categoryLabel(name: String): String = categoryNames[name]?.let(::getString) ?: name

fun Context.accountLabel(account: Account): String =
    if (account.id == Account.DEFAULT_ID && account.name == Account.DEFAULT_NAME) {
        getString(R.string.account_cash)
    } else {
        account.name
    }

/** A quick-add expense is titled with its category, and a transfer may have no title. */
fun Context.titleOf(transaction: Transaction): String = when {
    transaction.title.isBlank() -> getString(labelOf(transaction.type))
    transaction.title == transaction.category -> categoryLabel(transaction.title)
    else -> transaction.title
}

@StringRes
fun labelOf(type: TransactionType): Int = when (type) {
    TransactionType.INCOME -> R.string.income
    TransactionType.EXPENSE -> R.string.expense
    TransactionType.TRANSFER -> R.string.transfer
}

@StringRes
fun labelOf(timeFrame: TimeFrame): Int = when (timeFrame) {
    TimeFrame.THIS_MONTH -> R.string.this_month
    TimeFrame.LAST_MONTH -> R.string.last_month
    TimeFrame.THIS_YEAR -> R.string.this_year
    TimeFrame.ALL_TIME -> R.string.all_time
}

@StringRes
fun labelOf(type: AccountType): Int = when (type) {
    AccountType.CASH -> R.string.account_cash
    AccountType.BANK -> R.string.account_bank
    AccountType.CARD -> R.string.account_card
}

@StringRes
fun labelOf(frequency: Frequency): Int = when (frequency) {
    Frequency.DAILY -> R.string.every_day
    Frequency.WEEKLY -> R.string.every_week
    Frequency.MONTHLY -> R.string.every_month
    Frequency.YEARLY -> R.string.every_year
}

@StringRes
fun labelOf(reminder: GoalReminder): Int = when (reminder) {
    GoalReminder.NONE -> R.string.reminder_none
    GoalReminder.WEEKLY -> R.string.every_week
    GoalReminder.MONTHLY -> R.string.every_month
}

/**
 * This context in the language chosen in the app, for text shown outside its screens (widget,
 * notifications, reports). Screens, and everything on Android 13+, have the right language already.
 */
fun Context.localized(): Context {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return this
    val language = (applicationContext as MyFinanceApp).settingsRepository.settings.value.language
    if (language.isEmpty()) return this
    val config = Configuration(resources.configuration).apply { setLocale(Locale(language)) }
    return createConfigurationContext(config)
}
