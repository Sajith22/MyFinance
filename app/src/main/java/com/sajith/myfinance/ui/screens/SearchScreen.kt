package com.sajith.myfinance.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.TimeFrame
import com.sajith.myfinance.domain.TransactionFilter
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.domain.plainAmount
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.ui.SearchUiState
import com.sajith.myfinance.ui.SearchViewModel
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.components.AmountEntry
import com.sajith.myfinance.ui.components.ChoiceDialog
import com.sajith.myfinance.ui.components.DateRangeDialog
import com.sajith.myfinance.ui.components.EmptyState
import com.sajith.myfinance.ui.components.FormDialog
import com.sajith.myfinance.ui.components.LocalMessages
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.TransactionItem
import com.sajith.myfinance.ui.components.formatDate
import com.sajith.myfinance.ui.components.listPadding
import com.sajith.myfinance.ui.labelOf

private enum class OpenFilter { TYPE, CATEGORY, DATE, CUSTOM_DATES, AMOUNT }

/** Finds transactions by text, type, category, date and amount. */
@Composable
fun SearchScreen(onBack: () -> Unit, onTransaction: (Long) -> Unit) {
    val viewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    var open by rememberSaveable { mutableStateOf<OpenFilter?>(null) }

    Screen(stringResource(R.string.search_title), onBack) { padding ->
        val current = state ?: return@Screen
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            // Held here as well: what's typed must show at once, not after the search has run
            var query by rememberSaveable { mutableStateOf(current.filter.query) }
            fun search(text: String) {
                query = text
                viewModel.setQuery(text)
            }
            OutlinedTextField(
                value = query,
                onValueChange = ::search,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton({ search("") }) { Icon(Icons.Filled.Clear, stringResource(R.string.filter_clear)) }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
            )
            FilterChips(current, onOpen = { open = it }, onClear = { query = ""; viewModel.clearFilters() })
            Text(
                stringResource(
                    R.string.search_summary,
                    pluralStringResource(R.plurals.search_count, current.results.size, current.results.size),
                    formatMoney(current.totalExpenses, current.currency),
                    formatMoney(current.totalIncome, current.currency)
                ),
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            LazyColumn(
                contentPadding = listPadding(PaddingValues(bottom = padding.calculateBottomPadding()))
            ) {
                if (current.results.isEmpty()) {
                    item {
                        EmptyState(
                            R.drawable.ic_category,
                            stringResource(R.string.search_no_results),
                            stringResource(R.string.search_no_results_text)
                        )
                    }
                }
                items(current.results, key = { it.id }) { transaction ->
                    TransactionItem(
                        transaction,
                        current.currency,
                        current.accounts,
                        onClick = { onTransaction(transaction.id) },
                        onDelete = {
                            viewModel.deleteTransaction(transaction.id)
                            messages.showDeleted(transaction)
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
        FilterDialogs(open, current, viewModel, onOpen = { open = it })
    }
}

@Composable
private fun FilterChips(state: SearchUiState, onOpen: (OpenFilter) -> Unit, onClear: () -> Unit) {
    val context = LocalContext.current
    val filter = state.filter
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically
    ) {
        Chip(R.string.filter_type, filter.type?.let { stringResource(labelOf(it)) }) { onOpen(OpenFilter.TYPE) }
        Chip(
            R.string.filter_category,
            filter.categories.takeIf { it.isNotEmpty() }?.joinToString { context.categoryLabel(it) }
        ) { onOpen(OpenFilter.CATEGORY) }
        Chip(R.string.filter_date, datesLabel(filter)) { onOpen(OpenFilter.DATE) }
        Chip(R.string.filter_amount, amountsLabel(filter)) { onOpen(OpenFilter.AMOUNT) }
        if (filter.isActive) TextButton(onClear) { Text(stringResource(R.string.filter_clear)) }
    }
}

/** Shows the chosen [value] and highlights the chip, or just the filter's name when nothing is chosen. */
@Composable
private fun Chip(@StringRes name: Int, value: String?, onClick: () -> Unit) = FilterChip(
    selected = value != null,
    onClick = onClick,
    label = {
        Text(
            value ?: stringResource(name),
            Modifier.widthIn(max = 220.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
)

@Composable
private fun datesLabel(filter: TransactionFilter): String? {
    val dates = filter.customDates
        ?: return if (filter.timeFrame == TimeFrame.ALL_TIME) null else stringResource(labelOf(filter.timeFrame))
    val first = formatDate(dates.startMillis)
    val last = formatDate(dates.endMillis - 1)
    return if (first == last) first else stringResource(R.string.range, first, last)
}

@Composable
private fun amountsLabel(filter: TransactionFilter): String? {
    val min = filter.minAmount?.let(::plainAmount)
    val max = filter.maxAmount?.let(::plainAmount)
    return when {
        min != null && max != null -> stringResource(R.string.range, min, max)
        min != null -> stringResource(R.string.amount_at_least, min)
        max != null -> stringResource(R.string.amount_at_most, max)
        else -> null
    }
}

@Composable
private fun FilterDialogs(
    open: OpenFilter?,
    state: SearchUiState,
    viewModel: SearchViewModel,
    onOpen: (OpenFilter?) -> Unit
) {
    val filter = state.filter
    val close = { onOpen(null) }
    when (open) {
        null -> {}
        OpenFilter.TYPE -> ChoiceDialog(
            stringResource(R.string.filter_type),
            listOf(null) + TransactionType.entries,
            filter.type,
            { stringResource(it?.let(::labelOf) ?: R.string.filter_any) },
            close,
            viewModel::setType
        )
        OpenFilter.CATEGORY -> CategoriesDialog(state, close, viewModel::setCategories)
        OpenFilter.DATE -> ChoiceDialog(
            stringResource(R.string.filter_date),
            // Null stands for the user's own dates
            TimeFrame.entries + null,
            filter.timeFrame.takeIf { filter.customDates == null },
            { stringResource(it?.let(::labelOf) ?: R.string.filter_custom_dates) },
            close
        ) { if (it != null) viewModel.setTimeFrame(it) else onOpen(OpenFilter.CUSTOM_DATES) }
        OpenFilter.CUSTOM_DATES -> DateRangeDialog(close, viewModel::setCustomDates)
        OpenFilter.AMOUNT -> AmountsDialog(filter, close, viewModel::setAmounts)
    }
}

@Composable
private fun CategoriesDialog(state: SearchUiState, onDismiss: () -> Unit, onApply: (Set<String>) -> Unit) {
    val context = LocalContext.current
    var chosen by remember { mutableStateOf(state.filter.categories) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.filter_category)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                state.categories.forEach { category ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(category in chosen, role = Role.Checkbox) { isOn ->
                                chosen = if (isOn) chosen + category else chosen - category
                            },
                        Arrangement.spacedBy(12.dp),
                        Alignment.CenterVertically
                    ) {
                        Checkbox(category in chosen, onCheckedChange = null)
                        Text(context.categoryLabel(category))
                    }
                }
            }
        },
        confirmButton = { TextButton({ onDismiss(); onApply(chosen) }) { Text(stringResource(R.string.apply)) } },
        dismissButton = {
            TextButton({ onDismiss(); onApply(emptySet()) }) { Text(stringResource(R.string.filter_any)) }
        }
    )
}

@Composable
private fun AmountsDialog(
    filter: TransactionFilter,
    onDismiss: () -> Unit,
    onApply: (min: String, max: String) -> Boolean
) {
    var min by rememberSaveable { mutableStateOf(filter.minAmount?.let(::plainAmount).orEmpty()) }
    var max by rememberSaveable { mutableStateOf(filter.maxAmount?.let(::plainAmount).orEmpty()) }
    var isInvalid by rememberSaveable { mutableStateOf(false) }
    FormDialog(
        stringResource(R.string.filter_amount),
        onDismiss,
        onSave = { onApply(min, max).also { isInvalid = !it } }
    ) {
        AmountEntry(
            stringResource(R.string.amount_min), min, { min = it; isInvalid = false }, imeAction = ImeAction.Next
        )
        AmountEntry(
            stringResource(R.string.amount_max),
            max,
            { max = it; isInvalid = false },
            error = if (isInvalid) stringResource(R.string.amount_range_invalid) else null
        )
    }
}
