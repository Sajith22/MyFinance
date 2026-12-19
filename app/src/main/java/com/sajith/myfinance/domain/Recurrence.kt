package com.sajith.myfinance.domain

import com.sajith.myfinance.models.Frequency
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.models.Transaction
import java.util.Calendar
import java.util.TimeZone

/** Works out when recurring transactions fall due. */
object Recurrence {

    // Leaves room for this many occurrences of one rule before ids could repeat
    private const val ID_SPACING = 100_000L

    /**
     * The date of occurrence number [index] (the first is 0). Always counted from the start, so a
     * rule for the 31st goes to 28 February and then back to 31 March.
     */
    fun dateOf(rule: RecurringTransaction, index: Int, zone: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(zone).apply {
            timeInMillis = rule.startDate
            when (rule.frequency) {
                Frequency.DAILY -> add(Calendar.DAY_OF_MONTH, index)
                Frequency.WEEKLY -> add(Calendar.WEEK_OF_YEAR, index)
                Frequency.MONTHLY -> add(Calendar.MONTH, index)
                Frequency.YEARLY -> add(Calendar.YEAR, index)
            }
        }.timeInMillis

    fun nextDate(rule: RecurringTransaction): Long = dateOf(rule, rule.occurrencesDone)

    /** The transactions that have fallen due by [now], oldest first. */
    fun due(rule: RecurringTransaction, now: Long): List<Transaction> {
        if (rule.isPaused) return emptyList()
        return generateSequence(rule.occurrencesDone) { it + 1 }
            .map { index -> index to dateOf(rule, index) }
            .takeWhile { (_, date) -> date <= now }
            .map { (index, date) -> transactionFor(rule, index, date) }
            .toList()
    }

    /** [rule] resumed at [now]: the dates that passed while it was paused are left out. */
    fun resume(rule: RecurringTransaction, now: Long): RecurringTransaction {
        var next = rule.occurrencesDone
        while (dateOf(rule, next) <= now) next++
        return rule.copy(isPaused = false, occurrencesDone = next)
    }

    // The id depends only on the rule and the occurrence, so one that is somehow
    // dealt with twice (e.g. after restoring an older backup) is still added once
    private fun transactionFor(rule: RecurringTransaction, index: Int, date: Long) = Transaction(
        id = rule.id * ID_SPACING + index,
        title = rule.title,
        amount = rule.amount,
        category = rule.category,
        date = date,
        type = rule.type,
        accountId = rule.accountId,
        toAccountId = rule.toAccountId
    )
}
