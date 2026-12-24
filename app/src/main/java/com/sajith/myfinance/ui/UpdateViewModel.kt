package com.sajith.myfinance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.R
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.UpdateRepository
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

/** New versions of the app: the card on Home, and the check under More. */
class UpdateViewModel(
    private val updates: UpdateRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val currentVersion: String = updates.currentVersion

    /** A newer version, or null. */
    val available: StateFlow<String?> =
        updates.available.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** The version to tell the user about on Home, or null. */
    val toAnnounce: StateFlow<String?> =
        combine(updates.toAnnounce, settingsRepository.settings) { version, settings ->
            version.takeIf { settings.checkForUpdates }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    /** The user asked for a check. A version that's found shows up in [available]. */
    fun check() {
        if (!_isChecking.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                if (!updates.check()) {
                    _messages.send(UiMessage(R.string.update_check_failed))
                } else if (!updates.isUpdateAvailable()) {
                    _messages.send(UiMessage(R.string.update_none))
                }
            } finally {
                _isChecking.value = false
            }
        }
    }

    fun dismiss() = updates.dismiss()

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                UpdateViewModel(app.updateRepository, app.settingsRepository)
            }
        }
    }
}
