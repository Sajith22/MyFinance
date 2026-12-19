package com.sajith.myfinance.models

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sajith.myfinance.domain.Ids

/**
 * One income, expense or transfer, stored as a row in the `transactions` table.
 *
 * The id is the creation time in milliseconds (as in the old JSON file), so ids
 * from existing data and backup files carry over unchanged.
 * Room stores [type] by its name ("INCOME" / "EXPENSE" / "TRANSFER").
 */
@Entity(
    tableName = "transactions",
    indices = [Index("date"), Index("category")]
)
data class Transaction(
    @PrimaryKey
    val id: Long = Ids.next(),
    val title: String,
    val amount: Double,
    /** Empty for a transfer. */
    val category: String,
    val date: Long = System.currentTimeMillis(),
    val type: TransactionType,
    /** The account the money went into (income) or came out of (expense, transfer). */
    @ColumnInfo(defaultValue = "1")
    val accountId: Long = Account.DEFAULT_ID,
    /** Where a transfer's money went. Null for income and expenses. */
    val toAccountId: Long? = null
)

enum class TransactionType {
    INCOME, EXPENSE,
    /** Money moved between the user's own accounts: neither income nor spending. */
    TRANSFER
}
