package com.sajith.myfinance.domain

import com.sajith.myfinance.testutil.expense
import com.sajith.myfinance.testutil.income
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoriesTest {

    @Test
    fun expenseByMostUsed_keepsTheUsualOrderWithNoHistory() {
        assertEquals(Categories.EXPENSE, Categories.expenseByMostUsed(emptyList()))
    }

    @Test
    fun expenseByMostUsed_putsTheMostUsedFirstAndKeepsTheRestInOrder() {
        val history = listOf(
            expense(1, 10.0, "Health"),
            expense(2, 10.0, "Transport"),
            expense(3, 10.0, "Transport")
        )

        assertEquals(
            listOf(
                "Transport", "Health", "Food", "Bills", "Entertainment", "Shopping", "Education", "Other"
            ),
            Categories.expenseByMostUsed(history)
        )
    }

    @Test
    fun expenseByMostUsed_ignoresIncomeAndUnknownCategories() {
        val history = listOf(income(1, 10.0, "Other"), expense(2, 10.0, "Pets"))

        assertEquals(Categories.EXPENSE, Categories.expenseByMostUsed(history))
    }
}
