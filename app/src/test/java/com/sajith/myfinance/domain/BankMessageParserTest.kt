package com.sajith.myfinance.domain

import com.sajith.myfinance.models.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The messages are made up, in the style banks use. */
class BankMessageParserTest {

    private fun check(text: String, amount: Double, type: TransactionType, merchant: String?) =
        assertEquals(BankMessage(amount, type, merchant), BankMessageParser.parse(text))

    @Test
    fun cardPurchase() = check(
        "Purchase of LKR 1,250.00 at KEELLS SUPER on 12/12/26. Avl Bal LKR 8,400.00",
        1250.0, TransactionType.EXPENSE, "KEELLS SUPER"
    )

    @Test
    fun balanceGivenFirst_isNotTakenAsTheAmount() = check(
        "Avl Bal: LKR 8,400.00 after payment of Rs. 350.50 at PickMe",
        350.5, TransactionType.EXPENSE, "PickMe"
    )

    @Test
    fun moneyComingIn_isIncome() = check(
        "Your A/C XX1234 has been credited with Rs.15000 on 01/12/26.",
        15000.0, TransactionType.INCOME, null
    )

    @Test
    fun transferOut_isAnExpenseEvenIfItMentionsACredit() = check(
        "LKR 5,000.00 debited from your account and credited to N PERERA",
        5000.0, TransactionType.EXPENSE, null
    )

    @Test
    fun indianGroupingAndCurrencyAfterTheNumber() {
        check("INR 1,25,000.00 deposited", 125000.0, TransactionType.INCOME, null)
        check("Paid 250/= was 250 LKR", 250.0, TransactionType.EXPENSE, null)
    }

    @Test
    fun aTimeIsNotAShop() = check(
        "ATM withdrawal LKR 2,000.00 at 10:45 today", 2000.0, TransactionType.EXPENSE, null
    )

    @Test
    fun textWithoutAnAmount_givesNothing() {
        assertNull(BankMessageParser.parse("Your OTP is 482910. Don't share it."))
        assertNull(BankMessageParser.parse("Available balance LKR 8,400.00"))
        assertNull(BankMessageParser.parse(""))
    }
}
