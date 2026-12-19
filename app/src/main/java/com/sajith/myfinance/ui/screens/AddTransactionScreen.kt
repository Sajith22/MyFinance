package com.sajith.myfinance.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.Categories
import com.sajith.myfinance.models.Frequency
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.ui.AddTransactionViewModel
import com.sajith.myfinance.ui.accountLabel
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.components.AmountEntry
import com.sajith.myfinance.ui.components.DateButton
import com.sajith.myfinance.ui.components.Dropdown
import com.sajith.myfinance.ui.components.LocalMessages
import com.sajith.myfinance.ui.components.OnEvent
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.TextEntry
import com.sajith.myfinance.ui.labelOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionScreen(onBack: () -> Unit) {
    val viewModel: AddTransactionViewModel = viewModel(factory = AddTransactionViewModel.Factory)
    val form by viewModel.form.collectAsStateWithLifecycle()
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    val context = LocalContext.current

    OnEvent(viewModel.events) { event ->
        when (event) {
            is AddTransactionViewModel.Event.Message -> {
                messages.show(event.message)
                if (event.close) onBack()
            }
            is AddTransactionViewModel.Event.Deleted -> {
                messages.showDeleted(event.transaction)
                onBack()
            }
        }
    }

    Screen(
        title = stringResource(if (viewModel.isEditing) R.string.edit_transaction else R.string.add_transaction),
        onBack = onBack,
        actions = {
            if (viewModel.isEditing) {
                IconButton(viewModel::delete, enabled = !isBusy) {
                    Icon(Icons.Filled.Delete, stringResource(R.string.delete))
                }
            }
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            Arrangement.spacedBy(12.dp)
        ) {
            val types = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                types.forEachIndexed { i, type ->
                    SegmentedButton(
                        selected = form.type == type,
                        onClick = { viewModel.edit { it.copy(type = type) } },
                        shape = SegmentedButtonDefaults.itemShape(i, types.size),
                        icon = {}
                    ) { Text(stringResource(labelOf(type)), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }

            AmountEntry(
                stringResource(R.string.amount),
                form.amount,
                { text -> viewModel.edit { it.copy(amount = text) } },
                imeAction = ImeAction.Next
            )
            val isTransfer = form.type == TransactionType.TRANSFER
            TextEntry(
                stringResource(if (isTransfer) R.string.field_title_optional else R.string.field_title),
                form.title,
                { text -> viewModel.edit { it.copy(title = text) } },
                imeAction = ImeAction.Done
            )

            if (!isTransfer) {
                Dropdown(
                    stringResource(R.string.filter_category),
                    Categories.of(form.type, choices.customCategories),
                    form.category.ifEmpty { null },
                    { context.categoryLabel(it) },
                    { category -> viewModel.edit { it.copy(category = category) } }
                )
            }
            val accounts = choices.accounts
            if (isTransfer || accounts.size > 1) {
                Dropdown(
                    stringResource(if (isTransfer) R.string.from_account else R.string.account),
                    accounts,
                    accounts.find { it.id == form.accountId },
                    { context.accountLabel(it) },
                    { account -> viewModel.edit { it.copy(accountId = account.id) } }
                )
            }
            if (isTransfer) {
                Dropdown(
                    stringResource(R.string.to_account),
                    accounts,
                    accounts.find { it.id == form.toAccountId },
                    { context.accountLabel(it) },
                    { account -> viewModel.edit { it.copy(toAccountId = account.id) } }
                )
                if (accounts.size == 1) Text(stringResource(R.string.transfer_needs_accounts))
            }

            DateButton(
                stringResource(R.string.filter_date),
                form.date,
                { date -> viewModel.edit { it.copy(date = date) } }
            )
            if (!viewModel.isEditing) {
                Dropdown(
                    stringResource(R.string.repeat),
                    listOf<Frequency?>(null) + Frequency.entries,
                    form.repeat,
                    { stringResource(it?.let(::labelOf) ?: R.string.repeat_never) },
                    { repeat -> viewModel.edit { it.copy(repeat = repeat) } },
                    noneLabel = stringResource(R.string.repeat_never)
                )
            }
            Button(viewModel::save, Modifier.fillMaxWidth(), enabled = !isBusy) {
                Text(stringResource(R.string.save))
            }
        }
    }
}
