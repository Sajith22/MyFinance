package com.sajith.myfinance

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.sajith.myfinance.domain.Categories
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.ui.AddTransactionViewModel
import com.sajith.myfinance.ui.collectWhileStarted
import com.sajith.myfinance.ui.fitSystemBars
import com.google.android.material.textfield.TextInputEditText
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AddTransactionActivity : AppCompatActivity() {

    private val viewModel: AddTransactionViewModel by viewModels { AddTransactionViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_transaction)
        fitSystemBars(hasBottomMenu = false)

        // Enable up navigation
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // Setup category dropdown
        setupCategoryDropdown()

        if (viewModel.isEditing) {
            findViewById<TextView>(R.id.textViewTitle).text = "Edit Transaction"
        } else if (savedInstanceState == null) {
            // Carry over an amount already typed in the quick-add sheet
            findViewById<TextInputEditText>(R.id.editTextAmount)
                .setText(intent.getStringExtra(EXTRA_AMOUNT))
        }

        // Set up date button
        val buttonDate = findViewById<Button>(R.id.buttonDate)
        buttonDate.setOnClickListener { showDatePicker() }

        // Set up radio buttons listener
        findViewById<RadioButton>(R.id.radioButtonIncome).setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                updateCategoryDropdown(true)
            }
        }

        findViewById<RadioButton>(R.id.radioButtonExpense).setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                updateCategoryDropdown(false)
            }
        }

        // Set up save button
        val buttonSave = findViewById<Button>(R.id.buttonSave)
        buttonSave.setOnClickListener {
            viewModel.save(
                title = findViewById<TextInputEditText>(R.id.editTextTitle).text.toString(),
                amountText = findViewById<TextInputEditText>(R.id.editTextAmount).text.toString(),
                category = findViewById<AutoCompleteTextView>(R.id.dropdownCategory).text.toString(),
                isIncome = findViewById<RadioButton>(R.id.radioButtonIncome).isChecked
            )
        }

        collectWhileStarted(viewModel.selectedDate) { updateDateButtonText(buttonDate, it) }
        collectWhileStarted(viewModel.isBusy) { busy -> buttonSave.isEnabled = !busy }
        collectWhileStarted(viewModel.events) { event ->
            when (event) {
                is AddTransactionViewModel.Event.FillForm -> fillForm(event.transaction)
                is AddTransactionViewModel.Event.Message -> {
                    Toast.makeText(this, event.text, Toast.LENGTH_SHORT).show()
                    if (event.close) finish()
                }
            }
        }
    }

    private fun setupCategoryDropdown() {
        val dropdown = findViewById<AutoCompleteTextView>(R.id.dropdownCategory)
        val categories = if (findViewById<RadioButton>(R.id.radioButtonIncome).isChecked) {
            Categories.INCOME
        } else {
            Categories.EXPENSE
        }

        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, categories)
        dropdown.setAdapter(adapter)
    }

    private fun updateCategoryDropdown(isIncome: Boolean) {
        val dropdown = findViewById<AutoCompleteTextView>(R.id.dropdownCategory)
        val categories = if (isIncome) Categories.INCOME else Categories.EXPENSE
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, categories)
        dropdown.setAdapter(adapter)
        dropdown.setText("", false)
    }

    /** Puts the transaction being edited into the form. The date comes from the ViewModel. */
    private fun fillForm(transaction: Transaction) {
        findViewById<TextInputEditText>(R.id.editTextTitle).setText(transaction.title)
        findViewById<TextInputEditText>(R.id.editTextAmount).setText(transaction.amount.toString())

        // Set the type first: its listener swaps the category list and clears the category
        if (transaction.type == TransactionType.INCOME) {
            findViewById<RadioButton>(R.id.radioButtonIncome).isChecked = true
        } else {
            findViewById<RadioButton>(R.id.radioButtonExpense).isChecked = true
        }
        findViewById<AutoCompleteTextView>(R.id.dropdownCategory).setText(transaction.category, false)
    }

    private fun showDatePicker() {
        val selected = Calendar.getInstance().apply { timeInMillis = viewModel.selectedDate.value }
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                selected.set(year, month, dayOfMonth)
                viewModel.setDate(selected.timeInMillis)
            },
            selected.get(Calendar.YEAR),
            selected.get(Calendar.MONTH),
            selected.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun updateDateButtonText(button: Button, millis: Long) {
        val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        button.text = "Date: ${dateFormat.format(Date(millis))}"
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        // Handle up button
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    companion object {
        /** Intent extra (text): an amount to start a new transaction with. */
        const val EXTRA_AMOUNT = "AMOUNT"
    }
}
