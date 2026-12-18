package com.sajith.myfinance.domain

import com.sajith.myfinance.domain.TransactionFormValidator.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionFormValidatorTest {

    @Test
    fun validInput_isAccepted() {
        assertEquals(
            Result.Valid("Lunch", 450.5, "Food"),
            TransactionFormValidator.validate("Lunch", "450.5", "Food")
        )
    }

    @Test
    fun eachMissingField_givesItsOwnMessage() {
        assertEquals(Result.Invalid("Please enter a title"), TransactionFormValidator.validate(" ", "1", "Food"))
        assertEquals(Result.Invalid("Please enter an amount"), TransactionFormValidator.validate("Lunch", "", "Food"))
        assertEquals(Result.Invalid("Please select a category"), TransactionFormValidator.validate("Lunch", "1", ""))
    }

    @Test
    fun nonNumericAmount_isRejected() {
        assertEquals(
            Result.Invalid("Please enter a valid amount"),
            TransactionFormValidator.validate("Lunch", "12.3.4", "Food")
        )
    }
}
