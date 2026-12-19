package com.sajith.myfinance.data

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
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

/** Everything in the database. */
data class BackupData(
    val transactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val customCategories: List<CustomCategory> = emptyList(),
    val categoryBudgets: List<CategoryBudget> = emptyList(),
    val recurring: List<RecurringTransaction> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val people: List<Person> = emptyList(),
    val sharedExpenses: List<SharedExpense> = emptyList(),
    val shares: List<ExpenseShare> = emptyList()
)

/** What a backup file holds. */
data class Backup(
    val data: BackupData,
    /** Null in backups from v1.1.0 and earlier, which hold only transactions. */
    val currency: String?,
    val monthlyBudget: Double?,
    /** How many entries had missing or invalid fields, and were left out of [data]. */
    val skipped: Int
) {
    val isOldFormat get() = currency == null
}

/**
 * Reads and writes backup files. Version 2 is an object holding everything in the app. Version 1,
 * also used by the old transactions.json, is a plain list of transactions, and can still be read.
 */
object BackupJson {

    private const val VERSION = 2

    private val gson = Gson()

    /** The file itself. Gson ignores Kotlin's null-safety, so anything can be missing. */
    private class BackupFile(
        val version: Int?,
        val currency: String?,
        val monthlyBudget: Double?,
        val transactions: List<Transaction?>?,
        val accounts: List<Account?>?,
        val customCategories: List<CustomCategory?>?,
        val categoryBudgets: List<CategoryBudget?>?,
        val recurring: List<RecurringTransaction?>?,
        val goals: List<Goal?>?,
        val people: List<Person?>?,
        val sharedExpenses: List<SharedExpense?>?,
        val shares: List<ExpenseShare?>?
    )

    fun toJson(data: BackupData, settings: AppSettings): String = gson.toJson(
        BackupFile(
            VERSION, settings.currency, settings.monthlyBudget, data.transactions, data.accounts,
            data.customCategories, data.categoryBudgets, data.recurring, data.goals, data.people,
            data.sharedExpenses, data.shares
        )
    )

    /** Throws [JsonParseException] if [json] isn't a backup, or comes from a newer version of the app. */
    fun parse(json: String): Backup {
        if (json.isBlank()) return Backup(BackupData(), null, null, 0)
        val root = JsonParser.parseString(json)
        if (root.isJsonArray) {
            val all = gson.fromJson(root, Array<Transaction?>::class.java).toList()
            val valid = all.filterNotNull().filter(::isValid)
            return Backup(BackupData(valid.map(::withAccount)), null, null, all.size - valid.size)
        }

        val file: BackupFile? = gson.fromJson(root, BackupFile::class.java)
        val version = file?.version
        if (version == null || file.transactions == null) throw JsonParseException("Not a backup")
        if (version > VERSION) throw JsonParseException("Backup version $version is too new")

        var skipped = 0
        fun <T : Any> read(rows: List<T?>?, isValid: (T) -> Boolean): List<T> {
            val valid = rows.orEmpty().filterNotNull().filter(isValid)
            skipped += rows.orEmpty().size - valid.size
            return valid
        }

        val data = BackupData(
            transactions = read(file.transactions, ::isValid).map(::withAccount),
            accounts = read(file.accounts) { present(it.name, it.type) && it.openingBalance.isFinite() },
            customCategories = read(file.customCategories) { present(it.name, it.type) },
            categoryBudgets = read(file.categoryBudgets) { present(it.category) && it.amount.isFinite() },
            recurring = read(file.recurring) {
                present(it.title, it.category, it.type, it.frequency) && it.amount.isFinite()
            },
            goals = read(file.goals) {
                present(it.name, it.reminder) && it.targetAmount.isFinite() && it.targetAmount > 0 &&
                    it.savedAmount.isFinite()
            },
            people = read(file.people) { present(it.name) },
            sharedExpenses = read(file.sharedExpenses) { present(it.title) && it.amount.isFinite() },
            shares = read(file.shares) { it.amount.isFinite() }
        )
        return Backup(data, file.currency ?: AppSettings.DEFAULT_CURRENCY, file.monthlyBudget ?: 0.0, skipped)
    }

    private fun isValid(t: Transaction): Boolean =
        present(t.title, t.category, t.type) && t.amount.isFinite() &&
            (t.type != TransactionType.TRANSFER || t.toAccountId != null)

    /** False if Gson left any of [fields] null, even though their types say they can't be. */
    private fun present(vararg fields: Any?): Boolean = fields.all { it != null }

    /** Entries from before accounts existed have no account id, which Gson reads as 0. */
    private fun withAccount(t: Transaction) =
        if (t.accountId == 0L) t.copy(accountId = Account.DEFAULT_ID) else t
}
