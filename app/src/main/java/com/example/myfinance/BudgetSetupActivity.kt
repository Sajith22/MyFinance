package com.example.myfinance

import android.os.Bundle
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.Toast
import com.example.myfinance.utils.PrefsManager
import com.google.android.material.textfield.TextInputEditText


class BudgetSetupActivity : BaseNavigationActivity() {

    private lateinit var prefsManager: PrefsManager
    private val currencies = listOf("USD", "EUR", "GBP", "JPY", "CAD", "AUD", "INR","LKR")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_budget_setup)

        // Enable up navigation
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // Initialize preferences manager
        prefsManager = PrefsManager(this)

        // Setup currency dropdown
        setupCurrencyDropdown()

        // Load current settings
        loadCurrentSettings()

        // Setup navigation with budget tab selected
        setupBottomNavigation(R.id.bottomNavigation, R.id.navigation_budget)

        // Setup save button
        findViewById<Button>(R.id.buttonSave).setOnClickListener {
            saveSettings()
        }
    }

    private fun setupCurrencyDropdown() {
        val dropdown = findViewById<AutoCompleteTextView>(R.id.dropdownCurrency)
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, currencies)
        dropdown.setAdapter(adapter)
    }

    private fun loadCurrentSettings() {
        // Load budget
        val budget = prefsManager.getMonthlyBudget()
        if (budget > 0) {
            findViewById<TextInputEditText>(R.id.editTextBudget).setText(budget.toString())
        }

        // Load currency
        val currency = prefsManager.getCurrency()
        findViewById<AutoCompleteTextView>(R.id.dropdownCurrency).setText(currency, false)
    }

    private fun saveSettings() {
        // Get budget value
        val budgetStr = findViewById<TextInputEditText>(R.id.editTextBudget).text.toString()
        val budget = if (budgetStr.isNotBlank()) {
            try {
                budgetStr.toDouble()
            } catch (e: NumberFormatException) {
                Toast.makeText(this, "Please enter a valid budget amount", Toast.LENGTH_SHORT).show()
                return
            }
        } else {
            0.0
        }

        // Get currency
        val currency = findViewById<AutoCompleteTextView>(R.id.dropdownCurrency).text.toString()
        if (currency.isBlank() || !currencies.contains(currency)) {
            Toast.makeText(this, "Please select a valid currency", Toast.LENGTH_SHORT).show()
            return
        }

        // Save settings
        prefsManager.setMonthlyBudget(budget)
        prefsManager.setCurrency(currency)

        Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
        finish()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}