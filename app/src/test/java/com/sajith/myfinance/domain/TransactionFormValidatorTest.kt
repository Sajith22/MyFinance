package com.sajith.myfinance.domain

import com.sajith.myfinance.domain.TransactionFormValidator.Problem
import com.sajith.myfinance.models.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransactionFormValidatorTest {

    private fun expense(title: String = "Lunch", amount: String = "450.5", category: String = "Food") =
        TransactionFormValidator.validate(TransactionType.EXPENSE, title, amount, category, 1, null)

    private fun transfer(title: String = "", amount: String = "100", to: Long?) =
        TransactionFormValidator.validate(TransactionType.TRANSFER, title, amount, "", 1, to)

    @Test
    fun validInput_isAccepted() {
        assertNull(expense())
    }

    @Test
    fun eachMissingField_isItsOwnProblem() {
        assertEquals(Problem.NO_TITLE, expense(title = " "))
        assertEquals(Problem.NO_AMOUNT, expense(amount = ""))
        assertEquals(Problem.NO_CATEGORY, expense(category = ""))
    }

    @Test
    fun amountThatIsNotAboveZero_isRejected() {
        listOf("12.3.4", "0", "-5", "NaN").forEach { assertEquals(it, Problem.BAD_AMOUNT, expense(amount = it)) }
    }

    @Test
    fun transfer_needsTwoDifferentAccountsButNoTitleOrCategory() {
        assertNull(transfer(to = 2))
        assertEquals(Problem.NO_TO_ACCOUNT, transfer(to = null))
        assertEquals(Problem.SAME_ACCOUNT, transfer(to = 1))
    }
}
