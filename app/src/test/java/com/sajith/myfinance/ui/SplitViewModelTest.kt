package com.sajith.myfinance.ui

import com.sajith.myfinance.R
import com.sajith.myfinance.domain.Repayment
import com.sajith.myfinance.models.Person
import com.sajith.myfinance.testutil.FakeCategoryDao
import com.sajith.myfinance.testutil.FakeSettingsRepository
import com.sajith.myfinance.testutil.FakeSplitDao
import com.sajith.myfinance.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SplitViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val nimal = Person(1, "Nimal")
    private val kavi = Person(2, "Kavi")
    private val all = listOf(Person.ME, 1L, 2L)
    private val dao = FakeSplitDao(nimal, kavi)

    private fun TestScope.viewModel(): SplitViewModel {
        val viewModel = SplitViewModel(dao, FakeSettingsRepository(), FakeCategoryDao(), now = { 1000 })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun equalSplit_thenSettlingUpLeavesEveryoneEven() = runTest {
        val viewModel = viewModel()
        assertNull(viewModel.addExpense("Dinner", "300", Person.ME, all, null, null))
        advanceUntilIdle()

        val state = viewModel.uiState.value!!
        assertEquals(mapOf(Person.ME to 200.0, 1L to -100.0, 2L to -100.0), state.balances)
        assertEquals(setOf(Repayment(1, 0, 100.0), Repayment(2, 0, 100.0)), state.repayments.toSet())

        state.repayments.forEach(viewModel::settle)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value!!.balances.isEmpty())
    }

    @Test
    fun ownShare_isAddedToExpensesAndDeletedWithTheSharedExpense() = runTest {
        val viewModel = viewModel()
        viewModel.addExpense("Dinner", "300", paidBy = 1, sharedBy = all, customShares = null, ownCategory = "Food")
        advanceUntilIdle()

        val own = dao.transactions.single()
        assertEquals(100.0, own.amount, 0.0)
        assertEquals("Food", own.category)

        viewModel.deleteExpense(dao.expenses.value.single())
        advanceUntilIdle()
        assertTrue(dao.transactions.isEmpty())
        assertTrue(dao.shares.value.isEmpty())
    }

    @Test
    fun customShares_mustAddUpAndBlankMeansNothing() = runTest {
        val viewModel = viewModel()
        fun add(shares: Map<Long, String>) = viewModel.addExpense("Rent", "300", Person.ME, all, shares, "Bills")

        assertEquals(R.string.split_shares_dont_add_up, add(mapOf(1L to "100", 2L to "100")))
        assertEquals(R.string.split_shares_dont_add_up, add(mapOf(1L to "300", 2L to "x")))
        assertNull(add(mapOf(1L to "100", 2L to "200", Person.ME to "")))
        advanceUntilIdle()

        assertEquals(setOf(1L, 2L), dao.shares.value.map { it.personId }.toSet())
        assertTrue(dao.transactions.isEmpty())
    }

    @Test
    fun addExpense_explainsWhatIsMissing() = runTest {
        val viewModel = viewModel()
        assertEquals(R.string.enter_title, viewModel.addExpense(" ", "300", 0, all, null, null))
        assertEquals(R.string.amount_above_zero, viewModel.addExpense("Rent", "0", 0, all, null, null))
        assertEquals(R.string.split_choose_people, viewModel.addExpense("Rent", "300", 0, emptyList(), null, null))
        assertTrue(dao.expenses.value.isEmpty())
    }

    @Test
    fun people_needDifferentNamesAndStayWhileTheyHaveExpenses() = runTest {
        val viewModel = viewModel()
        val messages = mutableListOf<UiMessage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.messages.toList(messages) }

        assertFalse(viewModel.savePerson(null, "nimal"))
        assertTrue(viewModel.savePerson(nimal, "NIMAL"))

        viewModel.addExpense("Bus", "100", Person.ME, listOf(0, 1), null, null)
        advanceUntilIdle()
        viewModel.deletePerson(nimal)
        viewModel.deletePerson(kavi)
        advanceUntilIdle()

        assertEquals(listOf("NIMAL"), dao.people.value.map { it.name })
        assertEquals(listOf(UiMessage(R.string.person_in_use)), messages)
    }
}
