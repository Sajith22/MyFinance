package com.sajith.myfinance.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Backup export and import. Runs in the ViewModel, so rotating the screen doesn't stop it. */
class SettingsViewModel(
    private val repository: TransactionRepository,
    private val contentResolver: ContentResolver
) : ViewModel() {

    private val _messages = Channel<String>(Channel.BUFFERED)

    /** Short results to show the user. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun exportTo(uri: Uri) {
        viewModelScope.launch {
            val message = try {
                val json = repository.exportJson()
                val written = withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } != null
                }
                if (written) "Data exported successfully" else "Failed to export data"
            } catch (e: Exception) {
                "Error exporting data: ${e.message}"
            }
            _messages.send(message)
        }
    }

    /** Replaces all transactions with the backup at [uri]. Nothing changes if it fails. */
    fun importFrom(uri: Uri) {
        viewModelScope.launch {
            val message = try {
                val json = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
                }
                val success = json != null && repository.importJson(json)
                if (success) "Data imported successfully" else "Failed to import data"
            } catch (e: Exception) {
                "Error importing data: ${e.message}"
            }
            _messages.send(message)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                SettingsViewModel(app.transactionRepository, app.contentResolver)
            }
        }
    }
}
