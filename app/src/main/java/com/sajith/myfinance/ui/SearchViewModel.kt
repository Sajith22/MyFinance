package com.sajith.myfinance.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.AccountDao
import com.sajith.myfinance.data.CategoryDao
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.domain.Categories
import com.sajith.myfinance.domain.DateRange
import com.sajith.myfinance.domain.TimeFrame
import com.sajith.myfinance.domain.TransactionFilter
import com.sajith.myfinance.domain.TransactionSearch
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class SearchUiState(
    val filter: TransactionFilter,
    /** Newest first. */
    val results: List<Transaction>,
    val totalIncome: Double,
    val totalExpenses: Double,
    val currency: String,
    /** Every category the user can pick, including ones that only appear in their data. */
    val categories: List<String>,
    val accounts: List<Account>
)

class SearchViewModel(
    private val transactionRepository: TransactionRepository,
    settingsRepository: SettingsRepository,
    accountDao: AccountDao,
    categoryDao: CategoryDao,
    private val savedState: SavedStateHandle,
    /** A category's name in the user's language. */
    private val categoryName: (String) -> String = { it },
    private val now: () -> Calendar = { Calendar.getInstance() }
) : ViewModel() {

    // In saved state, so the filters survive rotation and the app being closed by Android
    private val filter = savedState.getStateFlow(KEY_FILTER, TransactionFilter())

    /** Null until the first data arrives from the database. */
    val uiState: StateFlow<SearchUiState?> = combine(
        transactionRepository.observeAll(),
        settingsRepository.settings,
        accountDao.observeAll(),
        categoryDao.observeCustom(),
        filter
    ) { transactions, settings, accounts, custom, filter ->
        val results = TransactionSearch.search(transactions, filter, now(), categoryName)
        SearchUiState(
            filter = filter,
            results = results,
            totalIncome = results.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
            totalExpenses = results.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount },
            currency = settings.currency,
            categories = (
                Categories.of(TransactionType.EXPENSE, custom) + Categories.of(TransactionType.INCOME, custom) +
                    transactions.map { it.category }.filter { it.isNotEmpty() }
                ).distinct(),
            accounts = accounts
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun setQuery(query: String) = change { it.copy(query = query) }

    fun setType(type: TransactionType?) = change { it.copy(type = type) }

    fun setCategories(categories: Set<String>) = change { it.copy(categories = categories) }

    fun setTimeFrame(timeFrame: TimeFrame) =
        change { it.copy(timeFrame = timeFrame, customDates = null) }

    fun setCustomDates(dates: DateRange) =
        change { it.copy(timeFrame = TimeFrame.ALL_TIME, customDates = dates) }

    /**
     * Blank means no limit. Returns false, and changes nothing, if either isn't a number or the
     * minimum is above the maximum.
     */
    fun setAmounts(minText: String, maxText: String): Boolean {
        val min = minText.toDoubleOrNull()
        val max = maxText.toDoubleOrNull()
        if (min == null && minText.isNotBlank() || max == null && maxText.isNotBlank()) return false
        if (min != null && max != null && min > max) return false
        change { it.copy(minAmount = min, maxAmount = max) }
        return true
    }

    fun clearFilters() = change { TransactionFilter() }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch { transactionRepository.delete(id) }
    }

    private fun change(edit: (TransactionFilter) -> TransactionFilter) {
        savedState[KEY_FILTER] = edit(filter.value)
    }

    companion object {
        private const val KEY_FILTER = "filter"

        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                SearchViewModel(
                    app.transactionRepository,
                    app.settingsRepository,
                    app.database.accountDao(),
                    app.database.categoryDao(),
                    createSavedStateHandle(),
                    categoryName = { app.localized().categoryLabel(it) }
                )
            }
        }
    }
}
