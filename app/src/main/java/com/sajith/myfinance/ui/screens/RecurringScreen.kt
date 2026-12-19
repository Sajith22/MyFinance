package com.sajith.myfinance.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.Recurrence
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.domain.plainAmount
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.ui.RecurringViewModel
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.components.AmountEntry
import com.sajith.myfinance.ui.components.AppCard
import com.sajith.myfinance.ui.components.EmptyState
import com.sajith.myfinance.ui.components.FormDialog
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.TextEntry
import com.sajith.myfinance.ui.components.TypeIcon
import com.sajith.myfinance.ui.components.formatDate
import com.sajith.myfinance.ui.components.listPadding
import com.sajith.myfinance.ui.labelOf

/** Transactions that add themselves. New ones are made on the Add Transaction screen. */
@Composable
fun RecurringScreen(onBack: () -> Unit, onAdd: () -> Unit) {
    val viewModel: RecurringViewModel = viewModel(factory = RecurringViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editedId by rememberSaveable { mutableStateOf<Long?>(null) }

    Screen(
        stringResource(R.string.recurring_title), onBack,
        onAdd = onAdd, addLabel = stringResource(R.string.add_transaction)
    ) { padding ->
        val current = state ?: return@Screen
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (current.rules.isEmpty()) {
                item {
                    EmptyState(
                        R.drawable.ic_repeat,
                        stringResource(R.string.no_recurring_title),
                        stringResource(R.string.no_recurring_text)
                    )
                }
            }
            items(current.rules, key = { it.id }) { rule ->
                RuleCard(rule, current.currency, { editedId = rule.id }, { viewModel.setPaused(rule, !it) })
            }
        }

        current.rules.find { it.id == editedId }?.let { rule ->
            RuleDialog(
                rule, current.currency,
                onDismiss = { editedId = null },
                onSave = { title, amount -> viewModel.edit(rule, title, amount) },
                onDelete = { viewModel.delete(rule) }
            )
        }
    }
}

@Composable
private fun titleOf(rule: RecurringTransaction) =
    if (rule.title.isBlank()) stringResource(labelOf(rule.type)) else rule.title

@Composable
private fun RuleCard(
    rule: RecurringTransaction,
    currency: String,
    onClick: () -> Unit,
    onActive: (Boolean) -> Unit
) = AppCard(onClick = onClick) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        TypeIcon(rule.type)
        Column(Modifier.weight(1f)) {
            Text(titleOf(rule), style = MaterialTheme.typography.titleMedium)
            Text(formatMoney(rule.amount, currency))
            val details = listOf(LocalContext.current.categoryLabel(rule.category), stringResource(labelOf(rule.frequency)))
            Text(
                details.filter { it.isNotEmpty() }.joinToString(" · "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                if (rule.isPaused) stringResource(R.string.paused)
                else stringResource(R.string.next_date, formatDate(Recurrence.nextDate(rule))),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        val label = stringResource(R.string.active)
        Switch(!rule.isPaused, onActive, Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun RuleDialog(
    rule: RecurringTransaction,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (title: String, amount: String) -> Boolean,
    onDelete: () -> Unit
) {
    val shownTitle = titleOf(rule)
    var title by rememberSaveable { mutableStateOf(shownTitle) }
    var amount by rememberSaveable { mutableStateOf(plainAmount(rule.amount)) }
    var isInvalid by rememberSaveable { mutableStateOf(false) }
    FormDialog(
        stringResource(R.string.edit_recurring),
        onDismiss,
        onSave = { onSave(title, amount).also { isInvalid = !it } },
        onDelete
    ) {
        TextEntry(stringResource(R.string.field_title), title, { title = it; isInvalid = false })
        AmountEntry(
            stringResource(R.string.amount), amount, { amount = it; isInvalid = false }, currency = currency,
            error = if (isInvalid) stringResource(R.string.title_amount_invalid) else null
        )
        Text(stringResource(R.string.edit_recurring_text), style = MaterialTheme.typography.bodySmall)
    }
}
