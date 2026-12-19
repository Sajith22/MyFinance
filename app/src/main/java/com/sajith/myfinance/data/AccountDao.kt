package com.sajith.myfinance.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.sajith.myfinance.models.Account
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {

    /** Cash first, then in the order they were added. */
    @Query("SELECT * FROM accounts ORDER BY id ASC")
    fun observeAll(): Flow<List<Account>>

    @Upsert
    suspend fun save(account: Account)

    /** How many transactions and recurring transactions use the account. */
    @Query(
        "SELECT (SELECT COUNT(*) FROM transactions WHERE accountId = :id OR toAccountId = :id) + " +
            "(SELECT COUNT(*) FROM recurring_transactions WHERE accountId = :id OR toAccountId = :id)"
    )
    suspend fun countUses(id: Long): Int

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
