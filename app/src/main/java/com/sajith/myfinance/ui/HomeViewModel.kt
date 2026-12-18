package com.sajith.myfinance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.domain.BudgetAlert
import com.sajith.myfinance.domain.BudgetStatus
import com.sajith.myfinance.domain.FinanceCalculator
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class HomeUiState(
    val transactions: List<Transaction>,
    val currency: String,
    val balance: Double,
    /** Null when no monthly budget is set. */
    val budget: BudgetStatus?
)

class HomeViewModel(
    private val transactionRepository: TransactionRepository,
    settingsRepository: SettingsRepository,
    private val now: () -> Calendar = { Calendar.getInstance() }
) : ViewModel() {

    // Changing this makes the state recalculate, e.g. so "this month" moves on after midnight
    private val refreshTick = MutableStateFlow(0)

    /** Null until the first data arrives from the database. */
    val uiState: StateFlow<HomeUiState?> = combine(
        transactionRepository.observeAll(),
        settingsRepository.settings,
        refreshTick
    ) { transactions, settings, _ ->
        val spentThisMonth = FinanceCalculator.expensesInMonth(transactions, now())
        HomeUiState(
            transactions = transactions,
            currency = settings.currency,
            balance = FinanceCalculator.balance(transactions),
            budget = FinanceCalculator.budgetStatus(spentThisMonth, settings.monthlyBudget)
        )
        // Eagerly: budget alerts must be noticed even while Home is behind another screen
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _budgetAlerts = Channel<BudgetAlert>(Channel.CONFLATED)

    /**
     * Sends an alert once when spending first reaches 90% or 100% of the budget. It isn't
     * repeated while spending stays at that level, only after it drops below and rises again.
     */
    val budgetAlerts: Flow<BudgetAlert> = _budgetAlerts.receiveAsFlow()

    init {
        viewModelScope.launch {
            uiState.filterNotNull()
                .map { it.budget?.alert }
                .distinctUntilChanged()
                .collect { alert -> if (alert != null) _budgetAlerts.send(alert) }
        }
    }

    /** Recalculates with the current date. Call when the screen becomes visible. */
    fun refresh() {
        refreshTick.value++
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch { transactionRepository.delete(id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                HomeViewModel(app.transactionRepository, app.settingsRepository)
            }
        }
    }
}
