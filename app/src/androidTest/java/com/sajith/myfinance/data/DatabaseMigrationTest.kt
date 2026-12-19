package com.sajith.myfinance.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, AppDatabase::class.java)

    @After
    fun deleteTestDatabase() {
        instrumentation.targetContext.deleteDatabase(NAME)
    }

    @Test
    fun from1To2_keepsTransactionsAndPutsThemInCash() = runBlocking {
        helper.createDatabase(NAME, 1).apply {
            execSQL(
                "INSERT INTO transactions (id, title, amount, category, date, type) " +
                    "VALUES (1700000000000, 'Lunch', 450.5, 'Food', 1700000000000, 'EXPENSE')"
            )
            close()
        }

        // Also compares every table with what Room expects
        helper.runMigrationsAndValidate(NAME, 2, true, AppDatabase.MIGRATION_1_2).close()

        val db = Room.databaseBuilder(instrumentation.targetContext, AppDatabase::class.java, NAME).build()
        try {
            assertEquals(
                listOf(
                    Transaction(
                        1700000000000, "Lunch", 450.5, "Food", 1700000000000, TransactionType.EXPENSE,
                        Account.DEFAULT_ID, null
                    )
                ),
                db.transactionDao().getAll()
            )
            assertEquals(listOf(Account.DEFAULT), db.accountDao().observeAll().first())
        } finally {
            db.close()
        }
    }

    private companion object {
        const val NAME = "migration-test.db"
    }
}
