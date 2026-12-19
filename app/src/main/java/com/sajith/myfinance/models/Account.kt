package com.sajith.myfinance.models

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sajith.myfinance.domain.Ids

/** Somewhere the user keeps money. */
@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey
    val id: Long = Ids.next(),
    val name: String,
    val type: AccountType,
    /** What was in the account before the first transaction. */
    val openingBalance: Double = 0.0
) {
    companion object {
        /** The "Cash" account that always exists. Data from before accounts existed belongs to it. */
        const val DEFAULT_ID = 1L
        const val DEFAULT_NAME = "Cash"

        val DEFAULT = Account(DEFAULT_ID, DEFAULT_NAME, AccountType.CASH)
    }
}

enum class AccountType { CASH, BANK, CARD }
