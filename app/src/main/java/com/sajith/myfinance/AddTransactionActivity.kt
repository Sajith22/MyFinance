package com.example.myfinance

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
import com.example.myfinance.models.Transaction
import com.example.myfinance.models.TransactionType
import com.example.myfinance.utils.TransactionManager
import com.google.android.material.textfield.TextInputEditText
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.collections.find

class AddTransactionActivity : AppCompatActivity() {

    private lateinit var transactionManager: TransactionManager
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

        // Initialize transaction manager
        transactionManager = TransactionManager(this)

        // Setup category dropdown
        setupCategoryDropdown()

        // Check if we're editing an existing transaction
        transactionId = intent.getLongExtra("TRANSACTION_ID", -1)
        if (transactionId != -1L) {
            loadTransactionForEditing()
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

    private fun loadTransactionForEditing() {
        transactionManager.getAllTransactions().find { it.id == transactionId }?.let { transaction ->
            editingTransaction = transaction

            // Update UI with transaction data
            findViewById<TextView>(R.id.textViewTitle).text = "Edit Transaction"
            findViewById<TextInputEditText>(R.id.editTextTitle).setText(transaction.title)
            findViewById<TextInputEditText>(R.id.editTextAmount).setText(transaction.amount.toString())

            // Set transaction type
            if (transaction.type == TransactionType.INCOME) {
                findViewById<RadioButton>(R.id.radioButtonIncome).isChecked = true
            } else {
                findViewById<RadioButton>(R.id.radioButtonExpense).isChecked = true
            }

            // Set category
            findViewById<AutoCompleteTextView>(R.id.dropdownCategory).setText(transaction.category, false)

            // Set date
            selectedDate.timeInMillis = transaction.date
            updateDateButtonText(findViewById(R.id.buttonDate))
        }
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

        if (editingTransaction != null) {
            // Update existing transaction
            val updatedTransaction = Transaction(
                id = editingTransaction!!.id,
                title = title,
                amount = amount,
                category = category,
                date = selectedDate.timeInMillis,
                type = transactionType
            )
            transactionManager.updateTransaction(updatedTransaction)
            Toast.makeText(this, "Transaction updated", Toast.LENGTH_SHORT).show()
        } else {
            // Create new transaction
            val newTransaction = Transaction(
                title = title,
                amount = amount,
                category = category,
                date = selectedDate.timeInMillis,
                type = transactionType
            )
            transactionManager.addTransaction(newTransaction)
            Toast.makeText(this, "Transaction added", Toast.LENGTH_SHORT).show()
        }

        // Close activity
        finish()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        // Handle up button
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}