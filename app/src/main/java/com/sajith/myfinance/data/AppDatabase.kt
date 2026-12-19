package com.sajith.myfinance.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.CategoryBudget
import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.ExpenseShare
import com.sajith.myfinance.models.Goal
import com.sajith.myfinance.models.Person
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.models.SharedExpense
import com.sajith.myfinance.models.Transaction

@Database(
    entities = [
        Transaction::class,
        Account::class,
        CustomCategory::class,
        CategoryBudget::class,
        RecurringTransaction::class,
        Goal::class,
        Person::class,
        SharedExpense::class,
        ExpenseShare::class
    ],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun recurringDao(): RecurringDao
    abstract fun goalDao(): GoalDao
    abstract fun splitDao(): SplitDao
    abstract fun backupDao(): BackupDao

    /** A new database starts with the Cash account, like a migrated one. */
    object AddDefaultAccount : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) = insertDefaultAccount(db)
    }

    companion object {
        private const val DATABASE_NAME = "myfinance.db"

        /** Adds accounts, categories, budgets, recurring transactions, goals and cost splitting. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf(
                    "ALTER TABLE `transactions` ADD COLUMN `accountId` INTEGER NOT NULL DEFAULT 1",
                    "ALTER TABLE `transactions` ADD COLUMN `toAccountId` INTEGER",
                    "CREATE TABLE IF NOT EXISTS `accounts` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, `openingBalance` REAL NOT NULL, PRIMARY KEY(`id`))",
                    "CREATE TABLE IF NOT EXISTS `custom_categories` (`name` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, PRIMARY KEY(`name`, `type`))",
                    "CREATE TABLE IF NOT EXISTS `category_budgets` (`category` TEXT NOT NULL, " +
                        "`amount` REAL NOT NULL, PRIMARY KEY(`category`))",
                    "CREATE TABLE IF NOT EXISTS `recurring_transactions` (`id` INTEGER NOT NULL, " +
                        "`title` TEXT NOT NULL, `amount` REAL NOT NULL, `category` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, `accountId` INTEGER NOT NULL, `toAccountId` INTEGER, " +
                        "`frequency` TEXT NOT NULL, `startDate` INTEGER NOT NULL, " +
                        "`occurrencesDone` INTEGER NOT NULL, `isPaused` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                    "CREATE TABLE IF NOT EXISTS `goals` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                        "`targetAmount` REAL NOT NULL, `savedAmount` REAL NOT NULL, `targetDate` INTEGER, " +
                        "`reminder` TEXT NOT NULL, `lastReminded` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                    "CREATE TABLE IF NOT EXISTS `people` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                    "CREATE TABLE IF NOT EXISTS `shared_expenses` (`id` INTEGER NOT NULL, " +
                        "`title` TEXT NOT NULL, `amount` REAL NOT NULL, `date` INTEGER NOT NULL, " +
                        "`paidBy` INTEGER NOT NULL, `isSettlement` INTEGER NOT NULL, " +
                        "`transactionId` INTEGER, PRIMARY KEY(`id`))",
                    "CREATE TABLE IF NOT EXISTS `expense_shares` (`expenseId` INTEGER NOT NULL, " +
                        "`personId` INTEGER NOT NULL, `amount` REAL NOT NULL, " +
                        "PRIMARY KEY(`expenseId`, `personId`))"
                ).forEach(db::execSQL)
                insertDefaultAccount(db)
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DATABASE_NAME)
                .addMigrations(MIGRATION_1_2)
                .addCallback(AddDefaultAccount)
                .build()

        private fun insertDefaultAccount(db: SupportSQLiteDatabase) {
            db.execSQL(
                "INSERT OR IGNORE INTO accounts (id, name, type, openingBalance) VALUES (?, ?, ?, 0)",
                arrayOf<Any>(Account.DEFAULT_ID, Account.DEFAULT_NAME, Account.DEFAULT.type.name)
            )
        }
    }
}
