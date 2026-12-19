package com.sajith.myfinance.data

import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BackupRepository(
    private val dao: BackupDao,
    private val transactions: TransactionRepository,
    private val settings: SettingsRepository,
    /** Runs JSON work off the main thread; tests pass their own. */
    private val workDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    enum class ImportMode {
        /** Add what's new in the backup and keep everything on the phone. */
        MERGE,
        /** Delete everything on the phone first. */
        REPLACE
    }

    data class ImportResult(val added: Int, val alreadyThere: Int)

    suspend fun exportJson(): String {
        transactions.awaitMigration()
        val data = dao.readAll()
        return withContext(workDispatcher) { BackupJson.toJson(data, settings.settings.value) }
    }

    /**
     * Brings in the backup [json]. Returns null, and changes nothing, if the file isn't a valid
     * backup or contains any unreadable entry.
     */
    suspend fun importJson(json: String, mode: ImportMode): ImportResult? {
        transactions.awaitMigration()
        return try {
            val backup = withContext(workDispatcher) { BackupJson.parse(json) }
            if (backup.skipped > 0) {
                Log.w(TAG, "Import rejected: ${backup.skipped} unreadable entries")
                return null
            }
            val added = when {
                mode == ImportMode.MERGE -> dao.merge(backup.data)
                // Old backups hold only transactions, so only those are replaced
                backup.isOldFormat -> dao.replaceTransactions(backup.data.transactions)
                else -> dao.replaceAll(backup.data).also { restoreSettings(backup) }
            }
            ImportResult(added, backup.data.transactions.size - added)
        } catch (e: Exception) {
            Log.e(TAG, "Error importing a backup", e)
            null
        }
    }

    private fun restoreSettings(backup: Backup) = settings.change {
        it.copy(
            currency = backup.currency?.takeIf { code -> code in AppSettings.SUPPORTED_CURRENCIES } ?: it.currency,
            monthlyBudget = backup.monthlyBudget ?: it.monthlyBudget
        )
    }

    private companion object {
        const val TAG = "BackupRepository"
    }
}
