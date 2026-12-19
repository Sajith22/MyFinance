package com.sajith.myfinance.domain

import com.sajith.myfinance.models.ExpenseShare
import com.sajith.myfinance.models.SharedExpense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitCalculatorTest {

    private fun expense(id: Long, amount: Double, paidBy: Long) =
        SharedExpense(id, "Expense $id", amount, date = id, paidBy = paidBy)

    private fun sharesOf(id: Long, shares: Map<Long, Double>) =
        shares.map { (person, amount) -> ExpenseShare(id, person, amount) }

    @Test
    fun equalShares_alwaysAddUpToTheAmount() {
        val shares = SplitCalculator.equalShares(100.0, listOf(0, 1, 2))

        assertEquals(mapOf(0L to 33.34, 1L to 33.33, 2L to 33.33), shares)
        assertTrue(SplitCalculator.addsUpTo(100.0, shares.values))
        assertTrue(SplitCalculator.equalShares(100.0, emptyList()).isEmpty())
    }

    @Test
    fun addsUpTo_comparesWholeCents() {
        assertTrue(SplitCalculator.addsUpTo(0.3, listOf(0.1, 0.2)))
        assertFalse(SplitCalculator.addsUpTo(100.0, listOf(50.0, 49.99)))
    }

    @Test
    fun balances_showWhoIsOwedAndWhoOwes() {
        // 0 paid 300 for three people, then 1 paid 60 for themselves and 2
        val expenses = listOf(expense(10, 300.0, paidBy = 0), expense(11, 60.0, paidBy = 1))
        val shares = sharesOf(10, SplitCalculator.equalShares(300.0, listOf(0, 1, 2))) +
            sharesOf(11, SplitCalculator.equalShares(60.0, listOf(1, 2)))

        assertEquals(mapOf(0L to 200.0, 1L to -70.0, 2L to -130.0), SplitCalculator.balances(expenses, shares))
    }

    @Test
    fun settling_everyRepaymentLeavesNobodyOwing() {
        val expenses = listOf(
            expense(10, 100.0, paidBy = 0), expense(11, 250.55, paidBy = 3), expense(12, 9.99, paidBy = 2)
        )
        val shares = expenses.flatMap {
            sharesOf(it.id, SplitCalculator.equalShares(it.amount, listOf(0, 1, 2, 3)))
        }

        val repayments = SplitCalculator.repayments(SplitCalculator.balances(expenses, shares))
        val settlements = repayments.mapIndexed { i, r -> expense(100L + i, r.amount, r.from) }
        val settled = repayments.mapIndexed { i, r -> ExpenseShare(100L + i, r.to, r.amount) }

        assertTrue(repayments.size <= 3)
        assertTrue(SplitCalculator.balances(expenses + settlements, shares + settled).isEmpty())
    }

    @Test
    fun repayments_areEmptyWhenEveryoneIsEven() {
        assertTrue(SplitCalculator.repayments(emptyMap()).isEmpty())
    }
}
