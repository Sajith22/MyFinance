package com.sajith.myfinance.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction as RoomTransaction
import androidx.room.Upsert
import com.sajith.myfinance.models.CategoryBudget
import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.TransactionType
import kotlinx.coroutines.flow.Flow

/** The user's own categories, and the monthly budgets of all categories. */
@Dao
interface CategoryDao {

    @Query("SELECT * FROM custom_categories ORDER BY name COLLATE NOCASE ASC")
    fun observeCustom(): Flow<List<CustomCategory>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addCustom(category: CustomCategory)

    @Query("DELETE FROM custom_categories WHERE name = :name AND type = :type")
    suspend fun deleteCustomRow(name: String, type: TransactionType)

    @Query("UPDATE transactions SET category = :newName WHERE category = :oldName AND type = :type")
    suspend fun renameInTransactions(oldName: String, newName: String, type: TransactionType)

    @Query("UPDATE recurring_transactions SET category = :newName WHERE category = :oldName AND type = :type")
    suspend fun renameInRecurring(oldName: String, newName: String, type: TransactionType)

    @Query("UPDATE OR REPLACE category_budgets SET category = :newName WHERE category = :oldName")
    suspend fun renameInBudgets(oldName: String, newName: String)

    /** Renames the category everywhere it's used. */
    @RoomTransaction
    suspend fun renameCustom(category: CustomCategory, newName: String) {
        deleteCustomRow(category.name, category.type)
        addCustom(category.copy(name = newName))
        renameInTransactions(category.name, newName, category.type)
        renameInRecurring(category.name, newName, category.type)
        if (category.type == TransactionType.EXPENSE) renameInBudgets(category.name, newName)
    }

    /** Removes the category from the lists. Transactions that use it keep it. */
    @RoomTransaction
    suspend fun deleteCustom(category: CustomCategory) {
        deleteCustomRow(category.name, category.type)
        if (category.type == TransactionType.EXPENSE) deleteBudget(category.name)
    }

    @Query("SELECT * FROM category_budgets")
    fun observeBudgets(): Flow<List<CategoryBudget>>

    @Upsert
    suspend fun setBudget(budget: CategoryBudget)

    @Query("DELETE FROM category_budgets WHERE category = :category")
    suspend fun deleteBudget(category: String)
}
