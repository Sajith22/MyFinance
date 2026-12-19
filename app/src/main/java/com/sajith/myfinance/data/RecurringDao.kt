package com.sajith.myfinance.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction as RoomTransaction
import androidx.room.Upsert
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.models.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringDao {

    @Query("SELECT * FROM recurring_transactions ORDER BY id ASC")
    fun observeAll(): Flow<List<RecurringTransaction>>

    @Query("SELECT * FROM recurring_transactions ORDER BY id ASC")
    suspend fun getAll(): List<RecurringTransaction>

    @Upsert
    suspend fun save(rule: RecurringTransaction)

    @Query("DELETE FROM recurring_transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactions(transactions: List<Transaction>)

    @Query("UPDATE recurring_transactions SET occurrencesDone = MAX(occurrencesDone, :done) WHERE id = :id")
    suspend fun markDone(id: Long, done: Int)

    /** Adds the transactions and moves the rule on together, so none is added twice or missed. */
    @RoomTransaction
    suspend fun addOccurrences(id: Long, transactions: List<Transaction>, done: Int) {
        insertTransactions(transactions)
        markDone(id, done)
    }
}
