package com.sajith.myfinance.data

import com.google.gson.JsonParseException
import com.sajith.myfinance.models.Account
import com.sajith.myfinance.models.AccountType
import com.sajith.myfinance.models.CategoryBudget
import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.ExpenseShare
import com.sajith.myfinance.models.Frequency
import com.sajith.myfinance.models.Goal
import com.sajith.myfinance.models.GoalReminder
import com.sajith.myfinance.models.Person
import com.sajith.myfinance.models.RecurringTransaction
import com.sajith.myfinance.models.SharedExpense
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.testutil.expense
import com.sajith.myfinance.testutil.transfer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonTest {

    // Exactly what v1.1.0 wrote to transactions.json and to backup files
    private val v110Json = """
        [
          {"id":1700000000000,"title":"Lunch","amount":450.0,"category":"Food","date":1700000000000,"type":"EXPENSE"},
          {"id":1700000500000,"title":"Allowance","amount":15000.0,"category":"Gift","date":1700000500000,"type":"INCOME"}
        ]
    """.trimIndent()

    private val everything = BackupData(
        transactions = listOf(expense(1, 60.5), transfer(2, 100.0, from = 1, to = 5)),
        accounts = listOf(Account.DEFAULT, Account(5, "බැංකුව", AccountType.BANK, -20.0)),
        customCategories = listOf(CustomCategory("Pets", TransactionType.EXPENSE)),
        categoryBudgets = listOf(CategoryBudget("Food", 5000.0)),
        recurring = listOf(
            RecurringTransaction(
                6, "Rent", 12000.0, "Bills", TransactionType.EXPENSE, 1, null, Frequency.MONTHLY, 1000, 3, true
            )
        ),
        goals = listOf(Goal(7, "Laptop", 200000.0, 5000.0, null, GoalReminder.WEEKLY, 99)),
        people = listOf(Person(8, "Nimal")),
        sharedExpenses = listOf(SharedExpense(9, "Dinner", 300.0, 1000, Person.ME, false, 1)),
        shares = listOf(ExpenseShare(9, Person.ME, 150.0), ExpenseShare(9, 8, 150.0))
    )

    @Test
    fun parse_readsFilesWrittenByVersion110() {
        val result = BackupJson.parse(v110Json)

        assertTrue(result.isOldFormat)
        assertEquals(0, result.skipped)
        assertEquals(
            listOf(
                Transaction(1700000000000, "Lunch", 450.0, "Food", 1700000000000, TransactionType.EXPENSE),
                Transaction(1700000500000, "Allowance", 15000.0, "Gift", 1700000500000, TransactionType.INCOME)
            ),
            result.data.transactions
        )
    }

    @Test
    fun toJson_thenParse_returnsEverything() {
        val result = BackupJson.parse(BackupJson.toJson(everything, AppSettings("LKR", 25000.0)))

        assertEquals(everything, result.data)
        assertEquals("LKR", result.currency)
        assertEquals(25000.0, result.monthlyBudget!!, 0.0)
        assertEquals(0, result.skipped)
        assertFalse(result.isOldFormat)
    }

    @Test
    fun parse_skipsEntriesWithMissingFields() {
        val json = """
            [
              {"id":1,"title":"Ok","amount":10.0,"category":"Food","date":1,"type":"EXPENSE"},
              {"id":2,"amount":10.0,"category":"Food","date":2,"type":"EXPENSE"},
              {"id":3,"title":"No type","amount":10.0,"category":"Food","date":3},
              {"id":4,"title":"Unknown type","amount":10.0,"category":"Food","date":4,"type":"LOAN"},
              null
            ]
        """.trimIndent()

        val result = BackupJson.parse(json)

        assertEquals(listOf(1L), result.data.transactions.map { it.id })
        assertEquals(4, result.skipped)
    }

    @Test
    fun parse_countsUnreadableEntriesOfEveryKind() {
        val json = """{"version":2,"currency":"LKR","monthlyBudget":0,"transactions":[],
            "accounts":[{"id":5,"type":"BANK"}],"goals":[{"id":7,"name":"Trip","targetAmount":0,"reminder":"NONE"}]}"""

        assertEquals(2, BackupJson.parse(json).skipped)
    }

    @Test
    fun parse_emptyInputGivesNoTransactions() {
        assertTrue(BackupJson.parse("").data.transactions.isEmpty())
        assertTrue(BackupJson.parse("[]").data.transactions.isEmpty())
    }

    @Test
    fun parse_rejectsOtherJsonAndNewerVersions() {
        listOf("""{"not":"a backup"}""", """{"version":3,"transactions":[]}""", "null", "5", "{ broken").forEach {
            val error = runCatching { BackupJson.parse(it) }.exceptionOrNull()
            assertTrue("$it gave $error", error is JsonParseException)
        }
    }
}
