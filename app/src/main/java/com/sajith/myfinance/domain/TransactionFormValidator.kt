package com.sajith.myfinance.domain

/** Checks what the user typed on the Add/Edit Transaction screen. Same rules as v1.1.0. */
object TransactionFormValidator {

    sealed interface Result {
        data class Valid(val title: String, val amount: Double, val category: String) : Result
        data class Invalid(val message: String) : Result
    }

    fun validate(title: String, amountText: String, category: String): Result {
        if (title.isBlank()) return Result.Invalid("Please enter a title")
        if (amountText.isBlank()) return Result.Invalid("Please enter an amount")
        val amount = amountText.toDoubleOrNull()
            ?: return Result.Invalid("Please enter a valid amount")
        if (category.isBlank()) return Result.Invalid("Please select a category")
        return Result.Valid(title, amount, category)
    }
}
