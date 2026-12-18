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
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : BaseNavigationActivity() {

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
        lifecycleScope.launch {
            try {
                val json = transactionRepository.exportJson()
                val written = withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { outputStream ->
                        outputStream.write(json.toByteArray())
                        true
                    } ?: false
                }
                val message = if (written) "Data exported successfully" else "Failed to export data"
                Toast.makeText(this@SettingsActivity, message, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@SettingsActivity, "Error exporting data: ${e.message}", Toast.LENGTH_SHORT).show()
            }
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
        lifecycleScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
                }
                // A failed import leaves the current transactions untouched
                val success = json != null && transactionRepository.importJson(json)
                val message = if (success) "Data imported successfully" else "Failed to import data"
                Toast.makeText(this@SettingsActivity, message, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@SettingsActivity, "Error importing data: ${e.message}", Toast.LENGTH_SHORT).show()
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
}