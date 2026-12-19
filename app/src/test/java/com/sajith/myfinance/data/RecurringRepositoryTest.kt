package com.sajith.myfinance.data

import com.sajith.myfinance.models.Frequency
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.testutil.FakeRecurringDao
import com.sajith.myfinance.testutil.dateOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringRepositoryTest {

    private var now = dateOf(2026, 12, 10).timeInMillis
    private val dao = FakeRecurringDao()
    private val repository = RecurringRepository(dao) { now }

    private val rule = RecurringTransaction(
        id = 5, title = "Rent", amount = 100.0, category = "Bills", type = TransactionType.EXPENSE,
        accountId = 1, frequency = Frequency.MONTHLY, startDate = dateOf(2026, 12, 10).timeInMillis
    )

    @Test
    fun add_addsTheFirstOneStraightAwayIfItIsDue() = runTest {
        repository.add(rule)
        assertEquals(1, dao.added.size)
    }

    @Test
    fun addDue_addsEachDateOnlyOnce() = runTest {
        repository.add(rule)
        now = dateOf(2027, 2, 10).timeInMillis

        assertEquals(2, repository.addDue())
        assertEquals(0, repository.addDue())
        assertEquals(3, dao.added.size)
    }

    @Test
    fun pausing_missesDatesWithoutCatchingUpLater() = runTest {
        repository.add(rule)
        repository.setPaused(dao.getAll().single(), true)
        now = dateOf(2027, 2, 20).timeInMillis
        assertEquals(0, repository.addDue())

        repository.setPaused(dao.getAll().single(), false)
        assertEquals(0, repository.addDue())

        now = dateOf(2027, 3, 10).timeInMillis
        assertEquals(1, repository.addDue())
    }
}
