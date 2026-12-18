package com.sajith.myfinance.ui

import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.domain.BudgetAlert
import com.sajith.myfinance.testutil.FakeSettingsRepository
import com.sajith.myfinance.testutil.FakeTransactionDao
import com.sajith.myfinance.testutil.MainDispatcherRule
import com.sajith.myfinance.testutil.dateOf
import com.sajith.myfinance.testutil.expense
import com.sajith.myfinance.testutil.income
import com.sajith.myfinance.testutil.repositoryOver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val today = dateOf(2026, 12, 18)

    private fun TestScope.homeViewModel(dao: FakeTransactionDao, settings: FakeSettingsRepository) =
        HomeViewModel(
            repositoryOver(dao, backgroundScope, mainRule.dispatcher),
            settings,
            now = { today.clone() as Calendar }
        )

    private fun TestScope.collectAlerts(viewModel: HomeViewModel): List<BudgetAlert> {
        val alerts = mutableListOf<BudgetAlert>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.budgetAlerts.toList(alerts)
        }
        return alerts
    }

    @Test
    fun state_showsBalanceBudgetAndCurrency() = runTest {
        val dao = FakeTransactionDao(listOf(income(1, 1000.0), expense(2, 950.0)))
        val viewModel = homeViewModel(dao, FakeSettingsRepository(AppSettings("LKR", 1000.0)))
        advanceUntilIdle()

        val state = viewModel.uiState.value!!
        assertEquals(2, state.transactions.size)
        assertEquals("LKR", state.currency)
        assertEquals(50.0, state.balance, 0.001)
        assertEquals(95, state.budget!!.progressPercent)
    }

    @Test
    fun state_hasNoBudgetWhenNoneIsSet() = runTest {
        val viewModel = homeViewModel(FakeTransactionDao(listOf(expense(1, 10.0))), FakeSettingsRepository())
        advanceUntilIdle()

        assertNull(viewModel.uiState.value!!.budget)
    }

    @Test
    fun state_followsSettingsChanges() = runTest {
        val settings = FakeSettingsRepository(AppSettings("USD", 0.0))
        val viewModel = homeViewModel(FakeTransactionDao(), settings)
        advanceUntilIdle()

        settings.update(AppSettings("EUR", 500.0))
        advanceUntilIdle()

        assertEquals("EUR", viewModel.uiState.value!!.currency)
        assertEquals(500.0, viewModel.uiState.value!!.budget!!.budget, 0.001)
    }

    @Test
    fun budgetAlerts_areSentOncePerLevel() = runTest {
        val dao = FakeTransactionDao(listOf(expense(1, 500.0)))
        val viewModel = homeViewModel(dao, FakeSettingsRepository(AppSettings("LKR", 1000.0)))
        val alerts = collectAlerts(viewModel)

        dao.insert(expense(2, 400.0)) // 90%: warn
        advanceUntilIdle()
        dao.insert(expense(3, 50.0))  // 95%: still near, no repeat
        viewModel.refresh()           // coming back to Home: no repeat
        advanceUntilIdle()
        dao.insert(expense(4, 100.0)) // 105%: over
        advanceUntilIdle()

        assertEquals(listOf(BudgetAlert.NEAR_LIMIT, BudgetAlert.OVER_LIMIT), alerts)
    }

    @Test
    fun budgetAlerts_repeatAfterSpendingDropsBelowTheLimit() = runTest {
        val dao = FakeTransactionDao(listOf(expense(1, 950.0)))
        val viewModel = homeViewModel(dao, FakeSettingsRepository(AppSettings("LKR", 1000.0)))
        val alerts = collectAlerts(viewModel)
        advanceUntilIdle()

        dao.deleteById(1)              // back to 0%
        advanceUntilIdle()
        dao.insert(expense(2, 920.0))  // 92% again
        advanceUntilIdle()

        assertEquals(listOf(BudgetAlert.NEAR_LIMIT, BudgetAlert.NEAR_LIMIT), alerts)
    }

    @Test
    fun deleteTransaction_removesItFromTheList() = runTest {
        val dao = FakeTransactionDao(listOf(expense(1, 10.0), expense(2, 20.0)))
        val viewModel = homeViewModel(dao, FakeSettingsRepository())
        advanceUntilIdle()

        viewModel.deleteTransaction(1)
        advanceUntilIdle()

        assertEquals(listOf(2L), viewModel.uiState.value!!.transactions.map { it.id })
        assertTrue(dao.getById(1) == null)
    }
}
