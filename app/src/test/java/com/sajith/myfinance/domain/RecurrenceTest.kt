package com.sajith.myfinance.domain

import com.sajith.myfinance.models.Frequency
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.testutil.dateOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurrenceTest {

    private fun rule(frequency: Frequency, start: Long, done: Int = 0, paused: Boolean = false) =
        RecurringTransaction(
            id = 1_700_000_000_000, title = "Rent", amount = 12000.0, category = "Bills",
            type = TransactionType.EXPENSE, accountId = 3, frequency = frequency, startDate = start,
            occurrencesDone = done, isPaused = paused
        )

    @Test
    fun monthlyOnThe31st_usesTheLastDayOfShortMonthsThenGoesBack() {
        val rule = rule(Frequency.MONTHLY, dateOf(2026, 1, 31).timeInMillis)

        assertEquals(dateOf(2026, 2, 28).timeInMillis, Recurrence.dateOf(rule, 1))
        assertEquals(dateOf(2026, 3, 31).timeInMillis, Recurrence.dateOf(rule, 2))
    }

    @Test
    fun eachFrequency_movesOnByItsOwnStep() {
        val start = dateOf(2026, 12, 30).timeInMillis

        assertEquals(dateOf(2026, 12, 31).timeInMillis, Recurrence.dateOf(rule(Frequency.DAILY, start), 1))
        assertEquals(dateOf(2027, 1, 6).timeInMillis, Recurrence.dateOf(rule(Frequency.WEEKLY, start), 1))
        assertEquals(dateOf(2027, 1, 30).timeInMillis, Recurrence.dateOf(rule(Frequency.MONTHLY, start), 1))
        assertEquals(dateOf(2027, 12, 30).timeInMillis, Recurrence.dateOf(rule(Frequency.YEARLY, start), 1))
    }

    @Test
    fun due_givesEveryMissedDateOnce() {
        val rule = rule(Frequency.MONTHLY, dateOf(2026, 9, 5).timeInMillis, done = 1)

        val due = Recurrence.due(rule, dateOf(2026, 12, 4).timeInMillis)

        assertEquals(
            listOf(dateOf(2026, 10, 5).timeInMillis, dateOf(2026, 11, 5).timeInMillis), due.map { it.date }
        )
        assertTrue(due.all { it.title == "Rent" && it.amount == 12000.0 && it.accountId == 3L })
        assertEquals(2, due.map { it.id }.toSet().size)
    }

    @Test
    fun due_includesOneDatedRightNow() {
        val now = dateOf(2026, 12, 4).timeInMillis
        assertEquals(1, Recurrence.due(rule(Frequency.DAILY, now), now).size)
    }

    @Test
    fun due_isEmptyWhilePausedAndBeforeTheStart() {
        val start = dateOf(2026, 12, 1).timeInMillis

        assertTrue(Recurrence.due(rule(Frequency.DAILY, start, paused = true), start + 1).isEmpty())
        assertTrue(Recurrence.due(rule(Frequency.DAILY, start), start - 1).isEmpty())
    }

    @Test
    fun resume_skipsTheDatesThatPassedWhilePaused() {
        val paused = rule(Frequency.MONTHLY, dateOf(2026, 1, 5).timeInMillis, done = 2, paused = true)
        val now = dateOf(2026, 12, 10).timeInMillis

        val resumed = Recurrence.resume(paused, now)

        assertTrue(Recurrence.due(resumed, now).isEmpty())
        assertEquals(dateOf(2027, 1, 5).timeInMillis, Recurrence.nextDate(resumed))
    }

    @Test
    fun ids_areTheSameEveryTimeForTheSameDate() {
        val rule = rule(Frequency.DAILY, dateOf(2026, 12, 1).timeInMillis)
        val first = Recurrence.due(rule, dateOf(2026, 12, 3).timeInMillis)
        val again = Recurrence.due(rule.copy(occurrencesDone = 1), dateOf(2026, 12, 3).timeInMillis)

        assertEquals(first.drop(1).map { it.id }, again.map { it.id })
    }
}
