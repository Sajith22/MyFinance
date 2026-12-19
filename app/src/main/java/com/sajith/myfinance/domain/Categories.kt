package com.sajith.myfinance.domain

import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType

/** The built-in categories, and how the user's own are added to them. */
object Categories {

    val INCOME = listOf("Salary", "Freelance", "Investments", "Gift", "Other")

    val EXPENSE = listOf(
        "Food", "Transport", "Bills", "Entertainment", "Shopping", "Health", "Education", "Other"
    )

    /** Built-in categories first, then the user's own. A transfer has none. */
    fun of(type: TransactionType, custom: List<CustomCategory>): List<String> {
        val builtIn = when (type) {
            TransactionType.INCOME -> INCOME
            TransactionType.EXPENSE -> EXPENSE
            TransactionType.TRANSFER -> return emptyList()
        }
        return builtIn + custom.filter { it.type == type }.map { it.name }
    }

    /** Expense categories with the most used first. Equally used ones keep their usual order. */
    fun expenseByMostUsed(
        transactions: List<Transaction>,
        custom: List<CustomCategory> = emptyList()
    ): List<String> {
        val uses = transactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupingBy { it.category }
            .eachCount()
        return of(TransactionType.EXPENSE, custom).sortedByDescending { uses[it] ?: 0 }
    }
}
