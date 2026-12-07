package com.sajith.myfinance

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.MenuItem
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.sajith.myfinance.utils.TransactionManager

class SettingsActivity : BaseNavigationActivity() {

    private lateinit var transactionManager: TransactionManager

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                exportDataToUri(uri)
            }
        }
    }

    private val openDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                importDataFromUri(uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        // Enable up navigation
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // Initialize transaction manager
        transactionManager = TransactionManager(this)

        // Setup export button
        findViewById<Button>(R.id.buttonExportData).setOnClickListener {
            exportData()
        }

        // Setup import button
        findViewById<Button>(R.id.buttonImportData).setOnClickListener {
            importData()
        }
        setupBottomNavigation(R.id.bottomNavigation, R.id.navigation_settings)
    }

    private fun exportData() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "finance_backup.json")
        }
        createDocumentLauncher.launch(intent)
    }

    private fun exportDataToUri(uri: Uri) {
        try {
            contentResolver.openOutputStream(uri)?.use { outputStream ->
                val backupFile = transactionManager.exportTransactions()
                if (backupFile != null && backupFile.exists()) {
                    backupFile.inputStream().use { input ->
                        input.copyTo(outputStream)
                    }
                    Toast.makeText(this, "Data exported successfully", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Failed to export data", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Error exporting data: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun importData() {
        AlertDialog.Builder(this)
            .setTitle("Import Data")
            .setMessage("Importing a backup replaces all your current transactions. Continue?")
            .setPositiveButton("Choose file") { _, _ ->
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    // Some phones don't label .json files as JSON, so accept similar types too
                    type = "*/*"
                    putExtra(
                        Intent.EXTRA_MIME_TYPES,
                        arrayOf("application/json", "application/octet-stream", "text/plain")
                    )
                }
                openDocumentLauncher.launch(intent)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun importDataFromUri(uri: Uri) {
        try {
            val success = transactionManager.importTransactions(uri)
            if (success) {
                Toast.makeText(this, "Data imported successfully", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Failed to import data", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Error importing data: ${e.message}", Toast.LENGTH_SHORT).show()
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