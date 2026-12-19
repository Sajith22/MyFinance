package com.sajith.myfinance.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction as RoomTransaction
import androidx.room.Upsert
import com.sajith.myfinance.models.ExpenseShare
import com.sajith.myfinance.models.Person
import com.sajith.myfinance.models.SharedExpense
import com.sajith.myfinance.models.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SplitDao {

    @Query("SELECT * FROM people ORDER BY id ASC")
    fun observePeople(): Flow<List<Person>>

    @Upsert
    suspend fun savePerson(person: Person)

    /** How many shared expenses the person paid for or has a share in. */
    @Query(
        "SELECT (SELECT COUNT(*) FROM shared_expenses WHERE paidBy = :id) + " +
            "(SELECT COUNT(*) FROM expense_shares WHERE personId = :id)"
    )
    suspend fun countUses(id: Long): Int

    @Query("DELETE FROM people WHERE id = :id")
    suspend fun deletePerson(id: Long)

    @Query("SELECT * FROM shared_expenses ORDER BY date DESC, id DESC")
    fun observeExpenses(): Flow<List<SharedExpense>>

    @Query("SELECT * FROM expense_shares")
    fun observeShares(): Flow<List<ExpenseShare>>

    @Insert
    suspend fun insertExpense(expense: SharedExpense)

    @Insert
    suspend fun insertShares(shares: List<ExpenseShare>)

    @Insert
    suspend fun insertTransaction(transaction: Transaction)

    /** @param ownShare the user's share as an expense of their own, if they want it counted */
    @RoomTransaction
    suspend fun add(expense: SharedExpense, shares: List<ExpenseShare>, ownShare: Transaction? = null) {
        if (ownShare != null) insertTransaction(ownShare)
        insertExpense(expense.copy(transactionId = ownShare?.id))
        insertShares(shares)
    }

    @Query("DELETE FROM shared_expenses WHERE id = :id")
    suspend fun deleteExpenseRow(id: Long)

    @Query("DELETE FROM expense_shares WHERE expenseId = :id")
    suspend fun deleteShares(id: Long)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: Long)

    @RoomTransaction
    suspend fun delete(expense: SharedExpense) {
        deleteExpenseRow(expense.id)
        deleteShares(expense.id)
        expense.transactionId?.let { deleteTransaction(it) }
    }
}
