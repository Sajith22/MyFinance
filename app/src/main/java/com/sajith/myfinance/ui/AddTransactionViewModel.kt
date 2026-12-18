package com.sajith.myfinance.ui

import android.database.SQLException
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.domain.TransactionFormValidator
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class AddTransactionViewModel(
    private val repository: TransactionRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    sealed interface Event {
        /** Put this transaction's values into the form (sent once, when editing starts). */
        data class FillForm(val transaction: Transaction) : Event
        /** Show [text]; close the screen too if [close] is true. */
        data class Message(val text: String, val close: Boolean = false) : Event
    }

    private val transactionId: Long? =
        savedState.get<Long>(EXTRA_TRANSACTION_ID)?.takeIf { it != NO_ID }

    val isEditing: Boolean = transactionId != null

    /** The transaction being edited, once loaded. */
    private var editing: Transaction? = null

    /** The chosen date. Kept in saved state, so it survives rotation and the app being closed by Android. */
    val selectedDate: StateFlow<Long> =
        savedState.getStateFlow(KEY_SELECTED_DATE, System.currentTimeMillis())

    // True while loading or saving: Save stays disabled so a tap can't save the wrong thing or save twice
    private val _isBusy = MutableStateFlow(isEditing)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events: Flow<Event> = _events.receiveAsFlow()

    init {
        if (transactionId != null) loadForEditing(transactionId)
    }

    private fun loadForEditing(id: Long) = viewModelScope.launch {
        val transaction = repository.getById(id)
        if (transaction == null) {
            _events.send(Event.Message("Transaction not found", close = true))
            return@launch
        }
        editing = transaction
        // Fill the form only the first time. Later (after rotation, or after Android
        // restores the app), the form already holds what the user typed.
        if (savedState.get<Boolean>(KEY_FORM_FILLED) != true) {
            savedState[KEY_FORM_FILLED] = true
            savedState[KEY_SELECTED_DATE] = transaction.date
            _events.send(Event.FillForm(transaction))
        }
        _isBusy.value = false
    }

    fun setDate(millis: Long) {
        savedState[KEY_SELECTED_DATE] = millis
    }

    fun save(title: String, amountText: String, category: String, isIncome: Boolean) {
        if (_isBusy.value) return

        val input = when (val result = TransactionFormValidator.validate(title, amountText, category)) {
            is TransactionFormValidator.Result.Invalid -> {
                _events.trySend(Event.Message(result.message))
                return
            }
            is TransactionFormValidator.Result.Valid -> result
        }
        val type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE
        val existing = editing

        _isBusy.value = true
        viewModelScope.launch {
            try {
                if (existing != null) {
                    repository.update(
                        existing.copy(
                            title = input.title,
                            amount = input.amount,
                            category = input.category,
                            date = selectedDate.value,
                            type = type
                        )
                    )
                    _events.send(Event.Message("Transaction updated", close = true))
                } else {
                    repository.add(
                        Transaction(
                            title = input.title,
                            amount = input.amount,
                            category = input.category,
                            date = selectedDate.value,
                            type = type
                        )
                    )
                    _events.send(Event.Message("Transaction added", close = true))
                }
            } catch (e: SQLException) {
                _events.send(Event.Message("Couldn't save the transaction"))
                _isBusy.value = false
            }
        }
    }

    companion object {
        /** Intent extra: the id of the transaction to edit. Leave it out to add a new one. */
        const val EXTRA_TRANSACTION_ID = "TRANSACTION_ID"
        private const val NO_ID = -1L
        private const val KEY_SELECTED_DATE = "selected_date"
        private const val KEY_FORM_FILLED = "form_filled"

        val Factory = viewModelFactory {
            initializer {
                AddTransactionViewModel(myFinanceApp().transactionRepository, createSavedStateHandle())
            }
        }
    }
}
