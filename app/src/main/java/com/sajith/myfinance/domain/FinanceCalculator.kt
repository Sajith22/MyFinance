package com.sajith.myfinance.domain

import com.sajith.myfinance.models.CategorySummary
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import java.util.Calendar

enum class TimeFrame(val label: String) {
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    THIS_YEAR("This Year"),
    ALL_TIME("All Time")
}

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

data class CategoryBreakdown(
    val totalExpenses: Double,
    /** Largest amount first. */
    val categories: List<CategorySummary>
)

/** The app's money calculations. Plain Kotlin with no Android code, so it's easy to unit test. */
object FinanceCalculator {

    private const val NEAR_LIMIT_RATIO = 0.9

    /** All income minus all expenses. */
    fun balance(transactions: List<Transaction>): Double {
        val income = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val expenses = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        return income - expenses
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
