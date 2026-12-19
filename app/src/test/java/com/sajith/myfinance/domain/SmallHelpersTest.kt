package com.sajith.myfinance.domain

import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.testutil.dateOf
import com.sajith.myfinance.testutil.transfer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class SmallHelpersTest {

    private val usualLocale = Locale.getDefault()

    @Before
    fun useEnglish() = Locale.setDefault(Locale.US)

    @After
    fun restoreLocale() = Locale.setDefault(usualLocale)

    @Test
    fun parseAmount_takesOnlyNumbersAboveZero() {
        assertEquals(450.5, parseAmount(" 450.50 ")!!, 0.0)
        listOf("", ".", "0", "-5", "1.2.3", "NaN", "Infinity").forEach { assertNull(it, parseAmount(it)) }
    }

    @Test
    fun formatMoney_groupsThousandsAndPutsTheMinusFirst() {
        assertEquals("LKR 1,250.00", formatMoney(1250.0, "LKR"))
        assertEquals("-LKR 40.00", formatMoney(-40.0, "LKR"))
        assertEquals("LKR 0.00", formatMoney(-0.001, "LKR"))
    }

    @Test
    fun plainAmount_canBeReadBackInAnyLanguage() {
        Locale.setDefault(Locale.GERMANY)
        assertEquals("1250.5", plainAmount(1250.5))
        assertEquals("1250", plainAmount(1250.0))
        assertEquals(1234567.89, parseAmount(plainAmount(1234567.89))!!, 0.0)
    }

    // --- CSV ---

    private val header = listOf("Date", "Type", "Title", "Category", "Account", "To account", "Amount")

    private fun csv(vararg transactions: Transaction) = CsvExport.toCsv(
        transactions.toList(), header, mapOf(1L to "Cash", 2L to "Bank, savings"), { it.type.name }, { it }
    ).removePrefix("\uFEFF").trimEnd().split("\r\n")

    @Test
    fun csv_hasAHeaderAndOneRowPerTransaction() {
        val food = Transaction(
            1, "Lunch", 450.5, "Food", dateOf(2026, 12, 10).timeInMillis, TransactionType.EXPENSE
        )
        assertEquals(
            listOf(
                "Date,Type,Title,Category,Account,To account,Amount",
                "2026-12-10,EXPENSE,Lunch,Food,Cash,,450.5",
                "2026-12-05,TRANSFER,,,Cash,\"Bank, savings\",100"
            ),
            csv(food, transfer(2, 100.0, from = 1, to = 2))
        )
    }

    @Test
    fun csv_quotesSpecialCharactersAndDisarmsFormulas() {
        fun titled(title: String) =
            Transaction(1, title, 1.0, "Food", dateOf(2026, 12, 10).timeInMillis, TransactionType.EXPENSE)

        assertTrue(csv(titled("The \"best\", cafe"))[1].contains("\"The \"\"best\"\", cafe\""))
        assertTrue(csv(titled("=HYPERLINK(1)"))[1].contains(",'=HYPERLINK(1),"))
    }

    // --- Days and times ---

    @Test
    fun pickedDay_keepsTheSameDateAndTimeOfDayEverywhere() {
        listOf("Asia/Colombo", "America/Los_Angeles", "Pacific/Auckland").forEach { name ->
            val zone = TimeZone.getTimeZone(name)
            val evening = Calendar.getInstance(zone).apply { clear(); set(2026, Calendar.DECEMBER, 18, 23, 30) }

            val picked = Days.toPicker(evening.timeInMillis, zone)
            assertEquals(name, evening.timeInMillis, Days.fromPicker(picked, evening.timeInMillis, zone))

            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = picked }
            assertEquals(name, 18, utc.get(Calendar.DAY_OF_MONTH))
        }
    }

    @Test
    fun reminderTime_isLaterTodayOrTomorrow() {
        val noon = dateOf(2026, 12, 18)
        val hour = 60 * 60 * 1000L

        assertEquals(8 * hour, ReminderTime.millisUntilNext(20 * 60, noon))
        assertEquals(23 * hour, ReminderTime.millisUntilNext(11 * 60, noon))
        assertEquals(24 * hour, ReminderTime.millisUntilNext(12 * 60, noon))
        assertEquals(noon.timeInMillis - 12 * hour, ReminderTime.startOfDay(noon))
    }

    @Test
    fun ids_neverRepeat() {
        val ids = List(1000) { Ids.next() }
        assertEquals(1000, ids.toSet().size)
        assertEquals(ids.sorted(), ids)
    }
}
