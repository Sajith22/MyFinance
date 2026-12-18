package com.sajith.myfinance.data

import com.google.gson.JsonParseException
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionJsonTest {

    // Exactly what v1.1.0 wrote to transactions.json and to backup files
    private val v110Json = """
        [
          {"id":1700000000000,"title":"Lunch","amount":450.0,"category":"Food","date":1700000000000,"type":"EXPENSE"},
          {"id":1700000500000,"title":"Allowance","amount":15000.0,"category":"Gift","date":1700000500000,"type":"INCOME"}
        ]
    """.trimIndent()

    @Test
    fun parse_readsFilesWrittenByVersion110() {
        val result = TransactionJson.parse(v110Json)

        assertEquals(0, result.skipped)
        assertEquals(
            listOf(
                Transaction(1700000000000, "Lunch", 450.0, "Food", 1700000000000, TransactionType.EXPENSE),
                Transaction(1700000500000, "Allowance", 15000.0, "Gift", 1700000500000, TransactionType.INCOME)
            ),
            result.transactions
        )
    }

    @Test
    fun toJson_thenParse_returnsTheSameTransactions() {
        val original = listOf(
            Transaction(1, "Bus", 60.5, "Transport", 1000, TransactionType.EXPENSE),
            Transaction(2, "Freelance job", 20000.0, "Freelance", 2000, TransactionType.INCOME)
        )

        val result = TransactionJson.parse(TransactionJson.toJson(original))

        assertEquals(original, result.transactions)
        assertEquals(0, result.skipped)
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

        val result = TransactionJson.parse(json)

        assertEquals(listOf(1L), result.transactions.map { it.id })
        assertEquals(4, result.skipped)
    }

    @Test
    fun parse_emptyInputGivesNoTransactions() {
        assertTrue(TransactionJson.parse("").transactions.isEmpty())
        assertTrue(TransactionJson.parse("[]").transactions.isEmpty())
    }

    @Test(expected = JsonParseException::class)
    fun parse_rejectsTextThatIsNotAList() {
        TransactionJson.parse("""{"not":"a list"}""")
    }
}
