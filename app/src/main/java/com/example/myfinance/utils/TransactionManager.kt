package com.example.myfinance.utils

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.myfinance.models.Transaction
import com.example.myfinance.models.TransactionType
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.FileOutputStream

class TransactionManager(private val context: Context) {
    private val gson = Gson()
    private val transactions = mutableListOf<Transaction>()
    private val filename = "transactions.json"

    init {
        loadTransactions()
    }

    fun addTransaction(transaction: Transaction) {
        transactions.add(transaction)
        saveTransactions()
    }

    fun updateTransaction(transaction: Transaction) {
        val index = transactions.indexOfFirst { it.id == transaction.id }
        if (index != -1) {
            transactions[index] = transaction
            saveTransactions()
        }
    }

    fun deleteTransaction(transactionId: Long) {
        transactions.removeIf { it.id == transactionId }
        saveTransactions()
    }

    fun getAllTransactions(): List<Transaction> {
        return transactions.toList()
    }

    fun getTransactionsByType(type: TransactionType): List<Transaction> {
        return transactions.filter { it.type == type }
    }

    fun getTransactionsByCategory(category: String): List<Transaction> {
        return transactions.filter { it.category == category }
    }

    private fun saveTransactions() {
        try {
            val json = gson.toJson(transactions)
            context.openFileOutput(filename, Context.MODE_PRIVATE).use {
                it.write(json.toByteArray())
            }
        } catch (e: Exception) {
            Log.e("TransactionManager", "Error saving transactions", e)
        }
    }

    private fun loadTransactions() {
        try {
            if (context.fileList().contains(filename)) {
                context.openFileInput(filename).bufferedReader().use {
                    val json = it.readText()
                    val type = object : TypeToken<List<Transaction>>() {}.type
                    val loadedTransactions = gson.fromJson<List<Transaction>>(json, type)
                    transactions.clear()
                    transactions.addAll(loadedTransactions)
                }
            }
        } catch (e: Exception) {
            Log.e("TransactionManager", "Error loading transactions", e)
        }
    }

    fun exportTransactions(): File? {
        try {
            val json = gson.toJson(transactions)
            val backupFile = File(context.getExternalFilesDir(null), "finance_backup.json")
            FileOutputStream(backupFile).use {
                it.write(json.toByteArray())
            }
            return backupFile
        } catch (e: Exception) {
            Log.e("TransactionManager", "Error exporting transactions", e)
            return null
        }
    }

    fun importTransactions(uri: Uri): Boolean {
        try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val json = inputStream.bufferedReader().readText()
                val type = object : TypeToken<List<Transaction>>() {}.type
                val importedTransactions = gson.fromJson<List<Transaction>>(json, type)
                transactions.clear()
                transactions.addAll(importedTransactions)
                saveTransactions()
                return true
            }
        } catch (e: Exception) {
            Log.e("TransactionManager", "Error importing transactions", e)
        }
        return false
    }
}