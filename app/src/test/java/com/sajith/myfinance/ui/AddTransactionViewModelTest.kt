package com.sajith.myfinance.ui

import androidx.lifecycle.SavedStateHandle
import com.sajith.myfinance.R
import com.sajith.myfinance.data.RecurringRepository
import com.sajith.myfinance.models.Frequency
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.testutil.FakeAccountDao
import com.sajith.myfinance.testutil.FakeCategoryDao
import com.sajith.myfinance.testutil.FakeRecurringDao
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
    private val recurringDao = FakeRecurringDao()

    private fun TestScope.viewModel(dao: FakeTransactionDao, vararg state: Pair<String, Any>) =
        AddTransactionViewModel(
            repositoryOver(dao, backgroundScope, mainRule.dispatcher),
            RecurringRepository(recurringDao) { editDate },
            FakeAccountDao(),
            FakeCategoryDao(),
            SavedStateHandle(mapOf(*state))
        )

    private fun TestScope.collectEvents(viewModel: AddTransactionViewModel): List<Event> {
        val events = mutableListOf<Event>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.toList(events) }
        return events
    }

    private fun message(text: Int, close: Boolean = false) = Event.Message(UiMessage(text), close)

    private fun lunch(form: TransactionForm) =
        form.copy(title = "Lunch", amount = "450", category = "Food", date = editDate)

    @Test
    fun save_addsANewTransactionAndCloses() = runTest {
        val dao = FakeTransactionDao()
        val viewModel = viewModel(dao)
        val events = collectEvents(viewModel)

        viewModel.edit(::lunch)
        viewModel.save()
        advanceUntilIdle()

        val saved = dao.getAll().single()
        assertEquals("Lunch", saved.title)
        assertEquals(450.0, saved.amount, 0.001)
        assertEquals(TransactionType.EXPENSE, saved.type)
        assertEquals(editDate, saved.date)
        assertEquals(listOf(message(R.string.transaction_added, close = true)), events)
    }

    @Test
    fun save_withInvalidInputShowsTheReasonAndSavesNothing() = runTest {
        val dao = FakeTransactionDao()
        val viewModel = viewModel(dao)
        val events = collectEvents(viewModel)

        viewModel.edit { lunch(it).copy(title = "") }
        viewModel.save()
        advanceUntilIdle()

        assertEquals(0, dao.count())
        assertEquals(listOf(message(R.string.enter_title)), events)
        assertFalse(viewModel.isBusy.value)
    }

    @Test
    fun save_aTransferKeepsBothAccountsAndNoCategory() = runTest {
        val dao = FakeTransactionDao()
        val viewModel = viewModel(dao, AddTransactionViewModel.ARG_TYPE to "TRANSFER")

        viewModel.edit { it.copy(amount = "100", toAccountId = 2) }
        viewModel.save()
        advanceUntilIdle()

        val saved = dao.getAll().single()
        assertEquals(TransactionType.TRANSFER, saved.type)
        assertEquals(1L, saved.accountId)
        assertEquals(2L, saved.toAccountId)
        assertEquals("", saved.category)
    }

    @Test
    fun save_aRepeatingTransactionMakesARule() = runTest {
        val dao = FakeTransactionDao()
        val viewModel = viewModel(dao)
        val events = collectEvents(viewModel)

        viewModel.edit { lunch(it).copy(repeat = Frequency.WEEKLY) }
        viewModel.save()
        advanceUntilIdle()

        assertEquals(Frequency.WEEKLY, recurringDao.rules.value.single().frequency)
        assertEquals(1, recurringDao.added.size)
        assertEquals(0, dao.count())
        assertEquals(listOf(message(R.string.recurring_added, close = true)), events)
    }

    @Test
    fun changingTheType_clearsTheCategory() = runTest {
        val viewModel = viewModel(FakeTransactionDao())
        viewModel.edit(::lunch)
        viewModel.edit { it.copy(type = TransactionType.INCOME) }

        assertEquals("", viewModel.form.value.category)
        assertEquals("Lunch", viewModel.form.value.title)
    }

    @Test
    fun editing_fillsTheFormThenUpdatesTheSameTransaction() = runTest {
        val dao = FakeTransactionDao(listOf(expense(7, 100.0).copy(date = editDate, accountId = 4)))
        val viewModel = viewModel(dao, AddTransactionViewModel.ARG_TRANSACTION_ID to 7L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        assertTrue(viewModel.isEditing)
        assertEquals(
            TransactionForm(
                title = "Expense 7", amount = "100", category = "Food", accountId = 4, date = editDate
            ),
            viewModel.form.value
        )

        viewModel.edit { it.copy(title = "Bus pass", amount = "120", category = "Transport") }
        viewModel.save()
        advanceUntilIdle()

        val updated = dao.getById(7)!!
        assertEquals("Bus pass", updated.title)
        assertEquals("Transport", updated.category)
        assertEquals(editDate, updated.date)
        assertEquals(4L, updated.accountId)
        assertEquals(1, dao.count())
        assertEquals(message(R.string.transaction_updated, close = true), events.last())
    }

    @Test
    fun editing_afterRestoreDoesNotOverwriteTheForm() = runTest {
        val typed = TransactionForm(title = "Half typed", date = 5)
        val viewModel = viewModel(
            FakeTransactionDao(listOf(expense(7, 100.0))),
            AddTransactionViewModel.ARG_TRANSACTION_ID to 7L,
            "form_filled" to true,
            "form" to typed
        )
        advanceUntilIdle()

        assertEquals(typed, viewModel.form.value)
        assertFalse(viewModel.isBusy.value)
    }

    @Test
    fun editing_aMissingTransactionClosesTheScreen() = runTest {
        val viewModel = viewModel(FakeTransactionDao(), AddTransactionViewModel.ARG_TRANSACTION_ID to 99L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        assertEquals(listOf(message(R.string.transaction_not_found, close = true)), events)
    }

    @Test
    fun delete_removesItAndHandsItBackForUndo() = runTest {
        val original = expense(7, 100.0)
        val dao = FakeTransactionDao(listOf(original))
        val viewModel = viewModel(dao, AddTransactionViewModel.ARG_TRANSACTION_ID to 7L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        viewModel.delete()
        advanceUntilIdle()

        assertEquals(0, dao.count())
        assertEquals(listOf(Event.Deleted(original)), events)
    }

    @Test
    fun sharedBankMessage_fillsInTheForm() = runTest {
        val viewModel = viewModel(
            FakeTransactionDao(),
            AddTransactionViewModel.ARG_TYPE to "INCOME",
            AddTransactionViewModel.ARG_TITLE to "Refund",
            AddTransactionViewModel.ARG_AMOUNT to "350.5"
        )

        assertFalse(viewModel.isEditing)
        with(viewModel.form.value) {
            assertEquals(TransactionType.INCOME, type)
            assertEquals("Refund", title)
            assertEquals("350.5", amount)
        }
    }
}
