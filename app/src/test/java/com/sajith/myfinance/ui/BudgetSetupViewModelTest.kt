package com.sajith.myfinance.ui

import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.testutil.FakeSettingsRepository
import com.sajith.myfinance.ui.BudgetSetupViewModel.SaveResult
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetSetupViewModelTest {

    private val settings = FakeSettingsRepository(AppSettings("USD", 0.0))
    private val viewModel = BudgetSetupViewModel(settings)

    @Test
    fun save_storesBudgetAndCurrency() {
        assertEquals(SaveResult.Saved, viewModel.save("25000", "LKR"))
        assertEquals(AppSettings("LKR", 25000.0), settings.settings.value)
    }

    @Test
    fun save_blankBudgetMeansNoBudget() {
        assertEquals(SaveResult.Saved, viewModel.save("", "EUR"))
        assertEquals(0.0, settings.settings.value.monthlyBudget, 0.0)
    }

    @Test
    fun save_rejectsBadInputWithoutChangingSettings() {
        assertEquals(SaveResult.Invalid("Please enter a valid budget amount"), viewModel.save("abc", "LKR"))
        assertEquals(SaveResult.Invalid("Please select a valid currency"), viewModel.save("100", "XYZ"))
        assertEquals(AppSettings("USD", 0.0), settings.settings.value)
    }
}
