package com.sajith.myfinance.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LegacyJsonMigrationTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: TransactionDao
    private lateinit var dir: File

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        dao = db.transactionDao()
        dir = File(context.cacheDir, "migration-test").apply { deleteRecursively(); mkdirs() }
    }

    @After
    fun tearDown() {
        db.close()
        dir.deleteRecursively()
    }

    private val legacyFile get() = File(dir, LegacyJsonMigration.LEGACY_FILE)
    private val migratedFile get() = File(dir, LegacyJsonMigration.MIGRATED_FILE)

    @Test
    fun movesAllTransactionsAndKeepsTheOldFileAsBackup() = runBlocking {
        val old = listOf(
            Transaction(1, "Lunch", 450.0, "Food", 100, TransactionType.EXPENSE),
            Transaction(2, "Allowance", 15000.0, "Gift", 200, TransactionType.INCOME)
        )
        legacyFile.writeText(TransactionJson.toJson(old))

        LegacyJsonMigration(dir, dao).runIfNeeded()

        assertEquals(old, dao.getAll())
        assertFalse(legacyFile.exists())
        assertTrue(migratedFile.exists())
    }

    @Test
    fun runsOnlyOnce() = runBlocking {
        legacyFile.writeText(
            TransactionJson.toJson(listOf(Transaction(1, "Bus", 60.0, "Transport", 1, TransactionType.EXPENSE)))
        )
        val migration = LegacyJsonMigration(dir, dao)
        migration.runIfNeeded()

        // A change made after the move must survive the next launch
        dao.deleteById(1)
        migration.runIfNeeded()

        assertTrue(dao.getAll().isEmpty())
    }

    @Test
    fun leavesAnUnreadableFileInPlaceForTheNextLaunch() = runBlocking {
        legacyFile.writeText("{ this is not json")

        val failed = runCatching { LegacyJsonMigration(dir, dao).runIfNeeded() }.isFailure

        assertTrue(failed)
        assertTrue(legacyFile.exists())
        assertTrue(dao.getAll().isEmpty())
    }

    @Test
    fun doesNothingWithoutAnOldFile() = runBlocking {
        LegacyJsonMigration(dir, dao).runIfNeeded()

        assertEquals(0, dao.count())
        assertFalse(migratedFile.exists())
    }
}
