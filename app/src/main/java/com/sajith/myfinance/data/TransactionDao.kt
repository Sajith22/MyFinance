package com.sajith.myfinance.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sajith.myfinance.models.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    /** All transactions, in the order they were added. Emits again on every change. */
    @Query("SELECT * FROM transactions ORDER BY id ASC")
    fun observeAll(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions ORDER BY id ASC")
    suspend fun getAll(): List<Transaction>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): Transaction?

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun count(): Int

    /**
     * How many transactions the user added since [time]. Goes by the id, which is the creation
     * time. Ones added by a recurring rule are left out: their ids are far larger.
     */
    @Query("SELECT COUNT(*) FROM transactions WHERE id >= :time AND id < :time + 100000000000")
    suspend fun countCreatedSince(time: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: Transaction)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<Transaction>)

    @Update
    suspend fun update(transaction: Transaction)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)
}
