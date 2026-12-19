package com.sajith.myfinance.models

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A category the user added. The built-in ones are in domain/Categories.kt. */
@Entity(tableName = "custom_categories", primaryKeys = ["name", "type"])
data class CustomCategory(
    val name: String,
    /** INCOME or EXPENSE. */
    val type: TransactionType
)

/** A monthly spending limit for one expense category. */
@Entity(tableName = "category_budgets")
data class CategoryBudget(
    @PrimaryKey
    val category: String,
    val amount: Double
)
