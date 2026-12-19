package com.sajith.myfinance.ui

import com.sajith.myfinance.R
import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.AccountType
import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.Goal
import com.sajith.myfinance.models.GoalReminder
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.testutil.FakeAccountDao
import com.sajith.myfinance.testutil.FakeCategoryDao
import com.sajith.myfinance.testutil.FakeGoalDao
import com.sajith.myfinance.testutil.FakeSettingsRepository
import com.sajith.myfinance.testutil.FakeTransactionDao
import com.sajith.myfinance.testutil.MainDispatcherRule
import com.sajith.myfinance.testutil.dateOf
import com.sajith.myfinance.testutil.expense
import com.sajith.myfinance.testutil.repositoryOver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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

/** The budget, accounts, categories and goals screens. */
@OptIn(ExperimentalCoroutinesApi::class)
class MoneyScreensTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private fun <T> TestScope.collect(flow: Flow<T>): List<T> {
        val items = mutableListOf<T>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.toList(items) }
        return items
    }

    // --- Budget ---

    private fun TestScope.budget(settings: FakeSettingsRepository, categories: FakeCategoryDao) = BudgetViewModel(
        repositoryOver(FakeTransactionDao(listOf(expense(1, 400.0))), backgroundScope, mainRule.dispatcher),
        settings,
        categories,
        now = { dateOf(2026, 12, 18) }
    )

    @Test
    fun monthlyBudget_isSavedAndBlankRemovesIt() = runTest {
        val settings = FakeSettingsRepository(AppSettings("USD", 0.0))
        val viewModel = budget(settings, FakeCategoryDao())

        assertTrue(viewModel.setMonthlyBudget("25000"))
        assertEquals(AppSettings("USD", 25000.0), settings.settings.value)

        assertFalse(viewModel.setMonthlyBudget("abc"))
        assertEquals(25000.0, settings.settings.value.monthlyBudget, 0.0)

        assertTrue(viewModel.setMonthlyBudget(""))
        assertEquals(0.0, settings.settings.value.monthlyBudget, 0.0)
    }

    @Test
    fun categoryBudget_showsProgressAndLeavesTheOtherList() = runTest {
        val viewModel = budget(FakeSettingsRepository(), FakeCategoryDao())
        collect(viewModel.uiState)

        assertTrue(viewModel.setCategoryBudget("Food", "1000"))
        advanceUntilIdle()
        var state = viewModel.uiState.value!!
        assertEquals(40, state.byCategory.getValue("Food").progressPercent)
        assertFalse("Food" in state.otherCategories)

        assertTrue(viewModel.setCategoryBudget("Food", ""))
        advanceUntilIdle()
        state = viewModel.uiState.value!!
        assertTrue(state.byCategory.isEmpty())
        assertTrue("Food" in state.otherCategories)
    }

    // --- Accounts ---

    private val bank = Account(2, "Bank", AccountType.BANK)

    private fun TestScope.accounts(dao: FakeAccountDao) = AccountsViewModel(
        repositoryOver(FakeTransactionDao(), backgroundScope, mainRule.dispatcher), FakeSettingsRepository(), dao
    )

    @Test
    fun account_canOweMoneyButNeedsANameAndANumber() = runTest {
        val dao = FakeAccountDao()
        val viewModel = accounts(dao)

        assertFalse(viewModel.save(null, " ", AccountType.CARD, "5"))
        assertFalse(viewModel.save(null, "Card", AccountType.CARD, "five"))
        assertTrue(viewModel.save(null, " Card ", AccountType.CARD, "-1500"))
        advanceUntilIdle()

        val card = dao.rows.value.last()
        assertEquals("Card", card.name)
        assertEquals(-1500.0, card.openingBalance, 0.0)
    }

    @Test
    fun account_inUseOrCashCannotBeDeleted() = runTest {
        val dao = FakeAccountDao(Account.DEFAULT, bank, bank.copy(id = 3), used = setOf(2))
        val viewModel = accounts(dao)
        val messages = collect(viewModel.messages)

        viewModel.delete(bank)
        viewModel.delete(Account.DEFAULT)
        viewModel.delete(bank.copy(id = 3))
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L), dao.rows.value.map { it.id })
        assertEquals(List(2) { UiMessage(R.string.account_in_use) }, messages)
    }

    // --- Categories ---

    @Test
    fun category_nameMustBeNewInEitherLanguage() = runTest {
        val pets = CustomCategory("Pets", TransactionType.EXPENSE)
        val dao = FakeCategoryDao(pets)
        val viewModel = CategoriesViewModel(dao) { if (it == "Food") "ආහාර" else it }
        collect(viewModel.custom)

        listOf("", "pets", "food", "ආහාර").forEach {
            assertFalse(it, viewModel.save(null, it, TransactionType.EXPENSE))
        }
        // The same name is fine for income, and for the category itself
        assertTrue(viewModel.save(null, "Pets", TransactionType.INCOME))
        assertTrue(viewModel.save(pets, "PETS", TransactionType.EXPENSE))
        advanceUntilIdle()

        assertEquals(
            setOf(CustomCategory("Pets", TransactionType.INCOME), CustomCategory("PETS", TransactionType.EXPENSE)),
            dao.custom.value.toSet()
        )
    }

    // --- Goals ---

    @Test
    fun goal_isSavedAndItsMoneyNeverGoesBelowZero() = runTest {
        val dao = FakeGoalDao()
        val viewModel = GoalsViewModel(dao, FakeSettingsRepository(), now = { 500 })

        assertFalse(viewModel.save(null, "", "1000", null, GoalReminder.NONE))
        assertFalse(viewModel.save(null, "Trip", "0", null, GoalReminder.NONE))
        assertTrue(viewModel.save(null, "Trip", "1000", null, GoalReminder.WEEKLY))
        advanceUntilIdle()
        val goal = dao.rows.value.single()
        assertEquals(500L, goal.lastReminded)
        assertNull(goal.targetDate)

        assertTrue(viewModel.changeSaved(goal, "300", takeOut = false))
        assertTrue(viewModel.changeSaved(goal, "500", takeOut = true))
        assertFalse(viewModel.changeSaved(goal, "-1", takeOut = false))
        advanceUntilIdle()
        assertEquals(0.0, dao.rows.value.single().savedAmount, 0.0)
    }

    @Test
    fun goal_editKeepsWhatIsSavedAndOnlyANewReminderRestartsTheCount() = runTest {
        val goal = Goal(1, "Trip", 1000.0, 250.0, null, GoalReminder.WEEKLY, lastReminded = 10)
        val dao = FakeGoalDao(goal)
        val viewModel = GoalsViewModel(dao, FakeSettingsRepository(), now = { 500 })

        viewModel.save(goal, "Big trip", "2000", 900, GoalReminder.WEEKLY)
        advanceUntilIdle()
        assertEquals(goal.copy(name = "Big trip", targetAmount = 2000.0, targetDate = 900), dao.rows.value.single())

        viewModel.save(goal, "Trip", "1000", null, GoalReminder.MONTHLY)
        advanceUntilIdle()
        assertEquals(500L, dao.rows.value.single().lastReminded)
    }
}
