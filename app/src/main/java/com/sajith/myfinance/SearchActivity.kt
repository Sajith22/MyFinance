package com.sajith.myfinance

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.util.Pair
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.sajith.myfinance.adapters.TransactionAdapter
import com.sajith.myfinance.domain.DateRange
import com.sajith.myfinance.domain.TimeFrame
import com.sajith.myfinance.domain.TransactionFilter
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.ui.AddTransactionViewModel
import com.sajith.myfinance.ui.SearchUiState
import com.sajith.myfinance.ui.SearchViewModel
import com.sajith.myfinance.ui.collectWhileStarted
import com.sajith.myfinance.ui.confirmDeleteTransaction
import com.sajith.myfinance.ui.fitSystemBars
import kotlinx.coroutines.flow.filterNotNull
import java.text.DateFormat
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Date
import java.util.Locale

/** Finds transactions by text, type, category, date and amount. */
class SearchActivity : AppCompatActivity() {

    private val viewModel: SearchViewModel by viewModels { SearchViewModel.Factory }

    private val transactionAdapter = TransactionAdapter(
        emptyList(),
        onItemClick = { },
        onDeleteClick = { transaction ->
            confirmDeleteTransaction { viewModel.deleteTransaction(transaction.id) }
        },
        onEditClick = { transaction ->
            startActivity(
                Intent(this, AddTransactionActivity::class.java)
                    .putExtra(AddTransactionViewModel.EXTRA_TRANSACTION_ID, transaction.id)
            )
        }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search)
        fitSystemBars(hasBottomMenu = false)

        setSupportActionBar(findViewById<Toolbar>(R.id.toolbar))
        supportActionBar?.setTitle(R.string.search_title)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewResults)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = transactionAdapter

        val queryInput = findViewById<TextInputEditText>(R.id.editTextSearch)
        queryInput.doAfterTextChanged { viewModel.setQuery(it.toString()) }

        onFilterClick(R.id.chipType) { chooseType(it.filter) }
        onFilterClick(R.id.chipCategory) { chooseCategories(it) }
        onFilterClick(R.id.chipDate) { chooseDates(it.filter) }
        onFilterClick(R.id.chipAmount) { chooseAmounts(it.filter) }
        findViewById<Chip>(R.id.chipClear).setOnClickListener {
            queryInput.text = null
            viewModel.clearFilters()
        }

        // Android reopens the date picker by itself after a rotation; listen to it again
        @Suppress("UNCHECKED_CAST")
        (supportFragmentManager.findFragmentByTag(DATE_PICKER_TAG) as? MaterialDatePicker<Pair<Long, Long>>)
            ?.let { listenTo(it) }

        collectWhileStarted(viewModel.uiState.filterNotNull()) { render(it) }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun onFilterClick(chipId: Int, action: (SearchUiState) -> Unit) {
        findViewById<Chip>(chipId).setOnClickListener { viewModel.uiState.value?.let(action) }
    }

    private fun render(state: SearchUiState) {
        val filter = state.filter
        transactionAdapter.updateTransactions(state.results, state.currency)

        findViewById<TextView>(R.id.textViewSummary).text = getString(
            R.string.search_summary,
            resources.getQuantityString(R.plurals.search_count, state.results.size, state.results.size),
            state.currency + money(state.totalExpenses),
            state.currency + money(state.totalIncome)
        )
        findViewById<TextView>(R.id.textViewNoResults).isVisible = state.results.isEmpty()
        findViewById<Chip>(R.id.chipClear).isVisible = filter.isActive

        showFilter(R.id.chipType, R.string.filter_type, filter.type?.let { getString(labelOf(it)) })
        showFilter(
            R.id.chipCategory,
            R.string.filter_category,
            filter.categories.takeIf { it.isNotEmpty() }?.joinToString()
        )
        showFilter(R.id.chipDate, R.string.filter_date, datesLabel(filter))
        showFilter(R.id.chipAmount, R.string.filter_amount, amountsLabel(filter))
    }

    /** Shows the chosen value on the chip and highlights it, or just its name when nothing is chosen. */
    private fun showFilter(chipId: Int, nameId: Int, value: String?) {
        val chip = findViewById<Chip>(chipId)
        chip.text = value ?: getString(nameId)
        chip.contentDescription = value?.let { "${getString(nameId)}: $it" }
        chip.isSelected = value != null
    }

    private fun labelOf(type: TransactionType) = when (type) {
        TransactionType.INCOME -> R.string.income
        TransactionType.EXPENSE -> R.string.expenses
    }

    private fun datesLabel(filter: TransactionFilter): String? {
        val dates = filter.customDates
            ?: return filter.timeFrame.label.takeIf { filter.timeFrame != TimeFrame.ALL_TIME }
        val format = DateFormat.getDateInstance(DateFormat.MEDIUM)
        val first = format.format(Date(dates.startMillis))
        val last = format.format(Date(dates.endMillis - 1))
        return if (first == last) first else getString(R.string.range, first, last)
    }

    private fun amountsLabel(filter: TransactionFilter): String? {
        val min = filter.minAmount?.let(::plainNumber)
        val max = filter.maxAmount?.let(::plainNumber)
        return when {
            min != null && max != null -> getString(R.string.range, min, max)
            min != null -> getString(R.string.amount_at_least, min)
            max != null -> getString(R.string.amount_at_most, max)
            else -> null
        }
    }

    private fun chooseType(filter: TransactionFilter) {
        val types = listOf(null) + TransactionType.entries
        val labels = types.map { getString(it?.let(::labelOf) ?: R.string.filter_any) }
        AlertDialog.Builder(this)
            .setTitle(R.string.filter_type)
            .setSingleChoiceItems(labels.toTypedArray(), types.indexOf(filter.type)) { dialog, which ->
                viewModel.setType(types[which])
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun chooseCategories(state: SearchUiState) {
        val categories = state.categories
        val chosen = BooleanArray(categories.size) { categories[it] in state.filter.categories }
        AlertDialog.Builder(this)
            .setTitle(R.string.filter_category)
            .setMultiChoiceItems(categories.toTypedArray(), chosen) { _, which, isChecked ->
                chosen[which] = isChecked
            }
            .setPositiveButton(R.string.apply) { _, _ ->
                viewModel.setCategories(categories.filterIndexed { i, _ -> chosen[i] }.toSet())
            }
            .setNeutralButton(R.string.filter_any) { _, _ -> viewModel.setCategories(emptySet()) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun chooseDates(filter: TransactionFilter) {
        val timeFrames = TimeFrame.entries
        val labels = timeFrames.map { it.label } + getString(R.string.filter_custom_dates)
        val current = if (filter.customDates != null) labels.lastIndex else timeFrames.indexOf(filter.timeFrame)
        AlertDialog.Builder(this)
            .setTitle(R.string.filter_date)
            .setSingleChoiceItems(labels.toTypedArray(), current) { dialog, which ->
                if (which < timeFrames.size) viewModel.setTimeFrame(timeFrames[which]) else openDatePicker()
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun openDatePicker() {
        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText(R.string.filter_custom_dates)
            .build()
        listenTo(picker)
        picker.show(supportFragmentManager, DATE_PICKER_TAG)
    }

    private fun listenTo(picker: MaterialDatePicker<Pair<Long, Long>>) {
        picker.addOnPositiveButtonClickListener { days ->
            val first = days.first ?: return@addOnPositiveButtonClickListener
            viewModel.setCustomDates(DateRange.ofPickedDays(first, days.second ?: first))
        }
    }

    private fun chooseAmounts(filter: TransactionFilter) {
        val form = layoutInflater.inflate(R.layout.dialog_amount_range, findViewById(android.R.id.content), false)
        val minInput = form.findViewById<TextInputEditText>(R.id.editTextMinAmount)
        val maxInput = form.findViewById<TextInputEditText>(R.id.editTextMaxAmount)
        minInput.setText(filter.minAmount?.let(::plainNumber))
        maxInput.setText(filter.maxAmount?.let(::plainNumber))

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.filter_amount)
            .setView(form)
            .setPositiveButton(R.string.apply, null)
            .setNeutralButton(R.string.filter_any) { _, _ -> viewModel.setAmounts("", "") }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        // Set here, not above, so the dialog stays open when the amounts don't make sense
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (viewModel.setAmounts(minInput.text.toString(), maxInput.text.toString())) {
                dialog.dismiss()
            } else {
                form.findViewById<TextInputLayout>(R.id.textInputLayoutMaxAmount).error =
                    getString(R.string.amount_range_invalid)
            }
        }
    }

    private fun money(amount: Double) = String.format(Locale.getDefault(), "%.2f", amount)

    /** Without needless decimals, and always with a dot, so the amount fields can read it back. */
    private fun plainNumber(amount: Double) =
        DecimalFormat("0.##", DecimalFormatSymbols(Locale.ROOT)).format(amount)

    private companion object {
        const val DATE_PICKER_TAG = "DatePicker"
    }
}
