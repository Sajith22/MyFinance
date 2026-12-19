package com.sajith.myfinance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.R
import com.sajith.myfinance.data.AccountDao
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.domain.FinanceCalculator
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.AccountType
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountsUiState(val accounts: List<AccountBalance>, val currency: String) {
    val total get() = accounts.sumOf { it.balance }
}

class AccountsViewModel(
    transactionRepository: TransactionRepository,
    settingsRepository: SettingsRepository,
    private val accountDao: AccountDao
) : ViewModel() {

    val uiState: StateFlow<AccountsUiState?> = combine(
        transactionRepository.observeAll(), settingsRepository.settings, accountDao.observeAll()
    ) { transactions, settings, accounts ->
        val balances = FinanceCalculator.accountBalances(accounts, transactions)
        AccountsUiState(accounts.map { AccountBalance(it, balances.getValue(it.id)) }, settings.currency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    /**
     * Adds an account, or changes [existing]. A blank opening balance is zero; it can be negative
     * (a card with money owed). Returns false, and saves nothing, if something isn't valid.
     */
    fun save(existing: Account?, name: String, type: AccountType, openingText: String): Boolean {
        val opening = if (openingText.isBlank()) 0.0 else openingText.toDoubleOrNull()?.takeIf { it.isFinite() }
        if (name.isBlank() || opening == null) return false
        val account = existing?.copy(name = name.trim(), type = type, openingBalance = opening)
            ?: Account(name = name.trim(), type = type, openingBalance = opening)
        viewModelScope.launch { accountDao.save(account) }
        return true
    }

    /** Only an unused account can go: its transactions would be left without one. */
    fun delete(account: Account) {
        viewModelScope.launch {
            if (account.id == Account.DEFAULT_ID || accountDao.countUses(account.id) > 0) {
                _messages.send(UiMessage(R.string.account_in_use))
            } else {
                accountDao.deleteById(account.id)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                AccountsViewModel(app.transactionRepository, app.settingsRepository, app.database.accountDao())
            }
        }
    }
}
