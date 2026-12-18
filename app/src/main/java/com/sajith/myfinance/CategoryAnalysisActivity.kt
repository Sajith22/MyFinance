package com.sajith.myfinance

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.sajith.myfinance.adapters.CategoryAdapter
import com.sajith.myfinance.domain.TimeFrame
import com.sajith.myfinance.ui.CategoryAnalysisViewModel
import com.sajith.myfinance.ui.collectWhileStarted
import kotlinx.coroutines.flow.filterNotNull

class CategoryAnalysisActivity : BaseNavigationActivity() {

    private val viewModel: CategoryAnalysisViewModel by viewModels { CategoryAnalysisViewModel.Factory }
    private val categoryAdapter = CategoryAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_category_analysis)

        // Enable up navigation
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewCategories)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = categoryAdapter

        setupTimeFrameSpinner()

        collectWhileStarted(viewModel.uiState.filterNotNull()) { state ->
            findViewById<TextView>(R.id.textViewTotalExpenses).text =
                "Total Expenses: ${state.currency}${state.totalExpenses.format(2)}"
            categoryAdapter.updateCategories(state.categories, state.currency)
        }

        // Setup navigation with analysis tab selected
        setupBottomNavigation(R.id.bottomNavigation, R.id.navigation_analysis)
    }

    private fun setupTimeFrameSpinner() {
        val spinner = findViewById<Spinner>(R.id.spinnerTimeFrame)
        val timeFrames = TimeFrame.entries
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, timeFrames.map { it.label })
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
        spinner.setSelection(timeFrames.indexOf(viewModel.timeFrame.value))

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                viewModel.setTimeFrame(timeFrames[position])
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                // Do nothing
            }
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    // Helper function to format doubles to 2 decimal places
    private fun Double.format(digits: Int) = String.format("%.${digits}f", this)
}
