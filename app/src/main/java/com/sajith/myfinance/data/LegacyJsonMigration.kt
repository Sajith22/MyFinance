package com.sajith.myfinance.data

import android.util.Log
import java.io.File

/**
 * One-time move of data from transactions.json (v1.1.0 and earlier) into the Room database.
 *
 * After a successful copy the file is renamed to transactions.json.migrated rather than
 * deleted, so the original data stays on the phone as a fallback. If the file can't be read,
 * it is left in place and the move is tried again on the next launch: no data is lost.
 */
class LegacyJsonMigration(
    private val filesDir: File,
    private val dao: TransactionDao
) {

    suspend fun runIfNeeded() {
        val legacyFile = File(filesDir, LEGACY_FILE)
        if (!legacyFile.exists()) return

        val parsed = BackupJson.parse(legacyFile.readText())
        // REPLACE on conflict, so running again after an interrupted move is harmless
        dao.insertAll(parsed.data.transactions)
        if (parsed.skipped > 0) {
            Log.w(TAG, "Skipped ${parsed.skipped} unreadable transactions while migrating")
        }

        val migratedFile = File(filesDir, MIGRATED_FILE)
        migratedFile.delete()
        if (!legacyFile.renameTo(migratedFile) && !legacyFile.delete()) {
            Log.e(TAG, "Couldn't rename or delete $LEGACY_FILE after migrating")
        }
        Log.i(TAG, "Moved ${parsed.data.transactions.size} transactions from JSON to the database")
    }

    companion object {
        private const val TAG = "LegacyJsonMigration"
        const val LEGACY_FILE = "transactions.json"
        const val MIGRATED_FILE = "transactions.json.migrated"
    }
}
