package com.example.myfinance.models

data class Transaction(
    val id: Long = System.currentTimeMillis(),
    var title: String,
    var amount: Double,
    var category: String,
    var date: Long = System.currentTimeMillis(),
    var type: TransactionType
)

enum class TransactionType {
    INCOME, EXPENSE
}