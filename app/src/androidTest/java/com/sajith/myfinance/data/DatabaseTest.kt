package com.sajith.myfinance.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sajith.myfinance.data.BackupRepository.ImportMode
import com.sajith.myfinance.data.BackupRepository.ImportResult
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.AccountType
import com.sajith.myfinance.models.CategoryBudget
import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.ExpenseShare
import com.sajith.myfinance.models.Frequency
import com.sajith.myfinance.models.Goal
import com.sajith.myfinance.models.Person
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.models.SharedExpense
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The queries and transactions that a fake can't stand in for, on a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
class DatabaseTest {

    private class Settings : SettingsRepository {
        override val settings = MutableStateFlow(AppSettings("USD", 0.0))
        override fun update(newSettings: AppSettings) {
            settings.value = newSettings
        }
    }

    private lateinit var db: AppDatabase
    private lateinit var backups: BackupRepository
    private val settings = Settings()

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.AddDefaultAccount)
            .build()
        val dao = db.transactionDao()
        val noOldFile = LegacyJsonMigration(File(context.cacheDir, "no-such-folder"), dao)
        backups = BackupRepository(
            db.backupDao(), TransactionRepository(dao, noOldFile, CoroutineScope(Dispatchers.IO)), settings
        )
    }

    @After
    fun tearDown() = db.close()

    private fun expense(id: Long, category: String = "Food", title: String = "Expense $id") =
        Transaction(id, title, 10.0, category, id, TransactionType.EXPENSE)

    private suspend fun fillEveryTable() {
        db.transactionDao().insertAll(listOf(expense(1), expense(2)))
        db.accountDao().save(Account(5, "Bank", AccountType.BANK, 500.0))
        db.categoryDao().addCustom(CustomCategory("Pets", TransactionType.EXPENSE))
        db.categoryDao().setBudget(CategoryBudget("Food", 5000.0))
        db.recurringDao().save(
            RecurringTransaction(
                6, "Rent", 100.0, "Bills", TransactionType.EXPENSE, 5, null, Frequency.MONTHLY, 1000
            )
        )
        db.goalDao().save(Goal(7, "Laptop", 1000.0, 20.0))
        db.splitDao().savePerson(Person(8, "Nimal"))
        db.splitDao().add(
            SharedExpense(9, "Dinner", 20.0, 1, Person.ME),
            listOf(ExpenseShare(9, 0, 10.0), ExpenseShare(9, 8, 10.0)),
            ownShare = expense(3)
        )
    }

    // --- Backups ---

    @Test
    fun aNewDatabase_hasTheCashAccount() = runBlocking {
        assertEquals(listOf(Account.DEFAULT), db.accountDao().observeAll().first())
    }

    @Test
    fun backup_restoresEverythingAfterItWasAllDeleted() = runBlocking {
        fillEveryTable()
        settings.change { it.copy(currency = "LKR", monthlyBudget = 900.0) }
        val before = db.backupDao().readAll()
        val json = backups.exportJson()
        db.backupDao().replaceAll(BackupData())
        settings.change { it.copy(currency = "USD", monthlyBudget = 0.0) }

        assertEquals(ImportResult(3, 0), backups.importJson(json, ImportMode.REPLACE))

        assertEquals(before, db.backupDao().readAll())
        assertEquals("LKR", settings.settings.value.currency)
        assertEquals(900.0, settings.settings.value.monthlyBudget, 0.0)
    }

    @Test
    fun merge_addsWhatIsNewAndKeepsWhatIsOnThePhone() = runBlocking {
        fillEveryTable()
        val json = backups.exportJson()
        // Changed, deleted and added since the backup
        db.transactionDao().update(expense(1, title = "Changed"))
        db.transactionDao().deleteById(2)
        db.transactionDao().insert(expense(50))

        assertEquals(ImportResult(1, 2), backups.importJson(json, ImportMode.MERGE))

        val titles = db.transactionDao().getAll().associate { it.id to it.title }
        assertEquals(setOf(1L, 2L, 3L, 50L), titles.keys)
        assertEquals("Changed", titles[1])
    }

    @Test
    fun mergingTheSameBackupAgain_changesNothing() = runBlocking {
        fillEveryTable()
        val before = db.backupDao().readAll()

        assertEquals(ImportResult(0, 3), backups.importJson(backups.exportJson(), ImportMode.MERGE))
        assertEquals(before, db.backupDao().readAll())
    }

    @Test
    fun replacingWithABackupFromVersion110_keepsAccountsAndSettings() = runBlocking {
        fillEveryTable()
        val old = """[{"id":70,"title":"Old","amount":5.0,"category":"Food","date":70,"type":"EXPENSE"}]"""

        assertEquals(ImportResult(1, 0), backups.importJson(old, ImportMode.REPLACE))

        assertEquals(listOf(70L), db.transactionDao().getAll().map { it.id })
        assertEquals(2, db.accountDao().observeAll().first().size)
        assertEquals("USD", settings.settings.value.currency)
    }

    @Test
    fun anUnreadableBackup_changesNothing() = runBlocking {
        fillEveryTable()
        val before = db.backupDao().readAll()

        listOf("", "{}", "not json", """[{"id":1}]""").filter { it.isNotEmpty() }.forEach {
            assertNull(it, backups.importJson(it, ImportMode.REPLACE))
        }
        assertEquals(before, db.backupDao().readAll())
    }

    // --- Categories ---

    @Test
    fun renamingACategory_changesItEverywhereForThatTypeOnly() = runBlocking {
        val pets = CustomCategory("Pets", TransactionType.EXPENSE)
        db.categoryDao().addCustom(pets)
        db.categoryDao().setBudget(CategoryBudget("Pets", 100.0))
        db.transactionDao().insertAll(
            listOf(expense(1, "Pets"), expense(2), expense(3, "Pets").copy(type = TransactionType.INCOME))
        )

        db.categoryDao().renameCustom(pets, "Cats")

        assertEquals(listOf("Cats", "Food", "Pets"), db.transactionDao().getAll().map { it.category })
        assertEquals(listOf(CategoryBudget("Cats", 100.0)), db.categoryDao().observeBudgets().first())
        assertEquals(listOf("Cats"), db.categoryDao().observeCustom().first().map { it.name })
    }

    @Test
    fun deletingACategory_leavesItsTransactions() = runBlocking {
        val pets = CustomCategory("Pets", TransactionType.EXPENSE)
        db.categoryDao().addCustom(pets)
        db.categoryDao().setBudget(CategoryBudget("Pets", 100.0))
        db.transactionDao().insert(expense(1, "Pets"))

        db.categoryDao().deleteCustom(pets)

        assertEquals("Pets", db.transactionDao().getAll().single().category)
        assertTrue(db.categoryDao().observeBudgets().first().isEmpty())
    }

    // --- The rest ---

    @Test
    fun account_countsTransactionsTransfersAndRecurring() = runBlocking {
        fillEveryTable()
        assertEquals(1, db.accountDao().countUses(5))
        db.transactionDao().insert(
            Transaction(60, "", 5.0, "", 60, TransactionType.TRANSFER, accountId = 1, toAccountId = 5)
        )
        assertEquals(2, db.accountDao().countUses(5))
    }

    @Test
    fun deletingASharedExpense_removesItsSharesAndTheUsersOwnExpense() = runBlocking {
        fillEveryTable()
        assertEquals(1, db.splitDao().countUses(8))

        db.splitDao().delete(db.splitDao().observeExpenses().first().single())

        assertEquals(0, db.splitDao().countUses(8))
        assertEquals(listOf(1L, 2L), db.transactionDao().getAll().map { it.id })
    }

    @Test
    fun goal_neverGoesBelowZero() = runBlocking {
        db.goalDao().save(Goal(7, "Laptop", 1000.0, 20.0))
        db.goalDao().changeSaved(7, -50.0)
        assertEquals(0.0, db.goalDao().getAll().single().savedAmount, 0.0)
    }

    @Test
    fun recurringOccurrences_areAddedOnceAndNotCountedAsTyped() = runBlocking {
        val start = 1_700_000_000_000
        val rule = RecurringTransaction(
            start, "Rent", 100.0, "Bills", TransactionType.EXPENSE, 1, null, Frequency.DAILY, start
        )
        val repository = RecurringRepository(db.recurringDao()) { start }
        repository.add(rule)
        // As if an older backup had been restored
        db.recurringDao().save(rule)
        repository.addDue()
        db.transactionDao().insert(expense(start + 5))

        assertEquals(2, db.transactionDao().count())
        assertEquals(1, db.transactionDao().countCreatedSince(start))
    }
}
