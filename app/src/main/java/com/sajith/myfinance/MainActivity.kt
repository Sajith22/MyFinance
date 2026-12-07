package com.example.myfinance

import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.NotificationCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.myfinance.adapters.TransactionAdapter
import com.example.myfinance.models.TransactionType
import com.example.myfinance.utils.PrefsManager
import com.example.myfinance.utils.TransactionManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var transactionManager: TransactionManager
    private lateinit var prefsManager: PrefsManager
    private lateinit var transactionAdapter: TransactionAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Setup toolbar with title
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "My Finance"

        // Initialize managers
        transactionManager = TransactionManager(this)
        prefsManager = PrefsManager(this)

        // Setup UI components
        setupRecyclerView()
        setupMenuOptions()
        updateBalanceAndBudget()

        // Setup FAB click listener
        findViewById<FloatingActionButton>(R.id.buttonAddTransaction).setOnClickListener {
            startActivity(Intent(this, AddTransactionActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        loadTransactions()
        updateBalanceAndBudget()
    }

    private fun setupMenuOptions() {
        // Setup bottom navigation
        val bottomNavigation = findViewById<BottomNavigationView>(R.id.bottomNavigation)
        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.navigation_home -> {
                    // Already on home screen
                    true
                }
                R.id.navigation_analysis -> {
                    startActivity(Intent(this, CategoryAnalysisActivity::class.java))
                    true
                }
                R.id.navigation_budget -> {
                    startActivity(Intent(this, BudgetSetupActivity::class.java))
                    true
                }
                R.id.navigation_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    true
                }
                else -> false
            }
        }
    }

    private fun setupRecyclerView() {
        val recyclerView = findViewById<RecyclerView>(R.id.recyclerViewTransactions)
        recyclerView.layoutManager = LinearLayoutManager(this)

        transactionAdapter = TransactionAdapter(
            emptyList(),
            // On item click
            { transaction ->
                // Just show details or do nothing
            },
            // On delete click
            { transaction ->
                showDeleteConfirmationDialog(transaction.id)
            },
            // On edit click
            { transaction ->
                // Open edit screen
                val intent = Intent(this, AddTransactionActivity::class.java)
                intent.putExtra("TRANSACTION_ID", transaction.id)
                startActivity(intent)
            }
        )

        recyclerView.adapter = transactionAdapter
    }

    private fun showDeleteConfirmationDialog(transactionId: Long) {
        AlertDialog.Builder(this)
            .setTitle("Delete Transaction")
            .setMessage("Are you sure you want to delete this transaction?")
            .setPositiveButton("Delete") { _, _ ->
                transactionManager.deleteTransaction(transactionId)
                loadTransactions()
                updateBalanceAndBudget()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun loadTransactions() {
        val transactions = transactionManager.getAllTransactions()
        transactionAdapter.updateTransactions(transactions)
    }

    private fun updateBalanceAndBudget() {
        val transactions = transactionManager.getAllTransactions()
        val income = transactions
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amount }
        val expenses = transactions
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amount }
        val balance = income - expenses

        findViewById<TextView>(R.id.textViewBalance).text =
            "${prefsManager.getCurrency()}${balance.format(2)}"

        // Update budget progress
        val monthlyBudget = prefsManager.getMonthlyBudget()
        val currentMonth = Calendar.getInstance().get(Calendar.MONTH)
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)

        val currentMonthExpenses = transactions
            .filter {
                it.type == TransactionType.EXPENSE &&
                        Calendar.getInstance().apply { timeInMillis = it.date }.get(Calendar.MONTH) == currentMonth &&
                        Calendar.getInstance().apply { timeInMillis = it.date }.get(Calendar.YEAR) == currentYear
            }
            .sumOf { it.amount }

        val progressBar = findViewById<ProgressBar>(R.id.progressBarBudget)
        if (monthlyBudget > 0) {
            val progress = (currentMonthExpenses / monthlyBudget * 100).toInt()
            progressBar.progress = minOf(progress, 100)

            findViewById<TextView>(R.id.textViewBudgetStatus).text =
                "${prefsManager.getCurrency()}${currentMonthExpenses.format(2)} / ${prefsManager.getCurrency()}${monthlyBudget.format(2)}"

            // Check if we need to show a budget alert
            if (currentMonthExpenses >= monthlyBudget * 0.9 && currentMonthExpenses < monthlyBudget) {
                showBudgetAlert("You're approaching your monthly budget limit!")
            } else if (currentMonthExpenses >= monthlyBudget) {
                showBudgetAlert("You've exceeded your monthly budget!")
            }
        } else {
            progressBar.progress = 0
            findViewById<TextView>(R.id.textViewBudgetStatus).text = "No budget set"
        }
    }

    private fun showBudgetAlert(message: String) {
        // Create and show notification
        val channelId = "budget_alert_channel"
        val notificationId = 1001

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Budget Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground) // Replace with your own icon
            .setContentTitle("Budget Alert")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    // Helper function to format doubles to 2 decimal places
    private fun Double.format(digits: Int) = String.format("%.${digits}f", this)
}