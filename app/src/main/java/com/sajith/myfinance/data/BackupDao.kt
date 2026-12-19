package com.sajith.myfinance.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction as RoomTransaction
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.CategoryBudget
import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.ExpenseShare
import com.sajith.myfinance.models.Goal
import com.sajith.myfinance.models.Person
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.models.SharedExpense
import com.sajith.myfinance.models.Transaction

/** Reads and writes everything at once, for backups. */
@Dao
interface BackupDao {

    @Query("SELECT * FROM transactions")
    suspend fun getTransactions(): List<Transaction>

    @Query("SELECT * FROM accounts")
    suspend fun getAccounts(): List<Account>

    @Query("SELECT * FROM custom_categories")
    suspend fun getCustomCategories(): List<CustomCategory>

    @Query("SELECT * FROM category_budgets")
    suspend fun getCategoryBudgets(): List<CategoryBudget>

    @Query("SELECT * FROM recurring_transactions")
    suspend fun getRecurring(): List<RecurringTransaction>

    @Query("SELECT * FROM goals")
    suspend fun getGoals(): List<Goal>

    @Query("SELECT * FROM people")
    suspend fun getPeople(): List<Person>

    @Query("SELECT * FROM shared_expenses")
    suspend fun getSharedExpenses(): List<SharedExpense>

    @Query("SELECT * FROM expense_shares")
    suspend fun getShares(): List<ExpenseShare>

    // Rows whose id is already in the database are left as they are

    /** Gives -1 for each transaction that was already there. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactions(rows: List<Transaction>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccounts(rows: List<Account>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCustomCategories(rows: List<CustomCategory>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategoryBudgets(rows: List<CategoryBudget>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecurring(rows: List<RecurringTransaction>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGoals(rows: List<Goal>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPeople(rows: List<Person>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSharedExpenses(rows: List<SharedExpense>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertShares(rows: List<ExpenseShare>)

    @Query("DELETE FROM transactions")
    suspend fun deleteTransactions()

    @Query("DELETE FROM accounts")
    suspend fun deleteAccounts()

    @Query("DELETE FROM custom_categories")
    suspend fun deleteCustomCategories()

    @Query("DELETE FROM category_budgets")
    suspend fun deleteCategoryBudgets()

    @Query("DELETE FROM recurring_transactions")
    suspend fun deleteRecurring()

    @Query("DELETE FROM goals")
    suspend fun deleteGoals()

    @Query("DELETE FROM people")
    suspend fun deletePeople()

    @Query("DELETE FROM shared_expenses")
    suspend fun deleteSharedExpenses()

    @Query("DELETE FROM expense_shares")
    suspend fun deleteShares()

    @RoomTransaction
    suspend fun readAll() = BackupData(
        transactions = getTransactions(),
        accounts = getAccounts(),
        customCategories = getCustomCategories(),
        categoryBudgets = getCategoryBudgets(),
        recurring = getRecurring(),
        goals = getGoals(),
        people = getPeople(),
        sharedExpenses = getSharedExpenses(),
        shares = getShares()
    )

    /**
     * Adds what isn't in the database yet and keeps everything that is. Returns how many
     * transactions were new.
     */
    @RoomTransaction
    suspend fun merge(data: BackupData): Int {
        val added = insertTransactions(data.transactions).count { it != -1L }
        insertAccounts(data.accounts)
        insertCustomCategories(data.customCategories)
        insertCategoryBudgets(data.categoryBudgets)
        insertRecurring(data.recurring)
        insertGoals(data.goals)
        insertPeople(data.people)
        insertSharedExpenses(data.sharedExpenses)
        insertShares(data.shares)
        // The Cash account always exists, even if a backup doesn't have it
        insertAccounts(listOf(Account.DEFAULT))
        return added
    }

    /** Swaps all data for [data] in one step: if anything fails, nothing changes. */
    @RoomTransaction
    suspend fun replaceAll(data: BackupData): Int {
        deleteTransactions()
        deleteAccounts()
        deleteCustomCategories()
        deleteCategoryBudgets()
        deleteRecurring()
        deleteGoals()
        deletePeople()
        deleteSharedExpenses()
        deleteShares()
        return merge(data)
    }

    /** Swaps only the transactions, for old backups that hold nothing else. */
    @RoomTransaction
    suspend fun replaceTransactions(transactions: List<Transaction>): Int {
        deleteTransactions()
        return insertTransactions(transactions).count { it != -1L }
    }
}
