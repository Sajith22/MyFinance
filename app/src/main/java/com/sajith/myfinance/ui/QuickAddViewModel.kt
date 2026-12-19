package com.sajith.myfinance.ui

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.domain.Categories
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Saves an expense from just an amount and a category, dated now.
 *
 * Belongs to Home rather than to the quick-add sheet, so a save still finishes, and can
 * still be undone, after the sheet has closed.
 */
class QuickAddViewModel(
    private val repository: TransactionRepository,
    private val now: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    sealed interface Event {
        data class Added(val transaction: Transaction) : Event
        data object Failed : Event
    }

    /** Expense categories, the most used first. Null until the first data arrives. */
    val categories: StateFlow<List<String>?> = repository.observeAll()
        .map { Categories.expenseByMostUsed(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events: Flow<Event> = _events.receiveAsFlow()

    /**
     * Saves the expense, using the category as its title. Returns false, and saves nothing,
     * if [amountText] isn't a number above zero.
     */
    fun save(amountText: String, category: String): Boolean {
        val amount = amountText.toDoubleOrNull()?.takeIf { it > 0 && it.isFinite() } ?: return false
        val time = now()
        val transaction = Transaction(
            id = time,
            title = category,
            amount = amount,
            category = category,
            date = time,
            type = TransactionType.EXPENSE
        )
        viewModelScope.launch {
            val event = try {
                repository.add(transaction)
                Event.Added(transaction)
            } catch (e: SQLException) {
                Event.Failed
            }
            _events.send(event)
        }
        return true
    }

    /** Removes an expense that was just added. */
    fun undo(transaction: Transaction) {
        viewModelScope.launch { repository.delete(transaction.id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { QuickAddViewModel(myFinanceApp().transactionRepository) }
        }
    }
}
