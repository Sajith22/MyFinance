package com.sajith.myfinance.testutil

import com.sajith.myfinance.data.AccountDao
import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.data.CategoryDao
import com.sajith.myfinance.data.GoalDao
import com.sajith.myfinance.data.LegacyJsonMigration
import com.sajith.myfinance.data.RecurringDao
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.SplitDao
import com.sajith.myfinance.data.TransactionDao
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.data.UpdateInfo
import com.sajith.myfinance.data.UpdateStore
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.CategoryBudget
import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.ExpenseShare
import com.sajith.myfinance.models.Goal
import com.sajith.myfinance.models.Person
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.models.SharedExpense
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
    override suspend fun countCreatedSince(time: Long) = rows.value.keys.count { it >= time }
}

class FakeAccountDao(
    vararg initial: Account = arrayOf(Account.DEFAULT),
    /** Ids of accounts that have transactions. */
    private val used: Set<Long> = emptySet()
) : AccountDao {
    val rows = MutableStateFlow(initial.toList())

    override fun observeAll(): Flow<List<Account>> = rows
    override suspend fun save(account: Account) {
        rows.value = rows.value.filter { it.id != account.id } + account
    }
    override suspend fun countUses(id: Long) = if (id in used) 1 else 0
    override suspend fun deleteById(id: Long) {
        rows.value = rows.value.filter { it.id != id }
    }
}

/** Only keeps the categories and budgets. Renaming in transactions is tested on a real database. */
class FakeCategoryDao(vararg initial: CustomCategory) : CategoryDao {
    val custom = MutableStateFlow(initial.toList())
    val budgets = MutableStateFlow(emptyList<CategoryBudget>())

    override fun observeCustom(): Flow<List<CustomCategory>> = custom
    override suspend fun addCustom(category: CustomCategory) {
        custom.value = custom.value + category
    }
    override suspend fun deleteCustomRow(name: String, type: TransactionType) {
        custom.value = custom.value - CustomCategory(name, type)
    }
    override suspend fun renameInTransactions(oldName: String, newName: String, type: TransactionType) = Unit
    override suspend fun renameInRecurring(oldName: String, newName: String, type: TransactionType) = Unit
    override suspend fun renameInBudgets(oldName: String, newName: String) {
        budgets.value = budgets.value.map { if (it.category == oldName) it.copy(category = newName) else it }
    }
    override fun observeBudgets(): Flow<List<CategoryBudget>> = budgets
    override suspend fun setBudget(budget: CategoryBudget) {
        budgets.value = budgets.value.filter { it.category != budget.category } + budget
    }
    override suspend fun deleteBudget(category: String) {
        budgets.value = budgets.value.filter { it.category != category }
    }
}

class FakeRecurringDao(vararg initial: RecurringTransaction) : RecurringDao {
    val rules = MutableStateFlow(initial.toList())
    val added = mutableListOf<Transaction>()

    override fun observeAll(): Flow<List<RecurringTransaction>> = rules
    override suspend fun getAll() = rules.value
    override suspend fun save(rule: RecurringTransaction) {
        rules.value = rules.value.filter { it.id != rule.id } + rule
    }
    override suspend fun deleteById(id: Long) {
        rules.value = rules.value.filter { it.id != id }
    }
    override suspend fun insertTransactions(transactions: List<Transaction>) {
        added += transactions.filter { new -> added.none { it.id == new.id } }
    }
    override suspend fun markDone(id: Long, done: Int) {
        rules.value = rules.value.map {
            if (it.id == id) it.copy(occurrencesDone = maxOf(it.occurrencesDone, done)) else it
        }
    }
}

class FakeGoalDao(vararg initial: Goal) : GoalDao {
    val rows = MutableStateFlow(initial.toList())

    override fun observeAll(): Flow<List<Goal>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun save(goal: Goal) {
        rows.value = rows.value.filter { it.id != goal.id } + goal
    }
    override suspend fun changeSaved(id: Long, change: Double) {
        rows.value = rows.value.map {
            if (it.id == id) it.copy(savedAmount = maxOf(0.0, it.savedAmount + change)) else it
        }
    }
    override suspend fun setLastReminded(id: Long, time: Long) {
        rows.value = rows.value.map { if (it.id == id) it.copy(lastReminded = time) else it }
    }
    override suspend fun deleteById(id: Long) {
        rows.value = rows.value.filter { it.id != id }
    }
}

class FakeSplitDao(vararg people: Person) : SplitDao {
    val people = MutableStateFlow(people.toList())
    val expenses = MutableStateFlow(emptyList<SharedExpense>())
    val shares = MutableStateFlow(emptyList<ExpenseShare>())
    val transactions = mutableListOf<Transaction>()

    override fun observePeople(): Flow<List<Person>> = people
    override suspend fun savePerson(person: Person) {
        people.value = people.value.filter { it.id != person.id } + person
    }
    override suspend fun countUses(id: Long) =
        expenses.value.count { it.paidBy == id } + shares.value.count { it.personId == id }
    override suspend fun deletePerson(id: Long) {
        people.value = people.value.filter { it.id != id }
    }
    override fun observeExpenses(): Flow<List<SharedExpense>> = expenses
    override fun observeShares(): Flow<List<ExpenseShare>> = shares
    override suspend fun insertExpense(expense: SharedExpense) {
        expenses.value = expenses.value + expense
    }
    override suspend fun insertShares(shares: List<ExpenseShare>) {
        this.shares.value = this.shares.value + shares
    }
    override suspend fun insertTransaction(transaction: Transaction) {
        transactions += transaction
    }
    override suspend fun deleteExpenseRow(id: Long) {
        expenses.value = expenses.value.filter { it.id != id }
    }
    override suspend fun deleteShares(id: Long) {
        shares.value = shares.value.filter { it.expenseId != id }
    }
    override suspend fun deleteTransaction(id: Long) {
        transactions.removeAll { it.id == id }
    }
}

class FakeSettingsRepository(initial: AppSettings = AppSettings("LKR", 0.0)) : SettingsRepository {
    private val state = MutableStateFlow(initial)
    override val settings: StateFlow<AppSettings> = state
    override fun update(newSettings: AppSettings) {
        state.value = newSettings
    }
}

class FakeUpdateStore : UpdateStore {
    private var info = UpdateInfo()
    override fun load() = info
    override fun save(info: UpdateInfo) {
        this.info = info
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

fun transfer(id: Long, amount: Double, from: Long, to: Long, date: Calendar = dateOf(2026, 12, 5)) =
    Transaction(id, "", amount, "", date.timeInMillis, TransactionType.TRANSFER, accountId = from, toAccountId = to)
