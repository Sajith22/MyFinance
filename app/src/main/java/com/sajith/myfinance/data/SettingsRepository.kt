package com.sajith.myfinance.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val currency: String,
    /** 0 means no budget is set. */
    val monthlyBudget: Double
) {
    companion object {
        val SUPPORTED_CURRENCIES = listOf("USD", "EUR", "GBP", "JPY", "CAD", "AUD", "INR", "LKR")
    }
}

/** The user's currency and monthly budget. Every screen sees a change as soon as it's saved. */
interface SettingsRepository {
    val settings: StateFlow<AppSettings>
    fun update(newSettings: AppSettings)
}

/** Stores settings in SharedPreferences, using the same file and keys as v1.1.0. */
class SharedPrefsSettingsRepository(context: Context) : SettingsRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(
        AppSettings(
            currency = prefs.getString(KEY_CURRENCY, DEFAULT_CURRENCY) ?: DEFAULT_CURRENCY,
            monthlyBudget = prefs.getFloat(KEY_MONTHLY_BUDGET, 0f).toDouble()
        )
    )
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun update(newSettings: AppSettings) {
        prefs.edit()
            .putString(KEY_CURRENCY, newSettings.currency)
            .putFloat(KEY_MONTHLY_BUDGET, newSettings.monthlyBudget.toFloat())
            .apply()
        _settings.value = newSettings
    }

    private companion object {
        const val PREFS_NAME = "finance_tracker_prefs"
        const val KEY_CURRENCY = "currency"
        const val KEY_MONTHLY_BUDGET = "monthly_budget"
        const val DEFAULT_CURRENCY = "USD"
    }
}
