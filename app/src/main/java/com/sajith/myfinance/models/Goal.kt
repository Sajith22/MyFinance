package com.sajith.myfinance.models

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sajith.myfinance.domain.Ids

/** Something the user is saving for. The saved amount is kept apart from the account balances. */
@Entity(tableName = "goals")
data class Goal(
    @PrimaryKey
    val id: Long = Ids.next(),
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double = 0.0,
    /** Null when the user didn't choose a date. */
    val targetDate: Long? = null,
    val reminder: GoalReminder = GoalReminder.NONE,
    /** When the last reminder was sent, or when the reminder was turned on. */
    val lastReminded: Long = System.currentTimeMillis()
)

enum class GoalReminder { NONE, WEEKLY, MONTHLY }
