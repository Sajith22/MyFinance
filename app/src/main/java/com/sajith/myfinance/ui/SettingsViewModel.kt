package com.sajith.myfinance.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.MyFinanceApp
import com.sajith.myfinance.R
import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.data.BackupRepository
import com.sajith.myfinance.data.BackupRepository.ImportMode
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.change
import com.sajith.myfinance.domain.TimeFrame
import com.sajith.myfinance.export.ReportExporter
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Settings, backups and reports. Runs in the ViewModel, so rotating the screen doesn't stop it. */
class SettingsViewModel(
    private val app: MyFinanceApp,
    private val settingsRepository: SettingsRepository,
    private val backups: BackupRepository,
    private val reports: ReportExporter
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)

    /** Short results to show the user. */
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    fun change(edit: (AppSettings) -> AppSettings) = settingsRepository.change(edit)

    fun exportBackup(uri: Uri) = export { write(uri, backups.exportJson().toByteArray()) }

    fun exportCsv(uri: Uri, timeFrame: TimeFrame) = export { write(uri, reports.csv(timeFrame).toByteArray()) }

    fun exportPdf(uri: Uri, timeFrame: TimeFrame) = export { write(uri, reports.pdf(timeFrame)) }

    private fun export(work: suspend () -> Unit) {
        viewModelScope.launch {
            val message = try {
                work()
                R.string.export_done
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                R.string.export_failed
            }
            _messages.send(UiMessage(message))
        }
    }

    private suspend fun write(uri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        // "t": replaces an existing longer file completely instead of leaving its end behind
        val stream = app.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Can't open $uri")
        stream.use { it.write(bytes) }
    }

    /** Brings in the backup at [uri]. Nothing changes if it fails. */
    fun importFrom(uri: Uri, mode: ImportMode) {
        viewModelScope.launch {
            val result = try {
                val json = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
                }
                json?.let { backups.importJson(it, mode) }
            } catch (e: IOException) {
                null
            } catch (e: SecurityException) {
                null
            }
            _messages.send(
                when {
                    result == null -> UiMessage(R.string.import_failed)
                    mode == ImportMode.MERGE ->
                        UiMessage(R.string.import_merged, result.added, result.alreadyThere)
                    else -> UiMessage(R.string.import_replaced, result.added)
                }
            )
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                SettingsViewModel(app, app.settingsRepository, app.backupRepository, ReportExporter(app))
            }
        }
    }
}
