package com.sajith.myfinance.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.domain.plainAmount
import com.sajith.myfinance.ui.BudgetViewModel
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.components.AmountEntry
import com.sajith.myfinance.ui.components.AppCard
import com.sajith.myfinance.ui.components.BudgetMeter
import com.sajith.myfinance.ui.components.Dropdown
import com.sajith.myfinance.ui.components.FormDialog
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.SectionTitle
import com.sajith.myfinance.ui.components.listPadding

/** This month's budget, for everything together and for single categories. Tap one to change it. */
@Composable
fun BudgetScreen() {
    val viewModel: BudgetViewModel = viewModel(factory = BudgetViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editsMonthly by rememberSaveable { mutableStateOf(false) }
    var editedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var addsCategory by rememberSaveable { mutableStateOf(false) }

    Screen(stringResource(R.string.budget)) { padding ->
        val current = state ?: return@Screen
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item("monthly") {
                AppCard(onClick = { editsMonthly = true }) {
                    Text(
                        stringResource(R.string.monthly_budget),
                        Modifier.padding(bottom = 8.dp),
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (current.monthly != null) {
                        BudgetMeter(current.monthly, current.currency)
                    } else {
                        Text(
                            stringResource(
                                R.string.spent_this_month, formatMoney(current.spentThisMonth, current.currency)
                            )
                        )
                        Text(
                            stringResource(R.string.tap_to_set_budget),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            item("title") {
                SectionTitle(stringResource(R.string.category_budgets))
                if (current.byCategory.isEmpty()) {
                    Text(
                        stringResource(R.string.category_budgets_text),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(current.byCategory.toList(), key = { (category, _) -> category }) { (category, status) ->
                AppCard(onClick = { editedCategory = category }) {
                    Text(
                        context.categoryLabel(category),
                        Modifier.padding(bottom = 8.dp),
                        style = MaterialTheme.typography.titleSmall
                    )
                    BudgetMeter(status, current.currency)
                }
            }
            if (current.otherCategories.isNotEmpty()) {
                item("add") {
                    OutlinedButton({ addsCategory = true }) { Text(stringResource(R.string.add_category_budget)) }
                }
            }
        }

        if (editsMonthly) {
            BudgetDialog(
                title = stringResource(R.string.monthly_budget),
                currency = current.currency,
                budget = current.monthly?.budget,
                onDismiss = { editsMonthly = false },
                onSave = { _, amount -> viewModel.setMonthlyBudget(amount) }
            )
        }
        editedCategory?.let { category ->
            BudgetDialog(
                title = context.categoryLabel(category),
                currency = current.currency,
                budget = current.byCategory[category]?.budget,
                onDismiss = { editedCategory = null },
                onSave = { _, amount -> viewModel.setCategoryBudget(category, amount) }
            )
        }
        if (addsCategory) {
            BudgetDialog(
                title = stringResource(R.string.add_category_budget),
                currency = current.currency,
                budget = null,
                categories = current.otherCategories,
                onDismiss = { addsCategory = false },
                onSave = { category, amount ->
                    category != null && amount.isNotBlank() && viewModel.setCategoryBudget(category, amount)
                }
            )
        }
    }
}

@Composable
private fun BudgetDialog(
    title: String,
    currency: String,
    /** The budget so far, or null if there isn't one yet. */
    budget: Double?,
    onDismiss: () -> Unit,
    /** A blank amount removes the budget. Returns false if the amount isn't valid. */
    onSave: (category: String?, amount: String) -> Boolean,
    /** Set when the user still has to choose the category. */
    categories: List<String>? = null
) {
    val context = LocalContext.current
    var amount by rememberSaveable { mutableStateOf(budget?.let(::plainAmount).orEmpty()) }
    var category by rememberSaveable { mutableStateOf(categories?.firstOrNull()) }
    var isInvalid by rememberSaveable { mutableStateOf(false) }
    val remove: () -> Unit = { onSave(category, "") }
    FormDialog(
        title,
        onDismiss,
        onSave = { onSave(category, amount).also { isInvalid = !it } },
        onDelete = remove.takeIf { budget != null }
    ) {
        if (categories != null) {
            Dropdown(
                stringResource(R.string.filter_category), categories, category,
                { context.categoryLabel(it) }, { category = it }
            )
        }
        AmountEntry(
            stringResource(R.string.amount_per_month),
            amount,
            { amount = it; isInvalid = false },
            currency = currency,
            error = if (isInvalid) stringResource(R.string.amount_above_zero) else null
        )
    }
}
