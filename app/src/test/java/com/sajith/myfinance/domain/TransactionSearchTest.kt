package com.sajith.myfinance.domain

import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.testutil.dateOf
import com.sajith.myfinance.testutil.expense
import com.sajith.myfinance.testutil.income
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class TransactionSearchTest {

    private val today = dateOf(2026, 12, 19)

    private val all = listOf(
        expense(1, 150.0, "Food", dateOf(2026, 12, 10)).copy(title = "Lunch"),
        expense(2, 1020.0, "Transport", dateOf(2026, 12, 12)),
        expense(3, 2000.0, "Entertainment", dateOf(2026, 11, 20)).copy(title = "Film"),
        income(4, 15000.0, "Gift", dateOf(2026, 12, 1))
    )

    private fun search(filter: TransactionFilter) =
        TransactionSearch.search(all, filter, today).map { it.id }

    @Test
    fun noFilter_returnsEverythingNewestFirst() {
        assertEquals(listOf(2L, 1L, 4L, 3L), search(TransactionFilter()))
        assertFalse(TransactionFilter().isActive)
    }

    @Test
    fun sameDate_showsTheLastAddedFirst() {
        val sameDay = listOf(expense(1, 1.0), expense(2, 1.0))
        assertEquals(listOf(2L, 1L), TransactionSearch.search(sameDay, TransactionFilter(), today).map { it.id })
    }

    @Test
    fun query_matchesTitleOrCategoryInAnyCase() {
        assertEquals(listOf(1L), search(TransactionFilter(query = " LUNCH ")))
        assertEquals(listOf(2L), search(TransactionFilter(query = "transp")))
        assertTrue(search(TransactionFilter(query = "rent")).isEmpty())
    }

    @Test
    fun typeAndCategories() {
        assertEquals(listOf(4L), search(TransactionFilter(type = TransactionType.INCOME)))
        assertEquals(listOf(1L, 3L), search(TransactionFilter(categories = setOf("Food", "Entertainment"))))
    }

    @Test
    fun amounts_includeBothLimits() {
        assertEquals(listOf(2L, 1L), search(TransactionFilter(minAmount = 150.0, maxAmount = 1020.0)))
        assertEquals(listOf(4L, 3L), search(TransactionFilter(minAmount = 1020.01)))
    }

    @Test
    fun timeFrame_isUsedUnlessDatesAreChosen() {
        assertEquals(listOf(3L), search(TransactionFilter(timeFrame = TimeFrame.LAST_MONTH)))
        val dates = DateRange(dateOf(2026, 12, 10).timeInMillis, dateOf(2026, 12, 12).timeInMillis)
        // The end itself is left out
        assertEquals(listOf(1L), search(TransactionFilter(timeFrame = TimeFrame.LAST_MONTH, customDates = dates)))
    }

    @Test
    fun everyFilterMustMatch() {
        assertTrue(search(TransactionFilter(query = "lunch", minAmount = 500.0)).isEmpty())
    }

    @Test
    fun pickedDays_coverWholeDaysOnThePhone() {
        fun midnight(timeZone: TimeZone, day: Int) = Calendar.getInstance(timeZone).run {
            clear()
            set(2026, Calendar.DECEMBER, day)
            timeInMillis
        }
        val utc = TimeZone.getTimeZone("UTC")

        // Colombo is ahead of UTC, New York is behind it
        listOf("Asia/Colombo", "America/New_York").forEach { id ->
            val zone = TimeZone.getTimeZone(id)
            assertEquals(
                id,
                DateRange(midnight(zone, 10), midnight(zone, 13)),
                DateRange.ofPickedDays(midnight(utc, 10), midnight(utc, 12), zone)
            )
        }
    }
}
