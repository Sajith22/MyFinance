package com.sajith.myfinance.ui

import android.database.SQLException
import com.sajith.myfinance.data.TransactionDao
import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.testutil.FakeCategoryDao
import com.sajith.myfinance.testutil.FakeTransactionDao
import com.sajith.myfinance.testutil.MainDispatcherRule
import com.sajith.myfinance.testutil.dateOf
import com.sajith.myfinance.testutil.expense
import com.sajith.myfinance.testutil.repositoryOver
import com.sajith.myfinance.ui.QuickAddViewModel.Event
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuickAddViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val today = dateOf(2026, 12, 19).timeInMillis

    private fun TestScope.viewModel(dao: TransactionDao, categories: FakeCategoryDao = FakeCategoryDao()) =
        QuickAddViewModel(repositoryOver(dao, backgroundScope, mainRule.dispatcher), categories, now = { today })

    private fun TestScope.collectEvents(viewModel: QuickAddViewModel): List<Event> {
        val events = mutableListOf<Event>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.toList(events) }
        return events
    }

    @Test
    fun save_addsAnExpenseForTodayTitledWithItsCategory() = runTest {
        val dao = FakeTransactionDao()
        val viewModel = viewModel(dao)
        val events = collectEvents(viewModel)

        assertTrue(viewModel.save("450.50", "Food"))
        advanceUntilIdle()

        val expected = Transaction(today, "Food", 450.5, "Food", today, TransactionType.EXPENSE)
        assertEquals(listOf(expected), dao.getAll())
        assertEquals(listOf(Event.Added(expected)), events)
    }

    @Test
    fun save_rejectsAnythingButAnAmountAboveZero() = runTest {
        val dao = FakeTransactionDao()
        val viewModel = viewModel(dao)
        val events = collectEvents(viewModel)

        listOf("", ".", "0", "-5", "1.2.3", "NaN", "Infinity").forEach { text ->
            assertFalse("\"$text\" should be rejected", viewModel.save(text, "Food"))
        }
        advanceUntilIdle()

        assertEquals(0, dao.count())
        assertTrue(events.isEmpty())
    }

    @Test
    fun undo_removesOnlyTheAddedExpense() = runTest {
        val dao = FakeTransactionDao(listOf(expense(1, 100.0)))
        val viewModel = viewModel(dao)
        val events = collectEvents(viewModel)
        viewModel.save("50", "Transport")
        advanceUntilIdle()

        viewModel.undo((events.single() as Event.Added).transaction)
        advanceUntilIdle()

        assertEquals(listOf(1L), dao.getAll().map { it.id })
    }

    @Test
    fun save_reportsADatabaseError() = runTest {
        val failingDao = object : TransactionDao by FakeTransactionDao() {
            override suspend fun insert(transaction: Transaction) = throw SQLException("disk full")
        }
        val viewModel = viewModel(failingDao)
        val events = collectEvents(viewModel)

        viewModel.save("50", "Food")
        advanceUntilIdle()

        assertEquals(listOf(Event.Failed), events)
    }

    @Test
    fun categories_putTheMostUsedFirst() = runTest {
        val viewModel = viewModel(FakeTransactionDao(listOf(expense(1, 10.0, "Bills"))))
        advanceUntilIdle()

        assertEquals("Bills", viewModel.categories.value!!.first())
    }

    @Test
    fun categories_includeTheUsersOwnExpenseCategories() = runTest {
        val viewModel = viewModel(
            FakeTransactionDao(),
            FakeCategoryDao(
                CustomCategory("Pets", TransactionType.EXPENSE),
                CustomCategory("Tutoring", TransactionType.INCOME)
            )
        )
        advanceUntilIdle()

        val categories = viewModel.categories.value!!
        assertTrue("Pets" in categories)
        assertFalse("Tutoring" in categories)
    }

    @Test
    fun save_usesTheChosenAccount() = runTest {
        val dao = FakeTransactionDao()
        viewModel(dao).save("50", "Food", accountId = 9)
        advanceUntilIdle()

        assertEquals(9L, dao.getAll().single().accountId)
    }
}
