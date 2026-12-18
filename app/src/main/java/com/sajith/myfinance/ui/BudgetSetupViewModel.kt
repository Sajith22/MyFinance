package com.sajith.myfinance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.myFinanceApp

class BudgetSetupViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    sealed interface SaveResult {
        data object Saved : SaveResult
        data class Invalid(val message: String) : SaveResult
    }

    val currencies: List<String> = AppSettings.SUPPORTED_CURRENCIES

    val currentSettings: AppSettings
        get() = settingsRepository.settings.value

    /** Checks and saves the form. A blank budget means "no budget". */
    fun save(budgetText: String, currency: String): SaveResult {
        val budget = if (budgetText.isBlank()) {
            0.0
        } else {
            budgetText.toDoubleOrNull()
                ?: return SaveResult.Invalid("Please enter a valid budget amount")
        }
        if (currency !in currencies) {
            return SaveResult.Invalid("Please select a valid currency")
        }
        settingsRepository.update(AppSettings(currency = currency, monthlyBudget = budget))
        return SaveResult.Saved
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { BudgetSetupViewModel(myFinanceApp().settingsRepository) }
        }
    }
}
