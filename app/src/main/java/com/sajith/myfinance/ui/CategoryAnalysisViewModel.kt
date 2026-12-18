package com.sajith.myfinance.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.data.TransactionRepository
import com.sajith.myfinance.domain.FinanceCalculator
import com.sajith.myfinance.domain.TimeFrame
import com.sajith.myfinance.models.CategorySummary
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar

data class CategoryAnalysisUiState(
    val currency: String,
    val totalExpenses: Double,
    val categories: List<CategorySummary>
)

class CategoryAnalysisViewModel(
    transactionRepository: TransactionRepository,
    settingsRepository: SettingsRepository,
    private val savedState: SavedStateHandle,
    private val now: () -> Calendar = { Calendar.getInstance() }
) : ViewModel() {

    val timeFrame: StateFlow<TimeFrame> = savedState.getStateFlow(KEY_TIME_FRAME, TimeFrame.THIS_MONTH)

    /** Null until the first data arrives from the database. */
    val uiState: StateFlow<CategoryAnalysisUiState?> = combine(
        transactionRepository.observeAll(),
        settingsRepository.settings,
        timeFrame
    ) { transactions, settings, frame ->
        val breakdown = FinanceCalculator.categoryBreakdown(
            FinanceCalculator.inTimeFrame(transactions, frame, now())
        )
        CategoryAnalysisUiState(settings.currency, breakdown.totalExpenses, breakdown.categories)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun setTimeFrame(frame: TimeFrame) {
        savedState[KEY_TIME_FRAME] = frame
    }

    companion object {
        private const val KEY_TIME_FRAME = "time_frame"
        // Keeps the data flowing through a screen rotation, but stops soon after leaving
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                CategoryAnalysisViewModel(
                    app.transactionRepository,
                    app.settingsRepository,
                    createSavedStateHandle()
                )
            }
        }
    }
}
