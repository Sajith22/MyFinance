package com.sajith.myfinance.domain

import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.CategorySummary
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import java.util.Calendar

enum class TimeFrame { THIS_MONTH, LAST_MONTH, THIS_YEAR, ALL_TIME }

enum class BudgetAlert {
    /** This month's spending has reached 90% of the budget. */
    NEAR_LIMIT,
    /** This month's spending has reached or passed the budget. */
    OVER_LIMIT
}

data class BudgetStatus(
    val spent: Double,
    val budget: Double,
    /** 0–100, for the progress bar. */
    val progressPercent: Int,
    val alert: BudgetAlert?
)

/** Income and expenses of one calendar month. [start] is its first moment. */
data class MonthTotals(val start: Long, val income: Double, val expenses: Double)

data class CategoryBreakdown(
    val totalExpenses: Double,
    /** Largest amount first. */
    val categories: List<CategorySummary>
)

/** The app's money calculations. Plain Kotlin with no Android code, so it's easy to unit test. */
object FinanceCalculator {

    private const val NEAR_LIMIT_RATIO = 0.9

    /** All income minus all expenses. Transfers make no difference. */
    fun balance(transactions: List<Transaction>): Double {
        val income = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val expenses = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        return income - expenses
    }

    /** What each account holds now, by account id. */
    fun accountBalances(accounts: List<Account>, transactions: List<Transaction>): Map<Long, Double> {
        val balances = accounts.associateTo(mutableMapOf()) { it.id to it.openingBalance }
        fun change(id: Long?, amount: Double) {
            balances[id ?: return]?.let { balances[id] = it + amount }
        }
        transactions.forEach { t ->
            when (t.type) {
                TransactionType.INCOME -> change(t.accountId, t.amount)
                TransactionType.EXPENSE -> change(t.accountId, -t.amount)
                TransactionType.TRANSFER -> {
                    change(t.accountId, -t.amount)
                    change(t.toAccountId, t.amount)
                }
            }
        }
        return balances
    }

    /** Income and expenses for each of the last [months] months, oldest first, ending with this one. */
    fun monthlyTotals(transactions: List<Transaction>, now: Calendar, months: Int = 6): List<MonthTotals> {
        val start = (now.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, 1 - months)
        }
        return List(months) {
            val from = start.timeInMillis
            start.add(Calendar.MONTH, 1)
            val inMonth = transactions.filter { it.date >= from && it.date < start.timeInMillis }
            MonthTotals(
                start = from,
                income = inMonth.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
                expenses = inMonth.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            )
        }
    }

    /** This month's progress for every category that has a budget, the fullest first. */
    fun categoryBudgets(
        transactions: List<Transaction>,
        budgets: Map<String, Double>,
        now: Calendar
    ): Map<String, BudgetStatus> {
        val spent = categoryBreakdown(inTimeFrame(transactions, TimeFrame.THIS_MONTH, now))
            .categories.associate { it.name to it.amount }
        return budgets
            .mapNotNull { (category, budget) ->
                budgetStatus(spent[category] ?: 0.0, budget)?.let { category to it }
            }
            .sortedByDescending { (_, status) -> status.spent / status.budget }
            .toMap()
    }

    /** Total expenses in the calendar month that contains [now]. */
    fun expensesInMonth(transactions: List<Transaction>, now: Calendar): Double =
        inTimeFrame(transactions, TimeFrame.THIS_MONTH, now)
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amount }

    /** Progress and alert for this month's spending, or null when no budget is set. */
    fun budgetStatus(spentThisMonth: Double, monthlyBudget: Double): BudgetStatus? {
        if (monthlyBudget <= 0) return null
        val progress = (spentThisMonth / monthlyBudget * 100).toInt().coerceIn(0, 100)
        val alert = when {
            spentThisMonth >= monthlyBudget -> BudgetAlert.OVER_LIMIT
            spentThisMonth >= monthlyBudget * NEAR_LIMIT_RATIO -> BudgetAlert.NEAR_LIMIT
            else -> null
        }
        return BudgetStatus(spentThisMonth, monthlyBudget, progress, alert)
    }

    /** The transactions dated within [timeFrame], counted from [now]. */
    fun inTimeFrame(
        transactions: List<Transaction>,
        timeFrame: TimeFrame,
        now: Calendar
    ): List<Transaction> {
        val target = (now.clone() as Calendar).apply {
            if (timeFrame == TimeFrame.LAST_MONTH) add(Calendar.MONTH, -1)
        }
        val year = target.get(Calendar.YEAR)
        val month = target.get(Calendar.MONTH)
        val date = Calendar.getInstance(now.timeZone)

        return when (timeFrame) {
            TimeFrame.ALL_TIME -> transactions
            TimeFrame.THIS_YEAR -> transactions.filter {
                date.timeInMillis = it.date
                date.get(Calendar.YEAR) == year
            }
            TimeFrame.THIS_MONTH, TimeFrame.LAST_MONTH -> transactions.filter {
                date.timeInMillis = it.date
                date.get(Calendar.YEAR) == year && date.get(Calendar.MONTH) == month
            }
        }
    }

    /** Expenses grouped by category, with each category's share of the total. Income is ignored. */
    fun categoryBreakdown(transactions: List<Transaction>): CategoryBreakdown {
        val expenses = transactions.filter { it.type == TransactionType.EXPENSE }
        val total = expenses.sumOf { it.amount }
        val categories = expenses
            .groupBy { it.category }
            .map { (category, items) ->
                val amount = items.sumOf { it.amount }
                val percentage = if (total > 0) amount / total * 100 else 0.0
                CategorySummary(category, amount, percentage)
            }
            .sortedByDescending { it.amount }
        return CategoryBreakdown(total, categories)
    }
}
