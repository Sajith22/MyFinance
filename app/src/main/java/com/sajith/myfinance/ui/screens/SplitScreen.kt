package com.sajith.myfinance.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.Repayment
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.models.Person
import com.sajith.myfinance.models.SharedExpense
import com.sajith.myfinance.ui.SplitUiState
import com.sajith.myfinance.ui.SplitViewModel
import com.sajith.myfinance.ui.components.AppCard
import com.sajith.myfinance.ui.components.ConfirmDialog
import com.sajith.myfinance.ui.components.EmptyState
import com.sajith.myfinance.ui.components.FormDialog
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.SectionTitle
import com.sajith.myfinance.ui.components.ShowMessages
import com.sajith.myfinance.ui.components.TextEntry
import com.sajith.myfinance.ui.components.formatDate
import com.sajith.myfinance.ui.components.listPadding
import com.sajith.myfinance.ui.money
import kotlin.math.abs

private const val NEW = -1L

fun Context.personName(id: Long, people: List<Person>): String =
    if (id == Person.ME) getString(R.string.me) else people.find { it.id == id }?.name ?: "?"

/** Costs shared with roommates: who owes whom, and what was shared. */
@Composable
fun SplitScreen(onAdd: () -> Unit) {
    val viewModel: SplitViewModel = viewModel(factory = SplitViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editedPerson by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletedExpense by rememberSaveable { mutableStateOf<Long?>(null) }
    var settled by rememberSaveable { mutableStateOf<Int?>(null) }
    ShowMessages(viewModel.messages)

    val current = state
    Screen(
        stringResource(R.string.split_title),
        // There's no one to share with until someone is added
        onAdd = onAdd.takeIf { !current?.people.isNullOrEmpty() },
        addLabel = stringResource(R.string.add_shared_expense),
        actions = {
            if (current != null && current.repayments.isNotEmpty()) {
                IconButton({ context.shareText(summaryOf(context, current)) }) {
                    Icon(Icons.Filled.Share, stringResource(R.string.share_summary))
                }
            }
        }
    ) { padding ->
        if (current == null) return@Screen
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (current.people.isEmpty()) {
                item("empty") {
                    EmptyState(
                        R.drawable.ic_split,
                        stringResource(R.string.no_people_title),
                        stringResource(R.string.no_people_text),
                        actionLabel = stringResource(R.string.add_person),
                        onAction = { editedPerson = NEW }
                    )
                }
                return@LazyColumn
            }
            item("repayments") { RepaymentsCard(current, onSettle = { settled = it }) }
            item("people title") { SectionTitle(stringResource(R.string.people)) }
            items(current.people, key = { "person ${it.id}" }) { person ->
                PersonRow(person, current) { editedPerson = person.id }
            }
            item("add person") {
                TextButton({ editedPerson = NEW }) { Text(stringResource(R.string.add_person)) }
            }
            item("expenses title") {
                SectionTitle(stringResource(R.string.shared_expenses))
                if (current.expenses.isEmpty()) {
                    Text(
                        stringResource(R.string.no_shared_expenses),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(current.expenses, key = { it.id }) { expense ->
                ExpenseRow(expense, current, onDelete = { deletedExpense = expense.id })
            }
        }

        val person = current.people.find { it.id == editedPerson }
        if (person != null || editedPerson == NEW) {
            PersonDialog(person, { editedPerson = null }, viewModel)
        }
        current.expenses.find { it.id == deletedExpense }?.let { expense ->
            ConfirmDialog(
                stringResource(R.string.delete_shared_title),
                stringResource(
                    if (expense.transactionId != null) R.string.delete_shared_with_own
                    else R.string.delete_shared_text
                ),
                stringResource(R.string.delete),
                onDismiss = { deletedExpense = null }
            ) { viewModel.deleteExpense(expense) }
        }
        settled?.let { current.repayments.getOrNull(it) }?.let { repayment ->
            ConfirmDialog(
                stringResource(R.string.settle_up),
                stringResource(
                    R.string.settle_question,
                    describePaid(context, repayment.from, repayment.to, current.people),
                    formatMoney(repayment.amount, current.currency)
                ),
                stringResource(R.string.settle_confirm),
                onDismiss = { settled = null }
            ) { viewModel.settle(repayment) }
        }
    }
}

@Composable
private fun RepaymentsCard(state: SplitUiState, onSettle: (index: Int) -> Unit) = AppCard {
    Text(stringResource(R.string.who_owes), style = MaterialTheme.typography.titleMedium)
    if (state.repayments.isEmpty()) {
        Text(
            stringResource(R.string.all_settled),
            Modifier.padding(top = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    state.repayments.forEachIndexed { i, repayment ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(describe(LocalContext.current, repayment, state.people))
                Text(formatMoney(repayment.amount, state.currency), fontWeight = FontWeight.Bold)
            }
            TextButton({ onSettle(i) }) { Text(stringResource(R.string.settle_up)) }
        }
    }
}

// Sentences with "you" are separate texts: in many languages they aren't
// just another name put into "X owes Y"
private fun describe(context: Context, repayment: Repayment, people: List<Person>): String {
    val from = context.personName(repayment.from, people)
    val to = context.personName(repayment.to, people)
    return when (Person.ME) {
        repayment.from -> context.getString(R.string.you_owe, to)
        repayment.to -> context.getString(R.string.owes_you, from)
        else -> context.getString(R.string.owes, from, to)
    }
}

private fun describePaid(context: Context, from: Long, to: Long, people: List<Person>): String {
    val fromName = context.personName(from, people)
    val toName = context.personName(to, people)
    return when (Person.ME) {
        from -> context.getString(R.string.you_paid_person, toName)
        to -> context.getString(R.string.person_paid_you, fromName)
        else -> context.getString(R.string.person_paid_person, fromName, toName)
    }
}

@Composable
private fun PersonRow(person: Person, state: SplitUiState, onClick: () -> Unit) = AppCard(onClick = onClick) {
    val balance = state.balances[person.id] ?: 0.0
    val amount = formatMoney(abs(balance), state.currency)
    Text(person.name, style = MaterialTheme.typography.titleMedium)
    Text(
        when {
            balance > 0 -> stringResource(R.string.gets_back, amount)
            balance < 0 -> stringResource(R.string.still_owes, amount)
            else -> stringResource(R.string.settled)
        },
        color = when {
            balance > 0 -> MaterialTheme.money.income
            balance < 0 -> MaterialTheme.money.expense
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    )
}

@Composable
private fun ExpenseRow(expense: SharedExpense, state: SplitUiState, onDelete: () -> Unit) = Row(
    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically
) {
    val context = LocalContext.current
    val shares = state.shares[expense.id].orEmpty()
    Column(Modifier.weight(1f)) {
        Text(
            if (expense.isSettlement) {
                describePaid(context, expense.paidBy, shares.firstOrNull()?.personId ?: Person.ME, state.people)
            } else {
                expense.title
            }
        )
        val paidBy = if (expense.paidBy == Person.ME) {
            stringResource(R.string.paid_by_you)
        } else {
            stringResource(R.string.paid_by, context.personName(expense.paidBy, state.people))
        }
        val names = shares.joinToString { context.personName(it.personId, state.people) }
        Text(
            if (expense.isSettlement) formatDate(expense.date)
            else "${formatDate(expense.date)} · $paidBy · ${stringResource(R.string.shared_by, names)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
    Text(formatMoney(expense.amount, state.currency), fontWeight = FontWeight.SemiBold)
    IconButton(onDelete) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
}

@Composable
private fun PersonDialog(person: Person?, onDismiss: () -> Unit, viewModel: SplitViewModel) {
    var name by rememberSaveable { mutableStateOf(person?.name.orEmpty()) }
    var isInvalid by rememberSaveable { mutableStateOf(false) }
    val delete: (() -> Unit)? = person?.let { { viewModel.deletePerson(it) } }
    FormDialog(
        stringResource(if (person == null) R.string.add_person else R.string.edit_person),
        onDismiss,
        onSave = { viewModel.savePerson(person, name).also { isInvalid = !it } },
        onDelete = delete
    ) {
        TextEntry(
            stringResource(R.string.name), name, { name = it; isInvalid = false },
            error = if (isInvalid) stringResource(R.string.name_invalid) else null,
            imeAction = ImeAction.Done
        )
    }
}

/** The repayments as a message to send to the others. There, "you" would mean the wrong person. */
private fun summaryOf(context: Context, state: SplitUiState): String {
    fun name(id: Long) =
        if (id == Person.ME) context.getString(R.string.share_me) else context.personName(id, state.people)

    val lines = state.repayments.map {
        context.getString(R.string.share_line, name(it.from), name(it.to), formatMoney(it.amount, state.currency))
    }
    return (listOf(context.getString(R.string.share_summary_title)) + lines).joinToString("\n")
}

private fun Context.shareText(text: String) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(intent, getString(R.string.share_summary)))
}
