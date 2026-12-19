package com.sajith.myfinance.domain

import com.sajith.myfinance.models.TransactionType

/** Checks what the user typed on the Add/Edit Transaction screen. */
object TransactionFormValidator {

    enum class Problem { NO_TITLE, NO_AMOUNT, BAD_AMOUNT, NO_CATEGORY, NO_TO_ACCOUNT, SAME_ACCOUNT }

    /** The first thing wrong with the form, or null when it can be saved. */
    fun validate(
        type: TransactionType,
        title: String,
        amountText: String,
        category: String,
        accountId: Long,
        toAccountId: Long?
    ): Problem? {
        val isTransfer = type == TransactionType.TRANSFER
        return when {
            amountText.isBlank() -> Problem.NO_AMOUNT
            parseAmount(amountText) == null -> Problem.BAD_AMOUNT
            // A transfer can go without a title: the accounts already say what it is
            !isTransfer && title.isBlank() -> Problem.NO_TITLE
            !isTransfer && category.isBlank() -> Problem.NO_CATEGORY
            isTransfer && toAccountId == null -> Problem.NO_TO_ACCOUNT
            isTransfer && toAccountId == accountId -> Problem.SAME_ACCOUNT
            else -> null
        }
    }
}
