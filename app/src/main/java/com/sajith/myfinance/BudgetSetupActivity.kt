package com.sajith.myfinance

import android.os.Bundle
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.Toast
import androidx.activity.viewModels
import com.sajith.myfinance.ui.BudgetSetupViewModel
import com.google.android.material.textfield.TextInputEditText

class BudgetSetupActivity : BaseNavigationActivity() {

    private val viewModel: BudgetSetupViewModel by viewModels { BudgetSetupViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_budget_setup)

        // Enable up navigation
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // Setup currency dropdown
        val dropdown = findViewById<AutoCompleteTextView>(R.id.dropdownCurrency)
        dropdown.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, viewModel.currencies)
        )

        // Fill in the saved settings the first time only; after a rotation the form keeps what was typed
        if (savedInstanceState == null) {
            loadCurrentSettings()
        }

        // Setup navigation with budget tab selected
        setupBottomNavigation(R.id.bottomNavigation, R.id.navigation_budget)

        // Setup save button
        findViewById<Button>(R.id.buttonSave).setOnClickListener {
            saveSettings()
        }
    }

    private fun loadCurrentSettings() {
        val settings = viewModel.currentSettings
        if (settings.monthlyBudget > 0) {
            findViewById<TextInputEditText>(R.id.editTextBudget).setText(settings.monthlyBudget.toString())
        }
        findViewById<AutoCompleteTextView>(R.id.dropdownCurrency).setText(settings.currency, false)
    }

    private fun saveSettings() {
        val result = viewModel.save(
            budgetText = findViewById<TextInputEditText>(R.id.editTextBudget).text.toString(),
            currency = findViewById<AutoCompleteTextView>(R.id.dropdownCurrency).text.toString()
        )
        when (result) {
            BudgetSetupViewModel.SaveResult.Saved -> {
                Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
                finish()
            }
            is BudgetSetupViewModel.SaveResult.Invalid ->
                Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
