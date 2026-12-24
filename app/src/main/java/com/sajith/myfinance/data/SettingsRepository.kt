package com.sajith.myfinance.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val currency: String,
    /** 0 means no budget is set. */
    val monthlyBudget: Double,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    /** Ask for a fingerprint or the phone's PIN when the app opens. */
    val appLock: Boolean = false,
    /** Remind the user to add their expenses on days when they haven't added any. */
    val dailyReminder: Boolean = false,
    /** When the daily check for reminders runs, in minutes after midnight. */
    val reminderMinutes: Int = DEFAULT_REMINDER_MINUTES,
    /** The chosen language, such as "si", or empty to follow the phone. Used before Android 13. */
    val language: String = "",
    /** The welcome page has been shown. */
    val welcomeSeen: Boolean = false,
    /** Ask GitHub once a day whether there's a newer version of the app. */
    val checkForUpdates: Boolean = true
) {
    companion object {
        val SUPPORTED_CURRENCIES = listOf("USD", "EUR", "GBP", "JPY", "CAD", "AUD", "INR", "LKR")
        const val DEFAULT_CURRENCY = "USD"
        const val DEFAULT_REMINDER_MINUTES = 20 * 60
    }
}

/** The user's settings. Every screen sees a change as soon as it's saved. */
interface SettingsRepository {
    val settings: StateFlow<AppSettings>
    fun update(newSettings: AppSettings)
}

fun SettingsRepository.change(edit: (AppSettings) -> AppSettings) = update(edit(settings.value))

/** Stores settings in SharedPreferences, using the same file and keys as v1.1.0. */
class SharedPrefsSettingsRepository(context: Context) : SettingsRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(
        AppSettings(
            currency = prefs.getString(KEY_CURRENCY, null) ?: AppSettings.DEFAULT_CURRENCY,
            monthlyBudget = prefs.getFloat(KEY_MONTHLY_BUDGET, 0f).toDouble(),
            theme = ThemeChoice.entries.find { it.name == prefs.getString(KEY_THEME, null) } ?: ThemeChoice.SYSTEM,
            appLock = prefs.getBoolean(KEY_APP_LOCK, false),
            dailyReminder = prefs.getBoolean(KEY_DAILY_REMINDER, false),
            reminderMinutes = prefs.getInt(KEY_REMINDER_MINUTES, AppSettings.DEFAULT_REMINDER_MINUTES),
            language = prefs.getString(KEY_LANGUAGE, null).orEmpty(),
            welcomeSeen = prefs.getBoolean(KEY_WELCOME_SEEN, false),
            checkForUpdates = prefs.getBoolean(KEY_CHECK_FOR_UPDATES, true)
        )
    )
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun update(newSettings: AppSettings) {
        prefs.edit()
            .putString(KEY_CURRENCY, newSettings.currency)
            .putFloat(KEY_MONTHLY_BUDGET, newSettings.monthlyBudget.toFloat())
            .putString(KEY_THEME, newSettings.theme.name)
            .putBoolean(KEY_APP_LOCK, newSettings.appLock)
            .putBoolean(KEY_DAILY_REMINDER, newSettings.dailyReminder)
            .putInt(KEY_REMINDER_MINUTES, newSettings.reminderMinutes)
            .putString(KEY_LANGUAGE, newSettings.language)
            .putBoolean(KEY_WELCOME_SEEN, newSettings.welcomeSeen)
            .putBoolean(KEY_CHECK_FOR_UPDATES, newSettings.checkForUpdates)
            .apply()
        _settings.value = newSettings
    }

    private companion object {
        const val PREFS_NAME = "finance_tracker_prefs"
        const val KEY_CURRENCY = "currency"
        const val KEY_MONTHLY_BUDGET = "monthly_budget"
        const val KEY_THEME = "theme"
        const val KEY_APP_LOCK = "app_lock"
        const val KEY_DAILY_REMINDER = "daily_reminder"
        const val KEY_REMINDER_MINUTES = "reminder_minutes"
        const val KEY_LANGUAGE = "language"
        const val KEY_WELCOME_SEEN = "welcome_seen"
        const val KEY_CHECK_FOR_UPDATES = "check_for_updates"
    }
}
