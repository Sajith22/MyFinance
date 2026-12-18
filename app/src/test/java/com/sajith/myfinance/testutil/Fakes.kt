package com.sajith.myfinance.testutil

import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.data.LegacyJsonMigration
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.TransactionDao
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.Calendar

/** An in-memory stand-in for the Room DAO. */
class FakeTransactionDao(initial: List<Transaction> = emptyList()) : TransactionDao {
    val rows = MutableStateFlow(initial.associateBy { it.id })

    private fun sorted() = rows.value.values.sortedBy { it.id }

    override fun observeAll(): Flow<List<Transaction>> = rows.map { map -> map.values.sortedBy { it.id } }
    override suspend fun getAll() = sorted()
    override suspend fun getById(id: Long) = rows.value[id]
    override suspend fun count() = rows.value.size
    override suspend fun insert(transaction: Transaction) {
        check(transaction.id !in rows.value) { "Duplicate id ${transaction.id}" }
        rows.value = rows.value + (transaction.id to transaction)
    }
    override suspend fun insertAll(transactions: List<Transaction>) {
        rows.value = rows.value + transactions.associateBy { it.id }
    }
    override suspend fun update(transaction: Transaction) {
        if (transaction.id in rows.value) rows.value = rows.value + (transaction.id to transaction)
    }
    override suspend fun deleteById(id: Long) {
        rows.value = rows.value - id
    }
    override suspend fun deleteAll() {
        rows.value = emptyMap()
    }
}

class FakeSettingsRepository(initial: AppSettings = AppSettings("LKR", 0.0)) : SettingsRepository {
    private val state = MutableStateFlow(initial)
    override val settings: StateFlow<AppSettings> = state
    override fun update(newSettings: AppSettings) {
        state.value = newSettings
    }
}

/** A real repository over [dao], with no old JSON file to migrate. */
fun repositoryOver(dao: TransactionDao, scope: CoroutineScope, dispatcher: CoroutineDispatcher) =
    TransactionRepository(
        dao,
        LegacyJsonMigration(File("no-such-folder-for-tests"), dao),
        scope,
        dispatcher
    )

/** A time on the given day, in the default time zone (month is 1–12). */
fun dateOf(year: Int, month: Int, day: Int): Calendar =
    Calendar.getInstance().apply {
        clear()
        set(year, month - 1, day, 12, 0)
    }

fun expense(id: Long, amount: Double, category: String = "Food", date: Calendar = dateOf(2026, 12, 10)) =
    Transaction(id, "Expense $id", amount, category, date.timeInMillis, TransactionType.EXPENSE)

fun income(id: Long, amount: Double, category: String = "Salary", date: Calendar = dateOf(2026, 12, 1)) =
    Transaction(id, "Income $id", amount, category, date.timeInMillis, TransactionType.INCOME)
