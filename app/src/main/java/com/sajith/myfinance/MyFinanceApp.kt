package com.sajith.myfinance

import android.app.Application
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.sajith.myfinance.background.DailyCheckWorker
import com.sajith.myfinance.data.AppDatabase
import com.sajith.myfinance.data.BackupRepository
import com.sajith.myfinance.data.GitHubReleases
import com.sajith.myfinance.data.LegacyJsonMigration
import com.sajith.myfinance.data.RecurringRepository
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.SharedPrefsSettingsRepository
import com.sajith.myfinance.data.SharedPrefsUpdateStore
import com.sajith.myfinance.data.ThemeChoice
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.data.UpdateRepository
import com.sajith.myfinance.lock.AppLock
import com.sajith.myfinance.widget.BalanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Creates the database and repositories once, shared by every screen's ViewModel. */
class MyFinanceApp : Application() {

    // Lives as long as the app, so the JSON migration isn't cancelled when a screen closes
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { AppDatabase.create(this) }

    val transactionRepository by lazy {
        val dao = database.transactionDao()
        TransactionRepository(dao, LegacyJsonMigration(filesDir, dao), appScope)
    }

    val recurringRepository by lazy { RecurringRepository(database.recurringDao()) }

    val settingsRepository: SettingsRepository by lazy { SharedPrefsSettingsRepository(this) }

    val backupRepository by lazy {
        BackupRepository(database.backupDao(), transactionRepository, settingsRepository)
    }

    val updateRepository by lazy {
        UpdateRepository(SharedPrefsUpdateStore(this), BuildConfig.VERSION_NAME, GitHubReleases::latestVersion)
    }

    val appLock by lazy { AppLock(settingsRepository) }

    override fun onCreate() {
        super.onCreate()
        val settings = settingsRepository.settings.value
        applyTheme(settings.theme)
        // From Android 13 the system remembers the app's language itself
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(settings.language))
        }

        DailyCheckWorker.schedule(this)
        keepWidgetsUpToDate()

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                appLock.onAppOpened()
                appScope.launch { recurringRepository.addDue() }
                if (settingsRepository.settings.value.checkForUpdates) {
                    appScope.launch { updateRepository.checkIfDue() }
                }
            }

            override fun onStop(owner: LifecycleOwner) = appLock.onAppClosed()
        })
    }

    private fun keepWidgetsUpToDate() {
        appScope.launch {
            combine(
                transactionRepository.observeAll(),
                database.accountDao().observeAll(),
                settingsRepository.settings
            ) { _, _, _ -> }.collectLatest { BalanceWidget.updateAll(this@MyFinanceApp) }
        }
    }

    companion object {
        fun applyTheme(theme: ThemeChoice) = AppCompatDelegate.setDefaultNightMode(
            when (theme) {
                ThemeChoice.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                ThemeChoice.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                ThemeChoice.DARK -> AppCompatDelegate.MODE_NIGHT_YES
            }
        )
    }
}

/** The app instance, for use inside a ViewModel factory. */
fun CreationExtras.myFinanceApp(): MyFinanceApp = this[APPLICATION_KEY] as MyFinanceApp
