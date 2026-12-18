package com.sajith.myfinance.ui

import androidx.lifecycle.SavedStateHandle
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.testutil.FakeTransactionDao
import com.sajith.myfinance.testutil.MainDispatcherRule
import com.sajith.myfinance.testutil.dateOf
import com.sajith.myfinance.testutil.expense
import com.sajith.myfinance.testutil.repositoryOver
import com.sajith.myfinance.ui.AddTransactionViewModel.Event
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
class AddTransactionViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val editDate = dateOf(2026, 11, 3).timeInMillis

    private fun TestScope.viewModel(dao: FakeTransactionDao, vararg state: Pair<String, Any>) =
        AddTransactionViewModel(
            repositoryOver(dao, backgroundScope, mainRule.dispatcher),
            SavedStateHandle(mapOf(*state))
        )

    private fun TestScope.collectEvents(viewModel: AddTransactionViewModel): List<Event> {
        val events = mutableListOf<Event>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.toList(events) }
        return events
    }

    @Test
    fun save_addsANewTransactionAndCloses() = runTest {
        val dao = FakeTransactionDao()
        val viewModel = viewModel(dao)
        val events = collectEvents(viewModel)

        viewModel.setDate(editDate)
        viewModel.save("Lunch", "450", "Food", isIncome = false)
        advanceUntilIdle()

        val saved = dao.getAll().single()
        assertEquals("Lunch", saved.title)
        assertEquals(450.0, saved.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, saved.type)
        assertEquals(editDate, saved.date)
        assertEquals(listOf(Event.Message("Transaction added", close = true)), events)
    }

    @Test
    fun save_withInvalidInputShowsTheReasonAndSavesNothing() = runTest {
        val dao = FakeTransactionDao()
        val viewModel = viewModel(dao)
        val events = collectEvents(viewModel)

        viewModel.save("", "450", "Food", isIncome = false)
        advanceUntilIdle()

        assertEquals(0, dao.count())
        assertEquals(listOf(Event.Message("Please enter a title")), events)
        assertFalse(viewModel.isBusy.value)
    }

    @Test
    fun editing_fillsTheFormThenUpdatesTheSameTransaction() = runTest {
        val dao = FakeTransactionDao(listOf(expense(7, 100.0)))
        val original = dao.getById(7)!!.copy(date = editDate)
        dao.update(original)
        val viewModel = viewModel(dao, AddTransactionViewModel.EXTRA_TRANSACTION_ID to 7L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        assertTrue(viewModel.isEditing)
        assertEquals(Event.FillForm(original), events.first())
        assertEquals(editDate, viewModel.selectedDate.value)

        viewModel.save("Bus pass", "120", "Transport", isIncome = false)
        advanceUntilIdle()

        val updated = dao.getById(7)!!
        assertEquals("Bus pass", updated.title)
        assertEquals("Transport", updated.category)
        assertEquals(editDate, updated.date)
        assertEquals(1, dao.count())
        assertEquals(Event.Message("Transaction updated", close = true), events.last())
    }

    @Test
    fun editing_afterRestoreDoesNotOverwriteTheForm() = runTest {
        val dao = FakeTransactionDao(listOf(expense(7, 100.0)))
        val viewModel = viewModel(
            dao,
            AddTransactionViewModel.EXTRA_TRANSACTION_ID to 7L,
            "form_filled" to true,
            "selected_date" to 5L
        )
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        assertTrue(events.none { it is Event.FillForm })
        assertEquals(5L, viewModel.selectedDate.value)
        assertFalse(viewModel.isBusy.value)
    }

    @Test
    fun editing_aMissingTransactionClosesTheScreen() = runTest {
        val viewModel = viewModel(FakeTransactionDao(), AddTransactionViewModel.EXTRA_TRANSACTION_ID to 99L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        assertEquals(listOf(Event.Message("Transaction not found", close = true)), events)
    }
}
