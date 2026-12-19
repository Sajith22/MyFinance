package com.sajith.myfinance.ui

import android.database.SQLException
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.R
import com.sajith.myfinance.data.CategoryDao
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.SplitDao
import com.sajith.myfinance.domain.Categories
import com.sajith.myfinance.domain.Repayment
import com.sajith.myfinance.domain.SplitCalculator
import com.sajith.myfinance.domain.parseAmount
import com.sajith.myfinance.models.ExpenseShare
import com.sajith.myfinance.models.Person
import com.sajith.myfinance.models.SharedExpense
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SplitUiState(
    /** Everyone except the user. */
    val people: List<Person>,
    /** Newest first. */
    val expenses: List<SharedExpense>,
    /** Who shares each expense, by its id. */
    val shares: Map<Long, List<ExpenseShare>>,
    /** Above zero is owed money, below zero owes it. People who are even are left out. */
    val balances: Map<Long, Double>,
    val repayments: List<Repayment>,
    val currency: String,
    val expenseCategories: List<String>
)

/** Used by the Split screen and its "add a shared expense" screen. */
class SplitViewModel(
    private val splitDao: SplitDao,
    settingsRepository: SettingsRepository,
    categoryDao: CategoryDao,
    private val now: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    val uiState: StateFlow<SplitUiState?> = combine(
        splitDao.observePeople(),
        splitDao.observeExpenses(),
        splitDao.observeShares(),
        settingsRepository.settings,
        categoryDao.observeCustom()
    ) { people, expenses, shares, settings, custom ->
        val balances = SplitCalculator.balances(expenses, shares)
        SplitUiState(
            people = people,
            expenses = expenses,
            shares = shares.groupBy { it.expenseId },
            balances = balances,
            repayments = SplitCalculator.repayments(balances),
            currency = settings.currency,
            expenseCategories = Categories.of(TransactionType.EXPENSE, custom)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    /** Adds someone, or renames [existing]. Returns false if the name is blank or already used. */
    fun savePerson(existing: Person?, newName: String): Boolean {
        val name = newName.trim()
        val others = uiState.value?.people.orEmpty().filter { it.id != existing?.id }
        if (name.isEmpty() || others.any { it.name.equals(name, ignoreCase = true) }) return false
        viewModelScope.launch { splitDao.savePerson(existing?.copy(name = name) ?: Person(name = name)) }
        return true
    }

    /** Only someone without any expenses can go: the others' balances depend on theirs. */
    fun deletePerson(person: Person) {
        viewModelScope.launch {
            if (splitDao.countUses(person.id) > 0) {
                _messages.send(UiMessage(R.string.person_in_use))
            } else {
                splitDao.deletePerson(person.id)
            }
        }
    }

    /**
     * Saves a shared expense. Returns the problem to show, or null once it's being saved.
     *
     * @param customShares what each person owes, as typed; null splits the amount evenly
     * @param ownCategory adds the user's own share to their expenses in this category, if not null
     */
    @StringRes
    fun addExpense(
        title: String,
        amountText: String,
        paidBy: Long,
        sharedBy: List<Long>,
        customShares: Map<Long, String>?,
        ownCategory: String?
    ): Int? {
        if (title.isBlank()) return R.string.enter_title
        val amount = parseAmount(amountText) ?: return R.string.amount_above_zero
        if (sharedBy.isEmpty()) return R.string.split_choose_people
        val shares = if (customShares == null) {
            SplitCalculator.equalShares(amount, sharedBy)
        } else {
            sharedBy.associateWith { person ->
                val text = customShares[person].orEmpty()
                if (text.isBlank()) 0.0 else parseAmount(text) ?: return R.string.split_shares_dont_add_up
            }
        }
        if (!SplitCalculator.addsUpTo(amount, shares.values)) return R.string.split_shares_dont_add_up

        val expense = SharedExpense(title = title.trim(), amount = amount, date = now(), paidBy = paidBy)
        val ownShare = shares[Person.ME]
            ?.takeIf { it > 0 && ownCategory != null }
            ?.let {
                Transaction(
                    title = expense.title,
                    amount = it,
                    category = ownCategory!!,
                    date = expense.date,
                    type = TransactionType.EXPENSE
                )
            }
        save(expense, shares.filterValues { it > 0 }, ownShare)
        return null
    }

    /** Records that the money in [repayment] was handed over. */
    fun settle(repayment: Repayment) = save(
        SharedExpense(
            title = "",
            amount = repayment.amount,
            date = now(),
            paidBy = repayment.from,
            isSettlement = true
        ),
        mapOf(repayment.to to repayment.amount),
        ownShare = null
    )

    private fun save(expense: SharedExpense, shares: Map<Long, Double>, ownShare: Transaction?) {
        viewModelScope.launch {
            try {
                splitDao.add(
                    expense,
                    shares.map { (person, amount) -> ExpenseShare(expense.id, person, amount) },
                    ownShare
                )
            } catch (e: SQLException) {
                _messages.send(UiMessage(R.string.save_failed))
            }
        }
    }

    fun deleteExpense(expense: SharedExpense) {
        viewModelScope.launch { splitDao.delete(expense) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                SplitViewModel(app.database.splitDao(), app.settingsRepository, app.database.categoryDao())
            }
        }
    }
}
