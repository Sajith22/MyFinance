package com.sajith.myfinance

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.sajith.myfinance.adapters.TransactionAdapter
import com.sajith.myfinance.domain.BudgetAlert
import com.sajith.myfinance.ui.AddTransactionViewModel
import com.sajith.myfinance.ui.HomeUiState
import com.sajith.myfinance.ui.HomeViewModel
import com.sajith.myfinance.ui.QuickAddViewModel
import com.sajith.myfinance.ui.collectWhileStarted
import com.sajith.myfinance.ui.confirmDeleteTransaction
import com.sajith.myfinance.ui.fitSystemBars
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.filterNotNull

class MainActivity : AppCompatActivity() {

    private val viewModel: HomeViewModel by viewModels { HomeViewModel.Factory }
    private val quickAddViewModel: QuickAddViewModel by viewModels { QuickAddViewModel.Factory }
    private lateinit var transactionAdapter: TransactionAdapter

    // Android 13+ needs the user's permission before the app can show budget alerts
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        fitSystemBars(hasBottomMenu = true)

        // Setup toolbar with title
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "My Finance"

        // Setup UI components
        setupRecyclerView()
        setupMenuOptions()

        // Setup FAB click listener
        findViewById<FloatingActionButton>(R.id.buttonAddTransaction).setOnClickListener {
            openQuickAdd()
        }

        collectWhileStarted(viewModel.uiState.filterNotNull()) { render(it) }
        collectWhileStarted(viewModel.budgetAlerts) { showBudgetAlert(it) }
        collectWhileStarted(quickAddViewModel.events) { showQuickAddResult(it) }

        requestNotificationPermission()
    }

    override fun onStart() {
        super.onStart()
        // Picks up a new month if the app was left open overnight
        viewModel.refresh()
    }

    override fun onResume() {
        super.onResume()
        findViewById<BottomNavigationView>(R.id.bottomNavigation)
            .menu.findItem(R.id.navigation_home).isChecked = true
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.home_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.menu_search) {
            startActivity(Intent(this, SearchActivity::class.java))
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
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
            { _ ->
                // Just show details or do nothing
            },
            // On delete click
            { transaction ->
                // The list and balance refresh by themselves once the row is gone
                confirmDeleteTransaction { viewModel.deleteTransaction(transaction.id) }
            },
            // On edit click
            { transaction ->
                val intent = Intent(this, AddTransactionActivity::class.java)
                intent.putExtra(AddTransactionViewModel.EXTRA_TRANSACTION_ID, transaction.id)
                startActivity(intent)
            }
        )

        recyclerView.adapter = transactionAdapter
    }

    private fun openQuickAdd() {
        // A quick double tap on the button must not open two sheets
        if (supportFragmentManager.isStateSaved ||
            supportFragmentManager.findFragmentByTag(QuickAddSheet.TAG) != null
        ) return
        QuickAddSheet().showNow(supportFragmentManager, QuickAddSheet.TAG)
    }

    private fun showQuickAddResult(event: QuickAddViewModel.Event) {
        val addButton = findViewById<FloatingActionButton>(R.id.buttonAddTransaction)
        val snackbar = when (event) {
            is QuickAddViewModel.Event.Added -> {
                val transaction = event.transaction
                val currency = viewModel.uiState.value?.currency.orEmpty()
                val amount = "$currency${transaction.amount.format(2)}"
                Snackbar.make(
                    addButton,
                    getString(R.string.quick_add_added, transaction.category, amount),
                    Snackbar.LENGTH_LONG
                ).setAction(R.string.undo) { quickAddViewModel.undo(transaction) }
            }
            QuickAddViewModel.Event.Failed ->
                Snackbar.make(addButton, R.string.quick_add_failed, Snackbar.LENGTH_LONG)
        }
        snackbar.setAnchorView(addButton).show()
    }

    private fun render(state: HomeUiState) {
        transactionAdapter.updateTransactions(state.transactions, state.currency)

        findViewById<TextView>(R.id.textViewBalance).text =
            "${state.currency}${state.balance.format(2)}"

        val progressBar = findViewById<ProgressBar>(R.id.progressBarBudget)
        val budgetStatusText = findViewById<TextView>(R.id.textViewBudgetStatus)
        val budget = state.budget
        if (budget != null) {
            progressBar.progress = budget.progressPercent
            budgetStatusText.text =
                "${state.currency}${budget.spent.format(2)} / ${state.currency}${budget.budget.format(2)}"
        } else {
            progressBar.progress = 0
            budgetStatusText.text = "No budget set"
        }
    }

    private fun showBudgetAlert(alert: BudgetAlert) {
        val message = when (alert) {
            BudgetAlert.NEAR_LIMIT -> "You're approaching your monthly budget limit!"
            BudgetAlert.OVER_LIMIT -> "You've exceeded your monthly budget!"
        }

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
