package com.sajith.myfinance.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.R
import com.sajith.myfinance.background.Notifications
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.ui.HomeUiState
import com.sajith.myfinance.ui.HomeViewModel
import com.sajith.myfinance.ui.QuickAddViewModel
import com.sajith.myfinance.ui.UiMessage
import com.sajith.myfinance.ui.UpdateViewModel
import com.sajith.myfinance.ui.accountLabel
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.components.AmountEntry
import com.sajith.myfinance.ui.components.AppCard
import com.sajith.myfinance.ui.components.BudgetMeter
import com.sajith.myfinance.ui.components.EmptyState
import com.sajith.myfinance.ui.components.LocalMessages
import com.sajith.myfinance.ui.components.OnEvent
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.TransactionItem
import com.sajith.myfinance.ui.components.formatDate
import com.sajith.myfinance.ui.components.listPadding
import com.sajith.myfinance.ui.components.openDownloadPage
import kotlinx.coroutines.launch

/** The dashboard: balance, accounts, this month's budget and every transaction by day. */
@Composable
fun HomeScreen(
    showQuickAdd: Boolean,
    onQuickAdd: (Boolean) -> Unit,
    onMoreDetails: (amount: String) -> Unit,
    onSearch: () -> Unit,
    onAccounts: () -> Unit,
    onBudget: () -> Unit,
    onTransaction: (Long) -> Unit
) {
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
    val quickAddViewModel: QuickAddViewModel = viewModel(factory = QuickAddViewModel.Factory)
    val updateViewModel: UpdateViewModel = viewModel(factory = UpdateViewModel.Factory)
    val newVersion by updateViewModel.toAnnounce.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    val context = LocalContext.current

    // Picks up a new month if the app was left open overnight
    LifecycleStartEffect(viewModel) {
        viewModel.refresh()
        onStopOrDispose { }
    }
    OnEvent(viewModel.budgetNotices) { Notifications(context).showBudgetNotice(it) }
    OnEvent(quickAddViewModel.events) { event ->
        when (event) {
            is QuickAddViewModel.Event.Added -> {
                val added = event.transaction
                val amount = formatMoney(added.amount, viewModel.uiState.value?.currency.orEmpty())
                messages.show(
                    context.getString(R.string.quick_add_added, context.categoryLabel(added.category), amount),
                    context.getString(R.string.undo)
                ) { quickAddViewModel.undo(added) }
            }
            QuickAddViewModel.Event.Failed -> messages.show(UiMessage(R.string.save_failed))
        }
    }

    Screen(
        title = stringResource(R.string.app_name),
        onAdd = { onQuickAdd(true) },
        addLabel = stringResource(R.string.quick_add_title),
        actions = {
            IconButton(onSearch) { Icon(Icons.Filled.Search, stringResource(R.string.search_title)) }
        }
    ) { padding ->
        val current = state ?: return@Screen
        // Grouped here, so each day's heading is worked out only when the list changes
        val days = remember(current.transactions) { current.transactions.groupBy { formatDate(it.date) } }
        val accounts = current.accounts.map { it.account }
        LazyColumn(contentPadding = listPadding(padding)) {
            newVersion?.let { version ->
                item("update") {
                    UpdateCard(version, { openDownloadPage(context, messages) }, updateViewModel::dismiss)
                }
            }
            item("summary") { Summary(current, onAccounts, onBudget) }
            if (current.transactions.isEmpty()) {
                item("empty") {
                    EmptyState(
                        R.drawable.ic_wallet,
                        stringResource(R.string.no_transactions_title),
                        stringResource(R.string.no_transactions_text),
                        actionLabel = stringResource(R.string.add_first_expense),
                        onAction = { onQuickAdd(true) }
                    )
                }
            }
            days.forEach { (day, transactions) ->
                item("day $day") {
                    Text(
                        day,
                        Modifier
                            .padding(top = 16.dp, bottom = 4.dp)
                            .semantics { heading() },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                items(transactions, key = { it.id }) { transaction ->
                    TransactionItem(
                        transaction,
                        current.currency,
                        accounts,
                        onClick = { onTransaction(transaction.id) },
                        onDelete = {
                            viewModel.deleteTransaction(transaction.id)
                            messages.showDeleted(transaction)
                        },
                        modifier = Modifier.animateItem(),
                        showDate = false
                    )
                }
            }
        }
        if (showQuickAdd) {
            QuickAddSheet(
                quickAddViewModel, accounts, current.currency, onClose = { onQuickAdd(false) }, onMoreDetails
            )
        }
    }
}

/** Tells the user there's a newer version of the app. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateCard(version: String, onDownload: () -> Unit, onDismiss: () -> Unit) =
    AppCard(Modifier.padding(bottom = 12.dp)) {
        Text(stringResource(R.string.update_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.update_text, version),
            Modifier.padding(top = 4.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(Modifier.align(Alignment.End)) {
            TextButton(onDismiss) { Text(stringResource(R.string.update_later)) }
            TextButton(onDownload) { Text(stringResource(R.string.update_download)) }
        }
    }

@Composable
private fun Summary(state: HomeUiState, onAccounts: () -> Unit, onBudget: () -> Unit) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppCard(onClick = onAccounts) {
            Text(stringResource(R.string.current_balance), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                formatMoney(state.balance, state.currency),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineLarge
            )
            // With only one account, it would just repeat the balance
            if (state.accounts.size > 1) {
                state.accounts.forEach { (account, balance) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        Arrangement.SpaceBetween
                    ) {
                        Text(context.accountLabel(account), Modifier.weight(1f))
                        Text(formatMoney(balance, state.currency))
                    }
                }
            }
        }
        AppCard(onClick = onBudget) {
            Text(
                stringResource(R.string.monthly_budget),
                Modifier.padding(bottom = 8.dp),
                style = MaterialTheme.typography.titleMedium
            )
            if (state.budget != null) {
                BudgetMeter(state.budget, state.currency)
            } else {
                Text(stringResource(R.string.no_budget_set), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The fastest way to add an expense: type an amount, then tap a category to save it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun QuickAddSheet(
    viewModel: QuickAddViewModel,
    accounts: List<Account>,
    currency: String,
    onClose: () -> Unit,
    onMoreDetails: (amount: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var amount by rememberSaveable { mutableStateOf("") }
    var isInvalid by rememberSaveable { mutableStateOf(false) }
    var accountId by rememberSaveable { mutableLongStateOf(Account.DEFAULT_ID) }
    // The sheet takes a moment to close; this stops a second tap saving the expense twice
    var isClosing by remember { mutableStateOf(false) }

    fun close(then: () -> Unit = {}) {
        isClosing = true
        scope.launch { sheetState.hide() }.invokeOnCompletion { onClose(); then() }
    }

    ModalBottomSheet(onClose, sheetState = sheetState) {
        // Only the first list: the buttons mustn't move around while the sheet is open
        val latest by viewModel.categories.collectAsStateWithLifecycle()
        val categories = remember(latest != null) { latest.orEmpty() }
        val focus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        // Android ignores a request for the keyboard until the sheet's window is in front
        val isInFront = LocalWindowInfo.current.isWindowFocused
        LaunchedEffect(isInFront) {
            if (isInFront) {
                focus.requestFocus()
                keyboard?.show()
            }
        }

        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding()
                .imePadding(),
            Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.quick_add_title), style = MaterialTheme.typography.titleLarge)
            AmountEntry(
                stringResource(R.string.amount),
                amount,
                { amount = it; isInvalid = false },
                Modifier.focusRequester(focus),
                currency = currency,
                error = if (isInvalid) stringResource(R.string.amount_above_zero) else null
            )
            if (accounts.size > 1) {
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    accounts.forEach { account ->
                        FilterChip(
                            selected = account.id == accountId,
                            onClick = { accountId = account.id },
                            label = { Text(context.accountLabel(account)) }
                        )
                    }
                }
            }
            Text(
                stringResource(R.string.quick_add_pick_category),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { category ->
                    SuggestionChip(
                        onClick = {
                            if (isClosing) return@SuggestionChip
                            if (viewModel.save(amount, category, accountId)) close() else isInvalid = true
                        },
                        label = {
                            Text(context.categoryLabel(category), style = MaterialTheme.typography.bodyLarge)
                        }
                    )
                }
            }
            TextButton(
                { if (!isClosing) close { onMoreDetails(amount) } },
                Modifier.align(Alignment.End)
            ) { Text(stringResource(R.string.quick_add_more_details)) }
        }
    }
}
