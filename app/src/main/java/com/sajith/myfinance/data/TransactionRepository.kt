package com.sajith.myfinance.data

import android.util.Log
import com.sajith.myfinance.models.Transaction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/**
 * The single place the app reads and changes transactions.
 *
 * Every call first waits for the one-time JSON-to-Room migration to finish, so no screen
 * can see an empty list, or write to the database, while old data is still being moved.
 */
class TransactionRepository(
    private val dao: TransactionDao,
    migration: LegacyJsonMigration,
    scope: CoroutineScope,
    /** Runs the migration off the main thread; tests pass their own. */
    private val workDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private val migrationDone = scope.async(workDispatcher) {
        try {
            migration.runIfNeeded()
        } catch (e: Exception) {
            Log.e(TAG, "Migration from JSON failed; it will be retried on next launch", e)
        }
    }

    /** All transactions, in the order they were added. Emits a new list whenever any transaction changes. */
    fun observeAll(): Flow<List<Transaction>> = flow {
        migrationDone.await()
        emitAll(dao.observeAll())
    }

    suspend fun getById(id: Long): Transaction? {
        migrationDone.await()
        return dao.getById(id)
    }

    suspend fun add(transaction: Transaction) {
        migrationDone.await()
        dao.insert(transaction)
    }

    suspend fun update(transaction: Transaction) {
        migrationDone.await()
        dao.update(transaction)
    }

    suspend fun delete(id: Long) {
        migrationDone.await()
        dao.deleteById(id)
    }

    /** Puts back a transaction that was just deleted. */
    suspend fun restore(transaction: Transaction) = dao.insertAll(listOf(transaction))

    /** Waits until data from v1.1.0 and earlier is in the database. */
    suspend fun awaitMigration() = migrationDone.await()

    private companion object {
        const val TAG = "TransactionRepository"
    }
}
