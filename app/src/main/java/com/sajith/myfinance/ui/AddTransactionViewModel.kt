package com.sajith.myfinance.ui

import android.database.SQLException
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.R
import com.sajith.myfinance.data.AccountDao
import com.sajith.myfinance.data.CategoryDao
import com.sajith.myfinance.data.RecurringRepository
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.domain.TransactionFormValidator
import com.sajith.myfinance.domain.TransactionFormValidator.Problem
import com.sajith.myfinance.domain.parseAmount
import com.sajith.myfinance.domain.plainAmount
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.Frequency
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable

/** What's on the Add/Edit Transaction screen. */
data class TransactionForm(
    val type: TransactionType = TransactionType.EXPENSE,
    val title: String = "",
    val amount: String = "",
    val category: String = "",
    val accountId: Long = Account.DEFAULT_ID,
    val toAccountId: Long? = null,
    val date: Long = System.currentTimeMillis(),
    /** Null for a one-off transaction. Only offered for new ones. */
    val repeat: Frequency? = null
) : Serializable

data class FormChoices(
    val accounts: List<Account> = emptyList(),
    val customCategories: List<CustomCategory> = emptyList()
)

class AddTransactionViewModel(
    private val repository: TransactionRepository,
    private val recurring: RecurringRepository,
    accountDao: AccountDao,
    categoryDao: CategoryDao,
    private val savedState: SavedStateHandle
) : ViewModel() {

    sealed interface Event {
        /** Show [message]; close the screen too if [close] is true. */
        data class Message(val message: UiMessage, val close: Boolean = false) : Event
        /** The transaction was deleted: close the screen and offer to undo it. */
        data class Deleted(val transaction: Transaction) : Event
    }

    private val transactionId: Long? =
        savedState.get<Long>(ARG_TRANSACTION_ID)?.takeIf { it != NO_ID }

    val isEditing: Boolean = transactionId != null

    /** The transaction being edited, once loaded. */
    private var editing: Transaction? = null

    /** Kept in saved state, so it survives rotation and the app being closed by Android. */
    val form: StateFlow<TransactionForm> = savedState.getStateFlow(KEY_FORM, startingForm())

    val choices: StateFlow<FormChoices> =
        combine(accountDao.observeAll(), categoryDao.observeCustom(), ::FormChoices)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FormChoices())

    // True while loading or saving: Save stays disabled so a tap can't save the wrong thing or save twice
    private val _isBusy = MutableStateFlow(isEditing)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events: Flow<Event> = _events.receiveAsFlow()

    init {
        // Saved straight away, so the date doesn't change if Android restores the screen later
        savedState[KEY_FORM] = form.value
        if (transactionId != null) loadForEditing(transactionId)
    }

    /** Filled in from what the screen was opened with, such as a message from the bank. */
    private fun startingForm() = TransactionForm(
        type = TransactionType.entries.find { it.name == savedState.get<String>(ARG_TYPE) }
            ?: TransactionType.EXPENSE,
        title = savedState.get<String>(ARG_TITLE).orEmpty(),
        amount = savedState.get<String>(ARG_AMOUNT).orEmpty()
    )

    private fun loadForEditing(id: Long) = viewModelScope.launch {
        val transaction = repository.getById(id)
        if (transaction == null) {
            _events.send(Event.Message(UiMessage(R.string.transaction_not_found), close = true))
            return@launch
        }
        editing = transaction
        // Fill the form only the first time. Later (after Android restores the app),
        // it already holds what the user typed.
        if (savedState.get<Boolean>(KEY_FORM_FILLED) != true) {
            savedState[KEY_FORM_FILLED] = true
            savedState[KEY_FORM] = TransactionForm(
                type = transaction.type,
                title = transaction.title,
                amount = plainAmount(transaction.amount),
                category = transaction.category,
                accountId = transaction.accountId,
                toAccountId = transaction.toAccountId,
                date = transaction.date
            )
        }
        _isBusy.value = false
    }

    fun edit(change: (TransactionForm) -> TransactionForm) {
        val old = form.value
        val new = change(old)
        // Income and expenses have different categories
        savedState[KEY_FORM] = if (new.type != old.type) new.copy(category = "") else new
    }

    fun save() {
        if (_isBusy.value) return
        val form = form.value
        val problem = with(form) {
            TransactionFormValidator.validate(type, title, amount, category, accountId, toAccountId)
        }
        if (problem != null) {
            _events.trySend(Event.Message(UiMessage(textOf(problem))))
            return
        }

        _isBusy.value = true
        viewModelScope.launch {
            try {
                val message = store(form)
                _events.send(Event.Message(UiMessage(message), close = true))
            } catch (e: SQLException) {
                _events.send(Event.Message(UiMessage(R.string.save_failed)))
                _isBusy.value = false
            }
        }
    }

    /** Saves the checked [form], and gives the message to show. */
    private suspend fun store(form: TransactionForm): Int {
        val isTransfer = form.type == TransactionType.TRANSFER
        val values = Transaction(
            title = form.title.trim(),
            amount = parseAmount(form.amount)!!,
            category = if (isTransfer) "" else form.category,
            date = form.date,
            type = form.type,
            accountId = form.accountId,
            toAccountId = form.toAccountId.takeIf { isTransfer }
        )
        val existing = editing
        return when {
            existing != null -> {
                repository.update(values.copy(id = existing.id))
                R.string.transaction_updated
            }
            form.repeat != null -> {
                recurring.add(
                    RecurringTransaction(
                        title = values.title,
                        amount = values.amount,
                        category = values.category,
                        type = values.type,
                        accountId = values.accountId,
                        toAccountId = values.toAccountId,
                        frequency = form.repeat,
                        startDate = values.date
                    )
                )
                R.string.recurring_added
            }
            else -> {
                repository.add(values)
                R.string.transaction_added
            }
        }
    }

    fun delete() {
        val transaction = editing ?: return
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            repository.delete(transaction.id)
            _events.send(Event.Deleted(transaction))
        }
    }

    private fun textOf(problem: Problem) = when (problem) {
        Problem.NO_TITLE -> R.string.enter_title
        Problem.NO_AMOUNT -> R.string.enter_amount
        Problem.BAD_AMOUNT -> R.string.amount_above_zero
        Problem.NO_CATEGORY -> R.string.select_category
        Problem.NO_TO_ACCOUNT -> R.string.select_to_account
        Problem.SAME_ACCOUNT -> R.string.choose_two_accounts
    }

    companion object {
        /** The id of the transaction to edit. [NO_ID] adds a new one. */
        const val ARG_TRANSACTION_ID = "transactionId"
        const val NO_ID = -1L
        // What a new transaction starts with
        const val ARG_TYPE = "type"
        const val ARG_TITLE = "title"
        const val ARG_AMOUNT = "amount"

        private const val KEY_FORM = "form"
        private const val KEY_FORM_FILLED = "form_filled"

        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                AddTransactionViewModel(
                    app.transactionRepository,
                    app.recurringRepository,
                    app.database.accountDao(),
                    app.database.categoryDao(),
                    createSavedStateHandle()
                )
            }
        }
    }
}
