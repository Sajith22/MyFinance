package com.sajith.myfinance.data

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sajith.myfinance.models.Transaction

/**
 * Reads and writes the JSON format used by backup files and by the old transactions.json.
 * The format is unchanged from v1.1.0, so old backups still import and new backups
 * still open in older versions of the app.
 */
object TransactionJson {

    private val gson = Gson()
    private val listType = object : TypeToken<List<Transaction?>>() {}.type

    /** [transactions] are the usable entries; [skipped] counts entries with missing or invalid fields. */
    data class ParseResult(val transactions: List<Transaction>, val skipped: Int)

    fun toJson(transactions: List<Transaction>): String = gson.toJson(transactions)

    /**
     * Parses a JSON array of transactions. Throws [com.google.gson.JsonParseException]
     * if the text is not a valid list.
     */
    fun parse(json: String): ParseResult {
        val raw: List<Transaction?> = gson.fromJson(json, listType) ?: emptyList()
        val valid = raw.filter { it != null && isValid(it) }.filterNotNull()
        return ParseResult(valid, raw.size - valid.size)
    }

    // Gson ignores Kotlin's null-safety, so a field missing from the file arrives as null
    // even when its type says it can't be. Check before the entry reaches the database.
    @Suppress("SENSELESS_COMPARISON")
    private fun isValid(t: Transaction): Boolean =
        t.title != null &&
            t.category != null &&
            t.type != null &&
            !t.amount.isNaN() && !t.amount.isInfinite()
}
