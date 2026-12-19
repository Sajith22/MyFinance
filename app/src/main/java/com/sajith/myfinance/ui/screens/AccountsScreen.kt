package com.sajith.myfinance.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.domain.plainAmount
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.AccountType
import com.sajith.myfinance.ui.AccountsViewModel
import com.sajith.myfinance.ui.accountLabel
import com.sajith.myfinance.ui.components.AppCard
import com.sajith.myfinance.ui.components.Dropdown
import com.sajith.myfinance.ui.components.FormDialog
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.ShowMessages
import com.sajith.myfinance.ui.components.TextEntry
import com.sajith.myfinance.ui.components.listPadding
import com.sajith.myfinance.ui.labelOf

// Stands for "a new one" where the id of what's being edited is kept
private const val NEW = 0L

/** The places the user keeps money, with what's in each. */
@Composable
fun AccountsScreen(onBack: () -> Unit, onTransfer: () -> Unit) {
    val viewModel: AccountsViewModel = viewModel(factory = AccountsViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editedId by rememberSaveable { mutableStateOf<Long?>(null) }
    ShowMessages(viewModel.messages)

    Screen(
        stringResource(R.string.accounts), onBack,
        onAdd = { editedId = NEW }, addLabel = stringResource(R.string.add_account)
    ) { padding ->
        val current = state ?: return@Screen
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item("total") {
                Text(stringResource(R.string.current_balance), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    formatMoney(current.total, current.currency),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            items(current.accounts, key = { it.account.id }) { (account, balance) ->
                AppCard(onClick = { editedId = account.id }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(context.accountLabel(account), style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(labelOf(account.type)),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(formatMoney(balance, current.currency), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            if (current.accounts.size > 1) {
                item("transfer") {
                    OutlinedButton(onTransfer) {
                        Icon(painterResource(R.drawable.ic_transfer), null)
                        Text("  " + stringResource(R.string.transfer_money))
                    }
                }
            }
        }

        val edited = current.accounts.find { it.account.id == editedId }?.account
        if (edited != null || editedId == NEW) {
            AccountDialog(
                edited,
                onDismiss = { editedId = null },
                onSave = { name, type, opening -> viewModel.save(edited, name, type, opening) },
                onDelete = if (edited != null && edited.id != Account.DEFAULT_ID) ({ viewModel.delete(edited) }) else null
            )
        }
    }
}

@Composable
private fun AccountDialog(
    account: Account?,
    onDismiss: () -> Unit,
    onSave: (name: String, type: AccountType, opening: String) -> Boolean,
    onDelete: (() -> Unit)?
) {
    val shownName = account?.let(LocalContext.current::accountLabel).orEmpty()
    var name by rememberSaveable { mutableStateOf(shownName) }
    var type by rememberSaveable { mutableStateOf(account?.type ?: AccountType.BANK) }
    var opening by rememberSaveable {
        mutableStateOf(account?.openingBalance?.takeIf { it != 0.0 }?.let(::plainAmount).orEmpty())
    }
    var isInvalid by rememberSaveable { mutableStateOf(false) }
    FormDialog(
        stringResource(if (account == null) R.string.add_account else R.string.edit_account),
        onDismiss,
        onSave = {
            // Left unchanged, "Cash" keeps its stored name, so it still follows the language
            val newName = if (account != null && name == shownName) account.name else name
            onSave(newName, type, opening).also { isInvalid = !it }
        },
        onDelete
    ) {
        TextEntry(stringResource(R.string.name), name, { name = it; isInvalid = false })
        Dropdown(
            stringResource(R.string.filter_type), AccountType.entries, type,
            { stringResource(labelOf(it)) }, { type = it }
        )
        // A plain keyboard, because a decimal one has no minus sign on some phones
        OutlinedTextField(
            value = opening,
            onValueChange = { opening = it; isInvalid = false },
            label = { Text(stringResource(R.string.opening_balance)) },
            supportingText = {
                Text(stringResource(if (isInvalid) R.string.account_invalid else R.string.opening_balance_text))
            },
            isError = isInvalid,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
        )
    }
}
