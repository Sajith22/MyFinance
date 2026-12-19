package com.sajith.myfinance.domain

import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import java.io.Serializable
import java.util.Calendar
import java.util.TimeZone

/** Dates from [startMillis] up to, but not including, [endMillis]. */
data class DateRange(val startMillis: Long, val endMillis: Long) : Serializable {

    companion object {
        /**
         * Whole days in [zone], from the first day to the last, both included. The date picker
         * gives each day as midnight UTC, which isn't midnight on the phone.
         */
        fun ofPickedDays(
            firstDayUtc: Long,
            lastDayUtc: Long,
            zone: TimeZone = TimeZone.getDefault()
        ) = DateRange(startOfDay(firstDayUtc, 0, zone), startOfDay(lastDayUtc, 1, zone))

        private fun startOfDay(dayUtc: Long, daysLater: Int, zone: TimeZone): Long {
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = dayUtc }
            return Calendar.getInstance(zone).apply {
                clear()
                set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
                add(Calendar.DAY_OF_MONTH, daysLater)
            }.timeInMillis
        }
    }
}

/** What the user is looking for. The default values match every transaction. */
data class TransactionFilter(
    /** Looked for in the title and the category. */
    val query: String = "",
    /** Null means every type. */
    val type: TransactionType? = null,
    /** Empty means every category. */
    val categories: Set<String> = emptySet(),
    val timeFrame: TimeFrame = TimeFrame.ALL_TIME,
    /** When set, used instead of [timeFrame]. */
    val customDates: DateRange? = null,
    val minAmount: Double? = null,
    val maxAmount: Double? = null
) : Serializable {
    val isActive get() = this != TransactionFilter()
}

/** By date, and the last added first within the same moment. */
val newestFirst: Comparator<Transaction> =
    compareByDescending<Transaction> { it.date }.thenByDescending { it.id }

object TransactionSearch {

    /** The transactions that match every part of [filter], newest first. */
    fun search(
        transactions: List<Transaction>,
        filter: TransactionFilter,
        now: Calendar,
        /** A category's name in the user's language, so it can be found by that too. */
        categoryName: (String) -> String = { it }
    ): List<Transaction> {
        val query = filter.query.trim()
        val dates = filter.customDates
        val inDates = if (dates != null) {
            transactions.filter { it.date >= dates.startMillis && it.date < dates.endMillis }
        } else {
            FinanceCalculator.inTimeFrame(transactions, filter.timeFrame, now)
        }
        return inDates
            .filter {
                (it.title.contains(query, ignoreCase = true) ||
                    it.category.contains(query, ignoreCase = true) ||
                    categoryName(it.category).contains(query, ignoreCase = true)) &&
                    (filter.type == null || it.type == filter.type) &&
                    (filter.categories.isEmpty() || it.category in filter.categories) &&
                    (filter.minAmount == null || it.amount >= filter.minAmount) &&
                    (filter.maxAmount == null || it.amount <= filter.maxAmount)
            }
            .sortedWith(newestFirst)
    }
}
