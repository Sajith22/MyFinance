package com.sajith.myfinance.domain

import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.AccountType
import com.sajith.myfinance.testutil.dateOf
import com.sajith.myfinance.testutil.expense
import com.sajith.myfinance.testutil.income
import com.sajith.myfinance.testutil.transfer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FinanceCalculatorTest {

    private val delta = 0.0001
    private val now = dateOf(2026, 12, 18)

    // --- Balance ---

    @Test
    fun balance_isIncomeMinusExpenses() {
        val transactions = listOf(income(1, 15000.0), expense(2, 450.0), expense(3, 1200.5))
        assertEquals(13349.5, FinanceCalculator.balance(transactions), delta)
    }

    @Test
    fun balance_canBeNegative() {
        assertEquals(-300.0, FinanceCalculator.balance(listOf(expense(1, 300.0))), delta)
    }

    @Test
    fun balance_ofNothingIsZero() {
        assertEquals(0.0, FinanceCalculator.balance(emptyList()), delta)
    }

    // --- Budget ---

    @Test
    fun expensesInMonth_countsOnlyThisMonthsExpenses() {
        val transactions = listOf(
            expense(1, 100.0, date = dateOf(2026, 12, 1)),
            expense(2, 50.0, date = dateOf(2026, 12, 31)),
            expense(3, 999.0, date = dateOf(2026, 11, 30)), // last month
            expense(4, 999.0, date = dateOf(2025, 12, 15)), // same month, last year
            income(5, 999.0, date = dateOf(2026, 12, 5))    // income
        )
        assertEquals(150.0, FinanceCalculator.expensesInMonth(transactions, now), delta)
    }

    @Test
    fun budgetStatus_isNullWithoutABudget() {
        assertNull(FinanceCalculator.budgetStatus(500.0, 0.0))
    }

    @Test
    fun budgetStatus_belowNinetyPercentHasNoAlert() {
        val status = FinanceCalculator.budgetStatus(899.0, 1000.0)!!
        assertEquals(89, status.progressPercent)
        assertNull(status.alert)
    }

    @Test
    fun budgetStatus_atNinetyPercentWarns() {
        val status = FinanceCalculator.budgetStatus(900.0, 1000.0)!!
        assertEquals(90, status.progressPercent)
        assertEquals(BudgetAlert.NEAR_LIMIT, status.alert)
    }

    @Test
    fun budgetStatus_atTheBudgetIsOverLimit() {
        assertEquals(BudgetAlert.OVER_LIMIT, FinanceCalculator.budgetStatus(1000.0, 1000.0)!!.alert)
    }

    @Test
    fun budgetStatus_progressStopsAtOneHundred() {
        val status = FinanceCalculator.budgetStatus(2500.0, 1000.0)!!
        assertEquals(100, status.progressPercent)
        assertEquals(BudgetAlert.OVER_LIMIT, status.alert)
    }

    // --- Time frames ---

    private val spread = listOf(
        expense(1, 1.0, date = dateOf(2026, 12, 5)),
        expense(2, 1.0, date = dateOf(2026, 11, 20)),
        expense(3, 1.0, date = dateOf(2026, 1, 3)),
        expense(4, 1.0, date = dateOf(2025, 12, 25))
    )

    private fun idsIn(frame: TimeFrame, at: java.util.Calendar = now) =
        FinanceCalculator.inTimeFrame(spread, frame, at).map { it.id }

    @Test
    fun inTimeFrame_filtersByMonthAndYear() {
        assertEquals(listOf(1L), idsIn(TimeFrame.THIS_MONTH))
        assertEquals(listOf(2L), idsIn(TimeFrame.LAST_MONTH))
        assertEquals(listOf(1L, 2L, 3L), idsIn(TimeFrame.THIS_YEAR))
        assertEquals(listOf(1L, 2L, 3L, 4L), idsIn(TimeFrame.ALL_TIME))
    }

    @Test
    fun inTimeFrame_lastMonthInJanuaryIsDecemberOfLastYear() {
        assertEquals(listOf(4L), idsIn(TimeFrame.LAST_MONTH, at = dateOf(2026, 1, 15)))
    }

    // --- Category totals ---

    @Test
    fun categoryBreakdown_groupsExpensesLargestFirst() {
        val transactions = listOf(
            expense(1, 300.0, "Food"),
            expense(2, 100.0, "Transport"),
            expense(3, 300.0, "Food"),
            income(4, 5000.0, "Salary")
        )

        val breakdown = FinanceCalculator.categoryBreakdown(transactions)

        assertEquals(700.0, breakdown.totalExpenses, delta)
        assertEquals(listOf("Food", "Transport"), breakdown.categories.map { it.name })
        assertEquals(600.0, breakdown.categories[0].amount, delta)
        assertEquals(85.714, breakdown.categories[0].percentage, 0.001)
        assertEquals(14.286, breakdown.categories[1].percentage, 0.001)
    }

    @Test
    fun categoryBreakdown_ofNoExpensesIsEmpty() {
        val breakdown = FinanceCalculator.categoryBreakdown(listOf(income(1, 100.0)))
        assertEquals(0.0, breakdown.totalExpenses, delta)
        assertEquals(emptyList<Any>(), breakdown.categories)
    }

    // --- Accounts, months and category budgets ---

    @Test
    fun accountBalances_startFromTheOpeningBalanceAndMoveTransfers() {
        val accounts = listOf(Account.DEFAULT, Account(2, "Bank", AccountType.BANK, 500.0))
        val transactions = listOf(income(1, 1000.0), expense(2, 200.0), transfer(3, 300.0, from = 1, to = 2))

        assertEquals(mapOf(1L to 500.0, 2L to 800.0), FinanceCalculator.accountBalances(accounts, transactions))
    }

    @Test
    fun transfers_areNeitherIncomeNorSpending() {
        val transactions = listOf(transfer(1, 300.0, from = 1, to = 2))

        assertEquals(0.0, FinanceCalculator.balance(transactions), delta)
        assertEquals(0.0, FinanceCalculator.expensesInMonth(transactions, now), delta)
        assertEquals(0.0, FinanceCalculator.categoryBreakdown(transactions).totalExpenses, delta)
    }

    @Test
    fun monthlyTotals_endWithThisMonthAndIncludeEmptyOnes() {
        val transactions = listOf(
            income(1, 100.0, date = dateOf(2026, 12, 1)),
            expense(2, 40.0, date = dateOf(2026, 10, 31)),
            expense(3, 999.0, date = dateOf(2026, 9, 30)) // too long ago
        )

        val months = FinanceCalculator.monthlyTotals(transactions, dateOf(2026, 12, 31), months = 3)

        assertEquals(listOf(0.0, 0.0, 100.0), months.map { it.income })
        assertEquals(listOf(40.0, 0.0, 0.0), months.map { it.expenses })
    }

    @Test
    fun categoryBudgets_putTheFullestFirst() {
        val transactions = listOf(expense(1, 50.0, "Food"), expense(2, 95.0, "Transport"))

        val budgets = FinanceCalculator.categoryBudgets(
            transactions, mapOf("Food" to 100.0, "Transport" to 100.0, "Bills" to 100.0), now
        )

        assertEquals(listOf("Transport", "Food", "Bills"), budgets.keys.toList())
        assertEquals(BudgetAlert.NEAR_LIMIT, budgets.getValue("Transport").alert)
        assertNull(budgets.getValue("Bills").alert)
    }
}
