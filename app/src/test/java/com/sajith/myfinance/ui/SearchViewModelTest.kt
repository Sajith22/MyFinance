package com.sajith.myfinance.ui

import androidx.lifecycle.SavedStateHandle
import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.domain.DateRange
import com.sajith.myfinance.domain.TimeFrame
import com.sajith.myfinance.domain.TransactionFilter
import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.testutil.FakeAccountDao
import com.sajith.myfinance.testutil.FakeCategoryDao
import com.sajith.myfinance.testutil.FakeSettingsRepository
import com.sajith.myfinance.testutil.FakeTransactionDao
import com.sajith.myfinance.testutil.MainDispatcherRule
import com.sajith.myfinance.testutil.dateOf
import com.sajith.myfinance.testutil.expense
import com.sajith.myfinance.testutil.income
import com.sajith.myfinance.testutil.repositoryOver
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val dao = FakeTransactionDao(
        listOf(expense(1, 150.0, "Food"), expense(2, 1020.0, "Pets"), income(3, 5000.0))
    )

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): SearchViewModel {
        val viewModel = SearchViewModel(
            repositoryOver(dao, backgroundScope, mainRule.dispatcher),
            FakeSettingsRepository(AppSettings("LKR", 0.0)),
            FakeAccountDao(),
            FakeCategoryDao(CustomCategory("Gym", TransactionType.EXPENSE)),
            savedState,
            categoryName = { if (it == "Food") "ආහාර" else it },
            now = { dateOf(2026, 12, 19) }
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun state_showsResultsWithTheirTotals() = runTest {
        val viewModel = viewModel()
        viewModel.setAmounts("1000", "")
        advanceUntilIdle()

        val state = viewModel.uiState.value!!
        assertEquals(listOf(2L, 3L), state.results.map { it.id })
        assertEquals(1020.0, state.totalExpenses, 0.001)
        assertEquals(5000.0, state.totalIncome, 0.001)
        assertEquals("LKR", state.currency)
    }

    @Test
    fun categories_includeOnesOnlyFoundInTheDataWithoutRepeats() = runTest {
        val categories = viewModel().uiState.value!!.categories

        assertTrue("Pets" in categories)
        assertTrue("Gym" in categories)
        assertEquals(1, categories.count { it == "Other" })
    }

    @Test
    fun query_findsACategoryByItsTranslatedName() = runTest {
        val viewModel = viewModel()
        viewModel.setQuery("ආහාර")
        advanceUntilIdle()

        assertEquals(listOf(1L), viewModel.uiState.value!!.results.map { it.id })
    }

    @Test
    fun setAmounts_rejectsARangeThatMakesNoSense() = runTest {
        val viewModel = viewModel()

        assertFalse(viewModel.setAmounts("100", "50"))
        assertFalse(viewModel.setAmounts(".", ""))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value!!.filter.isActive)

        assertTrue(viewModel.setAmounts("50", "50"))
    }

    @Test
    fun choosingATimeFrame_replacesCustomDatesAndTheReverse() = runTest {
        val viewModel = viewModel()
        viewModel.setCustomDates(DateRange(1, 2))
        viewModel.setTimeFrame(TimeFrame.THIS_MONTH)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value!!.filter.customDates)

        viewModel.setCustomDates(DateRange(1, 2))
        advanceUntilIdle()
        assertEquals(TimeFrame.ALL_TIME, viewModel.uiState.value!!.filter.timeFrame)
    }

    @Test
    fun deleting_updatesTheResultsAndKeepsTheFilter() = runTest {
        val viewModel = viewModel()
        viewModel.setQuery("expense")
        viewModel.deleteTransaction(1)
        advanceUntilIdle()

        assertEquals(listOf(2L), viewModel.uiState.value!!.results.map { it.id })
    }

    @Test
    fun clearFilters_showsEverythingAgain() = runTest {
        val viewModel = viewModel()
        viewModel.setQuery("nothing like this")
        viewModel.clearFilters()
        advanceUntilIdle()

        assertEquals(3, viewModel.uiState.value!!.results.size)
    }

    @Test
    fun filter_survivesBeingSavedAndRestoredByAndroid() = runTest {
        val filter = TransactionFilter(
            query = "a", categories = setOf("Food"), customDates = DateRange(1, 2), minAmount = 5.0
        )
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(filter) }.toByteArray()
        val restored = ObjectInputStream(ByteArrayInputStream(bytes)).readObject()

        val viewModel = viewModel(SavedStateHandle(mapOf("filter" to restored)))

        assertEquals(filter, viewModel.uiState.value!!.filter)
    }
}
