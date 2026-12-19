package com.sajith.myfinance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.GoalDao
import com.sajith.myfinance.data.SettingsRepository
import com.sajith.myfinance.domain.parseAmount
import com.sajith.myfinance.models.Goal
import com.sajith.myfinance.models.GoalReminder
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GoalsUiState(val goals: List<Goal>, val currency: String)

class GoalsViewModel(
    private val goalDao: GoalDao,
    settingsRepository: SettingsRepository,
    private val now: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    val uiState: StateFlow<GoalsUiState?> =
        combine(goalDao.observeAll(), settingsRepository.settings) { goals, settings ->
            GoalsUiState(goals, settings.currency)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Adds a goal, or changes [existing]. Returns false, and saves nothing, if something isn't valid. */
    fun save(
        existing: Goal?,
        name: String,
        targetText: String,
        targetDate: Long?,
        reminder: GoalReminder
    ): Boolean {
        val target = parseAmount(targetText) ?: return false
        if (name.isBlank()) return false
        val old = existing ?: Goal(name = name, targetAmount = target, lastReminded = now())
        val goal = old.copy(
            name = name.trim(),
            targetAmount = target,
            targetDate = targetDate,
            reminder = reminder,
            // A changed reminder counts from today
            lastReminded = if (reminder == old.reminder) old.lastReminded else now()
        )
        viewModelScope.launch { goalDao.save(goal) }
        return true
    }

    /** Puts money into the goal, or takes it out. Returns false if it isn't an amount above zero. */
    fun changeSaved(goal: Goal, amountText: String, takeOut: Boolean): Boolean {
        val amount = parseAmount(amountText) ?: return false
        viewModelScope.launch { goalDao.changeSaved(goal.id, if (takeOut) -amount else amount) }
        return true
    }

    fun delete(goal: Goal) {
        viewModelScope.launch { goalDao.deleteById(goal.id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                GoalsViewModel(app.database.goalDao(), app.settingsRepository)
            }
        }
    }
}
