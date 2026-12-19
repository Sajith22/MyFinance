package com.sajith.myfinance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.CategoryDao
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.data.change
import com.sajith.myfinance.domain.BudgetStatus
import com.sajith.myfinance.domain.Categories
import com.sajith.myfinance.domain.FinanceCalculator
import com.sajith.myfinance.domain.parseAmount
import com.sajith.myfinance.models.CategoryBudget
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class BudgetUiState(
    val currency: String,
    val spentThisMonth: Double,
    /** Null when no monthly budget is set. */
    val monthly: BudgetStatus?,
    /** Categories that have a budget, the fullest first. */
    val byCategory: Map<String, BudgetStatus>,
    /** Expense categories without a budget yet. */
    val otherCategories: List<String>
)

class BudgetViewModel(
    transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val categoryDao: CategoryDao,
    private val now: () -> Calendar = { Calendar.getInstance() }
) : ViewModel() {

    /** Null until the first data arrives from the database. */
    val uiState: StateFlow<BudgetUiState?> = combine(
        transactionRepository.observeAll(),
        settingsRepository.settings,
        categoryDao.observeBudgets(),
        categoryDao.observeCustom()
    ) { transactions, settings, budgets, custom ->
        val spent = FinanceCalculator.expensesInMonth(transactions, now())
        val byCategory = FinanceCalculator.categoryBudgets(
            transactions, budgets.associate { it.category to it.amount }, now()
        )
        BudgetUiState(
            currency = settings.currency,
            spentThisMonth = spent,
            monthly = FinanceCalculator.budgetStatus(spent, settings.monthlyBudget),
            byCategory = byCategory,
            otherCategories = Categories.of(TransactionType.EXPENSE, custom) - byCategory.keys
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Blank removes the budget. Returns false, and changes nothing, if it isn't an amount. */
    fun setMonthlyBudget(text: String): Boolean {
        val amount = if (text.isBlank()) 0.0 else parseAmount(text) ?: return false
        settingsRepository.change { it.copy(monthlyBudget = amount) }
        return true
    }

    /** Blank removes the budget. Returns false, and changes nothing, if it isn't an amount. */
    fun setCategoryBudget(category: String, text: String): Boolean {
        val amount = if (text.isBlank()) null else parseAmount(text) ?: return false
        viewModelScope.launch {
            if (amount == null) categoryDao.deleteBudget(category)
            else categoryDao.setBudget(CategoryBudget(category, amount))
        }
        return true
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                BudgetViewModel(app.transactionRepository, app.settingsRepository, app.database.categoryDao())
            }
        }
    }
}
