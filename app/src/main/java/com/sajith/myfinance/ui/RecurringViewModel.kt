package com.sajith.myfinance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.RecurringRepository
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.domain.parseAmount
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecurringUiState(val rules: List<RecurringTransaction>, val currency: String)

class RecurringViewModel(
    private val repository: RecurringRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState: StateFlow<RecurringUiState?> =
        combine(repository.observeAll(), settingsRepository.settings) { rules, settings ->
            RecurringUiState(rules, settings.currency)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Changes future transactions only. Returns false, and changes nothing, if something isn't valid. */
    fun edit(rule: RecurringTransaction, title: String, amountText: String): Boolean {
        val amount = parseAmount(amountText) ?: return false
        if (title.isBlank()) return false
        viewModelScope.launch { repository.update(rule.copy(title = title.trim(), amount = amount)) }
        return true
    }

    fun setPaused(rule: RecurringTransaction, paused: Boolean) {
        viewModelScope.launch { repository.setPaused(rule, paused) }
    }

    fun delete(rule: RecurringTransaction) {
        viewModelScope.launch { repository.delete(rule.id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                RecurringViewModel(app.recurringRepository, app.settingsRepository)
            }
        }
    }
}
