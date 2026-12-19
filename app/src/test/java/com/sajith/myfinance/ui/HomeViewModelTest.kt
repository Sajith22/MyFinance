package com.sajith.myfinance.ui

import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.domain.BudgetAlert
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.AccountType
import com.sajith.myfinance.models.CategoryBudget
import com.sajith.myfinance.testutil.FakeAccountDao
import com.sajith.myfinance.testutil.FakeCategoryDao
import com.sajith.myfinance.testutil.FakeSettingsRepository
import com.sajith.myfinance.testutil.FakeTransactionDao
import com.sajith.myfinance.testutil.MainDispatcherRule
import com.sajith.myfinance.testutil.dateOf
import com.sajith.myfinance.testutil.expense
import com.sajith.myfinance.testutil.income
import com.sajith.myfinance.testutil.repositoryOver
import com.sajith.myfinance.testutil.transfer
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

    private fun TestScope.homeViewModel(
        dao: FakeTransactionDao,
        settings: FakeSettingsRepository,
        accounts: FakeAccountDao = FakeAccountDao(),
        categories: FakeCategoryDao = FakeCategoryDao()
    ) =
        HomeViewModel(
            repositoryOver(dao, backgroundScope, mainRule.dispatcher),
            settings,
            accounts,
            categories,
            now = { today.clone() as Calendar }
        )

    private fun TestScope.collectNotices(viewModel: HomeViewModel): List<BudgetNotice> {
        val notices = mutableListOf<BudgetNotice>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.budgetNotices.toList(notices)
        }
        return notices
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
        val notices = collectNotices(viewModel)

        dao.insert(expense(2, 400.0)) // 90%: warn
        advanceUntilIdle()
        dao.insert(expense(3, 50.0))  // 95%: still near, no repeat
        viewModel.refresh()           // coming back to Home: no repeat
        advanceUntilIdle()
        dao.insert(expense(4, 100.0)) // 105%: over
        advanceUntilIdle()

        assertEquals(
            listOf(BudgetNotice(null, BudgetAlert.NEAR_LIMIT), BudgetNotice(null, BudgetAlert.OVER_LIMIT)),
            notices
        )
    }

    @Test
    fun budgetAlerts_repeatAfterSpendingDropsBelowTheLimit() = runTest {
        val dao = FakeTransactionDao(listOf(expense(1, 950.0)))
        val viewModel = homeViewModel(dao, FakeSettingsRepository(AppSettings("LKR", 1000.0)))
        val notices = collectNotices(viewModel)
        advanceUntilIdle()

        dao.deleteById(1)              // back to 0%
        advanceUntilIdle()
        dao.insert(expense(2, 920.0))  // 92% again
        advanceUntilIdle()

        assertEquals(List(2) { BudgetNotice(null, BudgetAlert.NEAR_LIMIT) }, notices)
    }

    @Test
    fun categoryBudget_getsItsOwnNotice() = runTest {
        val dao = FakeTransactionDao()
        val categories = FakeCategoryDao().apply { setBudget(CategoryBudget("Food", 100.0)) }
        val viewModel = homeViewModel(dao, FakeSettingsRepository(), categories = categories)
        val notices = collectNotices(viewModel)

        dao.insert(expense(1, 500.0, "Transport"))
        dao.insert(expense(2, 100.0, "Food"))
        advanceUntilIdle()

        assertEquals(listOf(BudgetNotice("Food", BudgetAlert.OVER_LIMIT)), notices)
    }

    @Test
    fun balance_countsOpeningBalancesButNotTransfers() = runTest {
        val bank = Account(2, "Bank", AccountType.BANK, openingBalance = 1000.0)
        val dao = FakeTransactionDao(listOf(transfer(1, 300.0, from = 2, to = 1), expense(2, 50.0)))
        val viewModel = homeViewModel(
            dao, FakeSettingsRepository(), accounts = FakeAccountDao(Account.DEFAULT, bank)
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value!!
        assertEquals(950.0, state.balance, 0.001)
        assertEquals(listOf(250.0, 700.0), state.accounts.map { it.balance })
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
