package com.sajith.myfinance.models

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sajith.myfinance.domain.Ids

/** Someone the user shares costs with. */
@Entity(tableName = "people")
data class Person(
    @PrimaryKey
    val id: Long = Ids.next(),
    val name: String
) {
    companion object {
        /** Stands for the phone's owner, who has no row in the table. */
        const val ME = 0L
    }
}

/** A cost someone paid for the group, or, when [isSettlement], money one person gave another. */
@Entity(tableName = "shared_expenses")
data class SharedExpense(
    @PrimaryKey
    val id: Long = Ids.next(),
    val title: String,
    val amount: Double,
    val date: Long,
    val paidBy: Long,
    val isSettlement: Boolean = false,
    /** The user's own share, if it was also added to their expenses. Deleted along with this. */
    val transactionId: Long? = null
)

/** How much of a shared expense one person owes. An expense's shares add up to its amount. */
@Entity(tableName = "expense_shares", primaryKeys = ["expenseId", "personId"])
data class ExpenseShare(
    val expenseId: Long,
    val personId: Long,
    val amount: Double
)
