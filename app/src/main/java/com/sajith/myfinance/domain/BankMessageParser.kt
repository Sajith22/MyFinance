package com.sajith.myfinance.domain

import com.sajith.myfinance.models.TransactionType

/** What could be read from a bank's message. */
data class BankMessage(val amount: Double, val type: TransactionType, val merchant: String?)

/**
 * Reads the amount from a bank alert the user shares with the app, such as
 * "Purchase of LKR 1,250.00 at KEELLS SUPER on 12/12/26. Avl Bal LKR 8,400.00".
 *
 * The app never reads the SMS inbox itself: Google Play only allows that for a few kinds of app.
 */
object BankMessageParser {

    private const val NUMBER = """\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?"""

    private val amount = Regex(
        """(?:\b(?:LKR|Rs|INR|USD|EUR|GBP|AUD|CAD|JPY)\b\.?|රු\.?|ரூ\.?|[$€£₹])\s*:?\s*($NUMBER)|($NUMBER)\s*(?:LKR|Rs)\b""",
        RegexOption.IGNORE_CASE
    )

    // What comes just before an amount that isn't the payment itself
    private val balanceBefore = Regex(
        """(?:\bbal(?:ance)?\b|\bavl\b|\bavail(?:able)?\b|\blimit\b|\bfee\b)[^\d]{0,20}$""",
        RegexOption.IGNORE_CASE
    )

    private val incomeWords =
        Regex("""\b(?:credited|received|deposit(?:ed)?|refund(?:ed)?|reversed)\b""", RegexOption.IGNORE_CASE)
    private val expenseWords =
        Regex("""\b(?:debited|purchase|spent|paid|payment|withdrawn|withdrawal|charged)\b""", RegexOption.IGNORE_CASE)

    private val merchant = Regex(
        """\bat\s+([\p{L}\d][\p{L}\d &'./*_-]{1,40}?)(?=\s+(?:on|using|with|via|ref|for|from)\b|[.,;:](?:\s|$)|\n|$)""",
        RegexOption.IGNORE_CASE
    )

    /** Null if there's no amount with a currency in [text]. */
    fun parse(text: String): BankMessage? {
        val match = amount.findAll(text).firstOrNull { found ->
            !balanceBefore.containsMatchIn(text.substring(0, found.range.first))
        } ?: return null
        val number = match.groupValues.drop(1).first { it.isNotEmpty() }
        val value = parseAmount(number.replace(",", "")) ?: return null

        // Whichever is said first: "debited ... and credited to ..." is an expense
        val income = incomeWords.find(text)?.range?.first ?: Int.MAX_VALUE
        val expense = expenseWords.find(text)?.range?.first ?: Int.MAX_VALUE
        val type = if (income < expense) TransactionType.INCOME else TransactionType.EXPENSE

        val place = merchant.find(text)?.groupValues?.get(1)?.trim()
            // "at 10:45" is a time, not a shop
            ?.takeIf { name -> name.any { it.isLetter() } }
        return BankMessage(value, type, place)
    }
}
