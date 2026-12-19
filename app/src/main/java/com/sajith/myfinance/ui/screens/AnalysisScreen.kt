package com.sajith.myfinance.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.MonthTotals
import com.sajith.myfinance.domain.TimeFrame
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.models.CategorySummary
import com.sajith.myfinance.ui.CategoryAnalysisViewModel
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.components.AppCard
import com.sajith.myfinance.ui.components.EmptyState
import com.sajith.myfinance.ui.components.FittingText
import com.sajith.myfinance.ui.components.MeterBar
import com.sajith.myfinance.ui.components.Screen
import com.sajith.myfinance.ui.components.SectionTitle
import com.sajith.myfinance.ui.components.listPadding
import com.sajith.myfinance.ui.labelOf
import com.sajith.myfinance.ui.money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Where the money goes: income against expenses month by month, and expenses by category. */
@Composable
fun AnalysisScreen() {
    val viewModel: CategoryAnalysisViewModel = viewModel(factory = CategoryAnalysisViewModel.Factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val timeFrame by viewModel.timeFrame.collectAsStateWithLifecycle()

    Screen(stringResource(R.string.analysis)) { padding ->
        val current = state ?: return@Screen
        LazyColumn(contentPadding = listPadding(padding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (current.months.any { it.income > 0 || it.expenses > 0 }) {
                item("months") { MonthsCard(current.months, current.currency) }
            }
            item("filter") {
                Column {
                    SectionTitle(stringResource(R.string.spending_by_category))
                    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                        TimeFrame.entries.forEach { frame ->
                            FilterChip(
                                selected = frame == timeFrame,
                                onClick = { viewModel.setTimeFrame(frame) },
                                label = { Text(stringResource(labelOf(frame))) }
                            )
                        }
                    }
                    Text(
                        stringResource(
                            R.string.total_expenses, formatMoney(current.totalExpenses, current.currency)
                        ),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            if (current.categories.isEmpty()) {
                item("empty") {
                    EmptyState(
                        R.drawable.ic_analysis,
                        stringResource(R.string.no_expenses_title),
                        stringResource(R.string.no_expenses_text)
                    )
                }
            }
            items(current.categories, key = { it.name }) { CategoryBar(it, current.currency) }
        }
    }
}

/** One bar per category, all on the same scale, so they can be compared. */
@Composable
private fun CategoryBar(category: CategorySummary, currency: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(LocalContext.current.categoryLabel(category.name), Modifier.weight(1f))
            Text(formatMoney(category.amount, currency))
            Text(
                String.format(Locale.getDefault(), "%.1f%%", category.percentage),
                Modifier.width(56.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End
            )
        }
        MeterBar((category.percentage / 100).toFloat(), color = MaterialTheme.money.chartExpense)
    }
}

/** Income and expenses side by side for each month. Tapping a month shows its exact amounts. */
@Composable
private fun MonthsCard(months: List<MonthTotals>, currency: String) {
    val thisMonth = months.last().start
    var selected by rememberSaveable(thisMonth) { mutableLongStateOf(thisMonth) }
    val month = months.find { it.start == selected } ?: months.last()
    val fullName = remember { SimpleDateFormat("LLLL yyyy", Locale.getDefault()) }
    val max = months.maxOf { maxOf(it.income, it.expenses) }

    AppCard {
        Text(stringResource(R.string.last_six_months), style = MaterialTheme.typography.titleMedium)
        // The amounts of the chosen month. These rows are also the chart's legend.
        Text(
            fullName.format(Date(month.start)),
            Modifier.padding(top = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
        LegendRow(
            MaterialTheme.money.chartIncome, stringResource(R.string.income), formatMoney(month.income, currency)
        )
        LegendRow(
            MaterialTheme.money.chartExpense, stringResource(R.string.expenses), formatMoney(month.expenses, currency)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) {
            months.forEach { entry ->
                MonthBars(
                    entry, max, currency, fullName.format(Date(entry.start)), entry == month,
                    onClick = { selected = entry.start },
                    Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MonthBars(
    month: MonthTotals,
    max: Double,
    currency: String,
    fullName: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val shortName = remember { SimpleDateFormat("LLL", Locale.getDefault()) }.format(Date(month.start))
    val description = "$fullName. " +
        "${stringResource(R.string.income)} ${formatMoney(month.income, currency)}. " +
        "${stringResource(R.string.expenses)} ${formatMoney(month.expenses, currency)}"
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .clickable(onClick = onClick)
            // Screen readers hear the month with its amounts instead of just "Dec"
            .clearAndSetSemantics {
                contentDescription = description
                selected = isSelected
                onClick { onClick(); true }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier
                .height(140.dp)
                .padding(top = 8.dp),
            Arrangement.spacedBy(2.dp),
            Alignment.Bottom
        ) {
            Bar((month.income / max).toFloat(), MaterialTheme.money.chartIncome)
            Bar((month.expenses / max).toFloat(), MaterialTheme.money.chartExpense)
        }
        HorizontalDivider()
        FittingText(
            shortName,
            MaterialTheme.typography.labelMedium,
            Modifier.padding(vertical = 4.dp),
            fontWeight = if (isSelected) FontWeight.Bold else null
        )
    }
}

@Composable
private fun Bar(fraction: Float, color: Color) = Box(
    Modifier
        .width(14.dp)
        .fillMaxHeight(fraction.coerceIn(0f, 1f))
        .background(color, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
)

@Composable
private fun LegendRow(color: Color, name: String, amount: String) = Row(
    Modifier
        .fillMaxWidth()
        .padding(top = 4.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically
) {
    Box(
        Modifier
            .size(12.dp)
            .background(color, RoundedCornerShape(3.dp))
    )
    Text(name, Modifier.weight(1f))
    Text(amount, fontWeight = FontWeight.SemiBold)
}
