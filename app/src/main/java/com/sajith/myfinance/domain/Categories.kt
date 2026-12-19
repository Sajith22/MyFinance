package com.sajith.myfinance.domain

import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType

/** The app's fixed categories. */
object Categories {

    val INCOME = listOf("Salary", "Freelance", "Investments", "Gift", "Other")

    val EXPENSE = listOf(
        "Food", "Transport", "Bills", "Entertainment", "Shopping", "Health", "Education", "Other"
    )

    /** Expense categories with the most used first. Equally used ones keep their usual order. */
    fun expenseByMostUsed(transactions: List<Transaction>): List<String> {
        val uses = transactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupingBy { it.category }
            .eachCount()
        return EXPENSE.sortedByDescending { uses[it] ?: 0 }
    }
}
