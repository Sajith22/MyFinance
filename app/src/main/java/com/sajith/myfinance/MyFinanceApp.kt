package com.sajith.myfinance

import android.app.Application
import android.app.Activity
import com.sajith.myfinance.data.AppDatabase
import com.sajith.myfinance.data.LegacyJsonMigration
import com.sajith.myfinance.data.TransactionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** Creates the database and repository once, shared by every screen. */
class MyFinanceApp : Application() {

    // Lives as long as the app, so the JSON migration isn't cancelled when a screen closes
    private val appScope = CoroutineScope(SupervisorJob())

    private val database by lazy { AppDatabase.create(this) }

    val transactionRepository by lazy {
        val dao = database.transactionDao()
        TransactionRepository(dao, LegacyJsonMigration(filesDir, dao), appScope)
    }
}

val Activity.transactionRepository: TransactionRepository
    get() = (application as MyFinanceApp).transactionRepository
