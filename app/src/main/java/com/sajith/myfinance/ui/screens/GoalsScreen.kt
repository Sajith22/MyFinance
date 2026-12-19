package com.sajith.myfinance.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.GoalCalculator
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.domain.plainAmount
import com.sajith.myfinance.models.Goal
import com.sajith.myfinance.models.GoalReminder
import com.sajith.myfinance.ui.GoalsViewModel
import com.sajith.myfinance.ui.components.AmountEntry
import com.sajith.myfinance.ui.components.AppCard
import com.sajith.myfinance.ui.components.DateButton
import com.sajith.myfinance.ui.components.Dropdown
import com.sajith.myfinance.ui.components.EmptyState
import com.sajith.myfinance.ui.components.FormDialog
import com.sajith.myfinance.ui.components.MeterBar
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.TextEntry
import com.sajith.myfinance.ui.components.formatDate
import com.sajith.myfinance.ui.components.listPadding
import com.sajith.myfinance.ui.labelOf
import com.sajith.myfinance.ui.money
import java.util.Calendar

private const val NEW = 0L

private enum class GoalDialog { EDIT, ADD_MONEY, TAKE_OUT }

/** What the user is saving for, and how far they've got. */
@Composable
fun GoalsScreen(onBack: () -> Unit) {
    val viewModel: GoalsViewModel = viewModel(factory = GoalsViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var goalId by rememberSaveable { mutableLongStateOf(NEW) }
    var dialog by rememberSaveable { mutableStateOf<GoalDialog?>(null) }
    fun open(id: Long, which: GoalDialog) {
        goalId = id
        dialog = which
    }

    Screen(
        stringResource(R.string.goals), onBack,
        onAdd = { open(NEW, GoalDialog.EDIT) }, addLabel = stringResource(R.string.add_goal)
    ) { padding ->
        val current = state ?: return@Screen
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (current.goals.isEmpty()) {
                item {
                    EmptyState(
                        R.drawable.ic_goal,
                        stringResource(R.string.no_goals_title),
                        stringResource(R.string.no_goals_text),
                        actionLabel = stringResource(R.string.add_goal),
                        onAction = { open(NEW, GoalDialog.EDIT) }
                    )
                }
            }
            items(current.goals, key = { it.id }) { goal ->
                GoalCard(goal, current.currency) { open(goal.id, it) }
            }
        }

        val goal = current.goals.find { it.id == goalId }
        val close = { dialog = null }
        when (dialog) {
            null -> {}
            GoalDialog.EDIT -> EditGoalDialog(goal, current.currency, close, viewModel)
            GoalDialog.ADD_MONEY, GoalDialog.TAKE_OUT -> if (goal != null) {
                val takeOut = dialog == GoalDialog.TAKE_OUT
                MoneyDialog(goal.name, takeOut, current.currency, close) { viewModel.changeSaved(goal, it, takeOut) }
            }
        }
    }
}

@Composable
private fun GoalCard(goal: Goal, currency: String, onOpen: (GoalDialog) -> Unit) =
    AppCard(onClick = { onOpen(GoalDialog.EDIT) }) {
        val percent = GoalCalculator.progressPercent(goal)
        val isReached = GoalCalculator.isReached(goal)
        Row(Modifier.padding(bottom = 8.dp)) {
            Text(goal.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("$percent%", style = MaterialTheme.typography.titleMedium)
        }
        MeterBar(percent / 100f, color = if (isReached) MaterialTheme.money.income else MaterialTheme.colorScheme.primary)
        Text(
            stringResource(
                R.string.amount_of, formatMoney(goal.savedAmount, currency), formatMoney(goal.targetAmount, currency)
            ),
            Modifier.padding(top = 8.dp)
        )
        val perMonth = GoalCalculator.neededPerMonth(goal, Calendar.getInstance())
        val hint = when {
            isReached -> stringResource(R.string.goal_reached)
            goal.targetDate == null -> null
            perMonth == null -> stringResource(R.string.goal_date_passed, formatDate(goal.targetDate))
            else -> stringResource(
                R.string.goal_per_month, formatMoney(perMonth, currency), formatDate(goal.targetDate)
            )
        }
        if (hint != null) {
            Text(
                hint,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Row(Modifier.fillMaxWidth(), Arrangement.End) {
            TextButton({ onOpen(GoalDialog.TAKE_OUT) }, enabled = goal.savedAmount > 0) {
                Text(stringResource(R.string.take_out))
            }
            TextButton({ onOpen(GoalDialog.ADD_MONEY) }) { Text(stringResource(R.string.add_money)) }
        }
    }

@Composable
private fun EditGoalDialog(goal: Goal?, currency: String, onDismiss: () -> Unit, viewModel: GoalsViewModel) {
    var name by rememberSaveable { mutableStateOf(goal?.name.orEmpty()) }
    var target by rememberSaveable { mutableStateOf(goal?.targetAmount?.let(::plainAmount).orEmpty()) }
    var date by rememberSaveable { mutableStateOf(goal?.targetDate) }
    var reminder by rememberSaveable { mutableStateOf(goal?.reminder ?: GoalReminder.NONE) }
    var isInvalid by rememberSaveable { mutableStateOf(false) }
    FormDialog(
        stringResource(if (goal == null) R.string.add_goal else R.string.edit_goal),
        onDismiss,
        onSave = { viewModel.save(goal, name, target, date, reminder).also { isInvalid = !it } },
        onDelete = if (goal != null) ({ viewModel.delete(goal) }) else null
    ) {
        TextEntry(stringResource(R.string.goal_name), name, { name = it; isInvalid = false })
        AmountEntry(
            stringResource(R.string.goal_target), target, { target = it; isInvalid = false }, currency = currency,
            error = if (isInvalid) stringResource(R.string.name_amount_invalid) else null
        )
        DateButton(stringResource(R.string.goal_date), date, { date = it }, onClear = { date = null })
        Dropdown(
            stringResource(R.string.remind_me), GoalReminder.entries, reminder,
            { stringResource(labelOf(it)) }, { reminder = it }
        )
    }
}

@Composable
private fun MoneyDialog(
    goalName: String,
    takeOut: Boolean,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Boolean
) {
    var amount by rememberSaveable { mutableStateOf("") }
    var isInvalid by rememberSaveable { mutableStateOf(false) }
    FormDialog(
        "${stringResource(if (takeOut) R.string.take_out else R.string.add_money)}: $goalName",
        onDismiss,
        onSave = { onSave(amount).also { isInvalid = !it } }
    ) {
        AmountEntry(
            stringResource(R.string.amount), amount, { amount = it; isInvalid = false }, currency = currency,
            error = if (isInvalid) stringResource(R.string.amount_above_zero) else null,
            imeAction = ImeAction.Done
        )
        Text(stringResource(R.string.goal_money_text), style = MaterialTheme.typography.bodySmall)
    }
}
