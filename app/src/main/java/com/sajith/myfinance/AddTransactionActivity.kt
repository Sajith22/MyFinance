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
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AddTransactionActivity : AppCompatActivity() {

    private var selectedDate: Calendar = Calendar.getInstance()
    private var transactionId: Long? = null
    private var editingTransaction: Transaction? = null

    // Category lists
    private val incomeCategories = listOf(
        "Salary", "Freelance", "Investments", "Gift", "Other"
    )
    private val expenseCategories = listOf(
        "Food", "Transport", "Bills", "Entertainment", "Shopping", "Health", "Education", "Other"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_transaction)

        // Enable up navigation
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // Setup category dropdown
        setupCategoryDropdown()

        savedInstanceState?.let { selectedDate.timeInMillis = it.getLong(KEY_SELECTED_DATE) }

        // Check if we're editing an existing transaction
        transactionId = intent.getLongExtra("TRANSACTION_ID", -1).takeIf { it != -1L }
        if (transactionId != null) {
            loadTransactionForEditing(fillForm = savedInstanceState == null)
        }

        // Set up date button
        val buttonDate = findViewById<Button>(R.id.buttonDate)
        updateDateButtonText(buttonDate)
        buttonDate.setOnClickListener {
            showDatePicker(buttonDate)
        }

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
        findViewById<Button>(R.id.buttonSave).setOnClickListener {
            saveTransaction()
        }
    }

    private fun setupCategoryDropdown() {
        val dropdown = findViewById<AutoCompleteTextView>(R.id.dropdownCategory)
        val categories = if (findViewById<RadioButton>(R.id.radioButtonIncome).isChecked) {
            incomeCategories
        } else {
            expenseCategories
        }

        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, categories)
        dropdown.setAdapter(adapter)
    }

    private fun updateCategoryDropdown(isIncome: Boolean) {
        val dropdown = findViewById<AutoCompleteTextView>(R.id.dropdownCategory)
        val categories = if (isIncome) incomeCategories else expenseCategories
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, categories)
        dropdown.setAdapter(adapter)
        dropdown.setText("", false)
    }

    private fun loadTransactionForEditing(fillForm: Boolean) {
        val id = transactionId ?: return
        // Don't let Save create a new entry before the one being edited has loaded
        val saveButton = findViewById<Button>(R.id.buttonSave)
        saveButton.isEnabled = false
        findViewById<TextView>(R.id.textViewTitle).text = "Edit Transaction"

        lifecycleScope.launch {
            val transaction = transactionRepository.getById(id)
            if (transaction == null) {
                Toast.makeText(this@AddTransactionActivity, "Transaction not found", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            showTransaction(transaction, fillForm)
            saveButton.isEnabled = true
        }
    }

    /**
     * Remembers [transaction] as the one being edited. Fills the form only when [fillForm]
     * is true: after a rotation, Android has already restored what the user typed.
     */
    private fun showTransaction(transaction: Transaction, fillForm: Boolean) {
        editingTransaction = transaction
        if (!fillForm) return

        findViewById<TextInputEditText>(R.id.editTextTitle).setText(transaction.title)
        findViewById<TextInputEditText>(R.id.editTextAmount).setText(transaction.amount.toString())

        // Set the type first: its listener swaps the category list and clears the category
        if (transaction.type == TransactionType.INCOME) {
            findViewById<RadioButton>(R.id.radioButtonIncome).isChecked = true
        } else {
            findViewById<RadioButton>(R.id.radioButtonExpense).isChecked = true
        }
        findViewById<AutoCompleteTextView>(R.id.dropdownCategory).setText(transaction.category, false)

        selectedDate.timeInMillis = transaction.date
        updateDateButtonText(findViewById(R.id.buttonDate))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(KEY_SELECTED_DATE, selectedDate.timeInMillis)
    }

    private fun showDatePicker(button: Button) {
        val datePickerDialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                selectedDate.set(Calendar.YEAR, year)
                selectedDate.set(Calendar.MONTH, month)
                selectedDate.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                updateDateButtonText(button)
            },
            selectedDate.get(Calendar.YEAR),
            selectedDate.get(Calendar.MONTH),
            selectedDate.get(Calendar.DAY_OF_MONTH)
        )
        datePickerDialog.show()
    }

    private fun updateDateButtonText(button: Button) {
        val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        button.text = "Date: ${dateFormat.format(Date(selectedDate.timeInMillis))}"
    }

    private fun saveTransaction() {
        // Get input values
        val title = findViewById<TextInputEditText>(R.id.editTextTitle).text.toString()
        val amountStr = findViewById<TextInputEditText>(R.id.editTextAmount).text.toString()
        val category = findViewById<AutoCompleteTextView>(R.id.dropdownCategory).text.toString()
        val isIncome = findViewById<RadioButton>(R.id.radioButtonIncome).isChecked

        // Validate inputs
        if (title.isBlank()) {
            Toast.makeText(this, "Please enter a title", Toast.LENGTH_SHORT).show()
            return
        }

        if (amountStr.isBlank()) {
            Toast.makeText(this, "Please enter an amount", Toast.LENGTH_SHORT).show()
            return
        }

        val amount = try {
            amountStr.toDouble()
        } catch (e: NumberFormatException) {
            Toast.makeText(this, "Please enter a valid amount", Toast.LENGTH_SHORT).show()
            return
        }

        if (category.isBlank()) {
            Toast.makeText(this, "Please select a category", Toast.LENGTH_SHORT).show()
            return
        }

        // Create or update transaction
        val transactionType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE
        val existing = editingTransaction

        // Stops a double tap from saving twice
        val saveButton = findViewById<Button>(R.id.buttonSave)
        saveButton.isEnabled = false

        lifecycleScope.launch {
            try {
                if (existing != null) {
                    transactionRepository.update(
                        existing.copy(
                            title = title,
                            amount = amount,
                            category = category,
                            date = selectedDate.timeInMillis,
                            type = transactionType
                        )
                    )
                    Toast.makeText(this@AddTransactionActivity, "Transaction updated", Toast.LENGTH_SHORT).show()
                } else {
                    transactionRepository.add(
                        Transaction(
                            title = title,
                            amount = amount,
                            category = category,
                            date = selectedDate.timeInMillis,
                            type = transactionType
                        )
                    )
                    Toast.makeText(this@AddTransactionActivity, "Transaction added", Toast.LENGTH_SHORT).show()
                }
                finish()
            } catch (e: android.database.SQLException) {
                Toast.makeText(this@AddTransactionActivity, "Couldn't save the transaction", Toast.LENGTH_SHORT).show()
                saveButton.isEnabled = true
            }
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        // Handle up button
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private companion object {
        const val KEY_SELECTED_DATE = "selected_date"
    }
}