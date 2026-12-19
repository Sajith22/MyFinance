package com.sajith.myfinance.domain

import com.sajith.myfinance.models.Transaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Writes transactions as a spreadsheet file. */
object CsvExport {

    // Tells Excel the file is UTF-8, so Sinhala and Tamil text shows correctly
    private const val BOM = "\uFEFF"

    /**
     * @param header names for: date, type, title, category, account, to account, amount
     * @param typeName the type as the user should read it
     */
    fun toCsv(
        transactions: List<Transaction>,
        header: List<String>,
        accountNames: Map<Long, String>,
        typeName: (Transaction) -> String,
        categoryName: (String) -> String
    ): String {
        // A fixed format, because spreadsheets recognise it as a date in every language
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
        val rows = transactions.map { t ->
            listOf(
                dateFormat.format(Date(t.date)),
                typeName(t),
                t.title,
                categoryName(t.category),
                accountNames[t.accountId].orEmpty(),
                t.toAccountId?.let { accountNames[it] }.orEmpty(),
            ).map(::field) + plainAmount(t.amount)
        }
        return (listOf(header.map(::field)) + rows).joinToString(separator = "\r\n", prefix = BOM, postfix = "\r\n") {
            it.joinToString(",")
        }
    }

    private fun field(text: String): String {
        // A title like "=1+1" must stay text instead of running as a formula in Excel
        val safe = if (text.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$text" else text
        return if (safe.any { it in ",\"\r\n" }) "\"${safe.replace("\"", "\"\"")}\"" else safe
    }
}
