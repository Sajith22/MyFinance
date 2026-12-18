package com.sajith.myfinance

import android.app.Application
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.sajith.myfinance.data.AppDatabase
import com.sajith.myfinance.data.LegacyJsonMigration
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.SharedPrefsSettingsRepository
import com.sajith.myfinance.data.TransactionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** Creates the database and repositories once, shared by every screen's ViewModel. */
class MyFinanceApp : Application() {

    // Lives as long as the app, so the JSON migration isn't cancelled when a screen closes
    private val appScope = CoroutineScope(SupervisorJob())

    private val database by lazy { AppDatabase.create(this) }

    val transactionRepository by lazy {
        val dao = database.transactionDao()
        TransactionRepository(dao, LegacyJsonMigration(filesDir, dao), appScope)
    }

    val settingsRepository: SettingsRepository by lazy { SharedPrefsSettingsRepository(this) }
}

/** The app instance, for use inside a ViewModel factory. */
fun CreationExtras.myFinanceApp(): MyFinanceApp = this[APPLICATION_KEY] as MyFinanceApp
