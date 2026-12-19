package com.sajith.myfinance.ui

import android.app.Activity
import android.app.AlertDialog

/** Asks before deleting a transaction, then calls [onConfirmed]. */
fun Activity.confirmDeleteTransaction(onConfirmed: () -> Unit) {
    AlertDialog.Builder(this)
        .setTitle("Delete Transaction")
        .setMessage("Are you sure you want to delete this transaction?")
        .setPositiveButton("Delete") { _, _ -> onConfirmed() }
        .setNegativeButton("Cancel", null)
        .show()
}
