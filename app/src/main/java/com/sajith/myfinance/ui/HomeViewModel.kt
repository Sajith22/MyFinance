package com.sajith.myfinance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.AccountDao
import com.sajith.myfinance.data.CategoryDao
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.domain.BudgetAlert
import com.sajith.myfinance.domain.BudgetStatus
import com.sajith.myfinance.domain.FinanceCalculator
import com.sajith.myfinance.domain.newestFirst
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class AccountBalance(val account: Account, val balance: Double)

data class HomeUiState(
    /** Newest first. */
    val transactions: List<Transaction>,
    val currency: String,
    /** In all accounts together. */
    val balance: Double,
    val accounts: List<AccountBalance>,
    /** Null when no monthly budget is set. */
    val budget: BudgetStatus?,
    /** Budgets that are nearly or fully used. The whole monthly budget has a null category. */
    val alerts: Map<String?, BudgetAlert>
)

/** [category] is null for the whole monthly budget. */
data class BudgetNotice(val category: String?, val alert: BudgetAlert)

class HomeViewModel(
    private val transactionRepository: TransactionRepository,
    settingsRepository: SettingsRepository,
    accountDao: AccountDao,
    categoryDao: CategoryDao,
    private val now: () -> Calendar = { Calendar.getInstance() }
) : ViewModel() {

    // Changing this makes the state recalculate, e.g. so "this month" moves on after midnight
    private val refreshTick = MutableStateFlow(0)

    /** Null until the first data arrives from the database. */
    val uiState: StateFlow<HomeUiState?> = combine(
        transactionRepository.observeAll(),
        settingsRepository.settings,
        accountDao.observeAll(),
        categoryDao.observeBudgets(),
        refreshTick
    ) { transactions, settings, accounts, categoryBudgets, _ ->
        val balances = FinanceCalculator.accountBalances(accounts, transactions)
        val budget = FinanceCalculator.budgetStatus(
            FinanceCalculator.expensesInMonth(transactions, now()), settings.monthlyBudget
        )
        val byCategory = FinanceCalculator.categoryBudgets(
            transactions, categoryBudgets.associate { it.category to it.amount }, now()
        )
        HomeUiState(
            transactions = transactions.sortedWith(newestFirst),
            currency = settings.currency,
            balance = balances.values.sum(),
            accounts = accounts.map { AccountBalance(it, balances.getValue(it.id)) },
            budget = budget,
            alerts = buildMap {
                budget?.alert?.let { put(null, it) }
                byCategory.forEach { (category, status) -> status.alert?.let { put(category, it) } }
            }
        )
        // Eagerly: budget alerts must be noticed even while Home is behind another screen
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _budgetNotices = Channel<BudgetNotice>(Channel.BUFFERED)

    /**
     * Sends a notice once when spending first reaches 90% or 100% of a budget. It isn't
     * repeated while spending stays at that level, only after it drops below and rises again.
     */
    val budgetNotices: Flow<BudgetNotice> = _budgetNotices.receiveAsFlow()

    init {
        viewModelScope.launch {
            var previous = emptyMap<String?, BudgetAlert>()
            uiState.filterNotNull().collect { state ->
                state.alerts
                    .filter { (category, alert) -> previous[category] != alert }
                    .forEach { (category, alert) -> _budgetNotices.send(BudgetNotice(category, alert)) }
                previous = state.alerts
            }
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
                HomeViewModel(
                    app.transactionRepository,
                    app.settingsRepository,
                    app.database.accountDao(),
                    app.database.categoryDao()
                )
            }
        }
    }
}
