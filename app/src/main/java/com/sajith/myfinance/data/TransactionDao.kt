package com.sajith.myfinance.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction as RoomTransaction
import androidx.room.Update
import com.sajith.myfinance.models.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    /** All transactions, oldest first (the order the app has always shown). Emits again on every change. */
    @Query("SELECT * FROM transactions ORDER BY id ASC")
    fun observeAll(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions ORDER BY id ASC")
    suspend fun getAll(): List<Transaction>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): Transaction?

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: Transaction)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<Transaction>)

    @Update
    suspend fun update(transaction: Transaction)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    /** Swaps all data for [transactions] in one step: if anything fails, nothing changes. */
    @RoomTransaction
    suspend fun replaceAll(transactions: List<Transaction>) {
        deleteAll()
        insertAll(transactions)
    }
}
