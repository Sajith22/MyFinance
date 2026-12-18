package com.sajith.myfinance.models

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One income or expense entry, stored as a row in the `transactions` table.
 *
 * The id is the creation time in milliseconds (as in the old JSON file), so ids
 * from existing data and backup files carry over unchanged.
 * Room stores [type] by its name ("INCOME" / "EXPENSE").
 */
@Entity(
    tableName = "transactions",
    indices = [Index("date"), Index("category")]
)
data class Transaction(
    @PrimaryKey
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
