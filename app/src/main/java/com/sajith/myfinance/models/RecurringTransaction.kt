package com.sajith.myfinance.models

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sajith.myfinance.domain.Ids

/** A rule that adds the same transaction again and again, such as rent or a monthly allowance. */
@Entity(tableName = "recurring_transactions")
data class RecurringTransaction(
    @PrimaryKey
    val id: Long = Ids.next(),
    val title: String,
    val amount: Double,
    val category: String,
    val type: TransactionType,
    val accountId: Long,
    val toAccountId: Long? = null,
    val frequency: Frequency,
    /** Date of the first transaction. Later dates are counted from it. */
    val startDate: Long,
    /** How many of the dates have been dealt with so far. */
    val occurrencesDone: Int = 0,
    val isPaused: Boolean = false
)

enum class Frequency { DAILY, WEEKLY, MONTHLY, YEARLY }
