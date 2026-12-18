package com.sajith.myfinance

import android.os.Bundle
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.sajith.myfinance.adapters.CategoryAdapter
import com.sajith.myfinance.models.CategorySummary
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.utils.PrefsManager
import kotlinx.coroutines.launch
import java.util.Calendar

class CategoryAnalysisActivity : BaseNavigationActivity() {

    private lateinit var prefsManager: PrefsManager
    private lateinit var categoryAdapter: CategoryAdapter

    // Latest data from the database and the chosen time frame; either changing redraws the screen
    private var allTransactions: List<Transaction> = emptyList()
    private var selectedTimeFrame = "This Month"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_category_analysis)

        // Enable up navigation
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        prefsManager = PrefsManager(this)

        // Setup recycler view first: the spinner's first selection draws into it
        setupRecyclerView()

        // Setup time frame spinner
        setupTimeFrameSpinner()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                transactionRepository.observeAll().collect { transactions ->
                    allTransactions = transactions
                    showSummary()
                }
            }
        }

        // Setup navigation with budget tab selected
        setupBottomNavigation(R.id.bottomNavigation, R.id.navigation_analysis)
    }

    private fun setupTimeFrameSpinner() {
        val spinner = findViewById<Spinner>(R.id.spinnerTimeFrame)
        val timeFrames = arrayOf("This Month", "Last Month", "This Year", "All Time")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, timeFrames)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter

        spinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                selectedTimeFrame = timeFrames[position]
                showSummary()
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {
                // Do nothing
            }
        }
    }

    private fun setupRecyclerView() {
        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewCategories)
        recyclerView.layoutManager = LinearLayoutManager(this)
        categoryAdapter = CategoryAdapter(emptyList(), prefsManager.getCurrency())
        recyclerView.adapter = categoryAdapter
    }

    private fun showSummary() {
        val transactions = allTransactions

        // Filter transactions based on time frame
        val filteredTransactions = when (selectedTimeFrame) {
            "This Month" -> {
                val calendar = Calendar.getInstance()
                val currentMonth = calendar.get(Calendar.MONTH)
                val currentYear = calendar.get(Calendar.YEAR)

                transactions.filter {
                    val transactionCalendar = Calendar.getInstance().apply { timeInMillis = it.date }
                    transactionCalendar.get(Calendar.MONTH) == currentMonth &&
                            transactionCalendar.get(Calendar.YEAR) == currentYear
                }
            }
            "Last Month" -> {
                val calendar = Calendar.getInstance()
                calendar.add(Calendar.MONTH, -1)
                val lastMonth = calendar.get(Calendar.MONTH)
                val year = calendar.get(Calendar.YEAR)

                transactions.filter {
                    val transactionCalendar = Calendar.getInstance().apply { timeInMillis = it.date }
                    transactionCalendar.get(Calendar.MONTH) == lastMonth &&
                            transactionCalendar.get(Calendar.YEAR) == year
                }
            }
            "This Year" -> {
                val calendar = Calendar.getInstance()
                val currentYear = calendar.get(Calendar.YEAR)

                transactions.filter {
                    val transactionCalendar = Calendar.getInstance().apply { timeInMillis = it.date }
                    transactionCalendar.get(Calendar.YEAR) == currentYear
                }
            }
            else -> transactions // All Time
        }

        // Get only expenses
        val expenses = filteredTransactions.filter { it.type == TransactionType.EXPENSE }

        // Calculate total expenses
        val totalExpenses = expenses.sumOf { it.amount }
        findViewById<TextView>(R.id.textViewTotalExpenses).text =
            "Total Expenses: ${prefsManager.getCurrency()}${totalExpenses.format(2)}"

        // Group by category
        val categorySummaries = expenses
            .groupBy { it.category }
            .map { (category, transactions) ->
                val amount = transactions.sumOf { it.amount }
                val percentage = if (totalExpenses > 0) (amount / totalExpenses) * 100 else 0.0
                CategorySummary(category, amount, percentage)
            }
            .sortedByDescending { it.amount }

        categoryAdapter.updateCategories(categorySummaries)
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