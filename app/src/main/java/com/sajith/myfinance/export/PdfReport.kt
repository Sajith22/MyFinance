package com.sajith.myfinance.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.FinanceCalculator
import com.sajith.myfinance.domain.formatMoney
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.titleOf
import java.io.ByteArrayOutputStream
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** An A4 report: totals, spending by category, then every transaction. */
class PdfReport(
    private val context: Context,
    private val currency: String,
    private val period: String,
    private val transactions: List<Transaction>,
    private val accountNames: Map<Long, String>
) {

    /** A table column. [end] aligns its text to the right. */
    private class Column(val x: Float, val width: Float, val end: Boolean = false)

    private val document = PdfDocument()
    private var page: PdfDocument.Page? = null
    private var pageNumber = 0
    private var y = 0f
    private val canvas: Canvas get() = page!!.canvas

    private val normal = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; color = Color.BLACK }
    private val bold = TextPaint(normal).apply { typeface = Typeface.DEFAULT_BOLD }
    private val small = TextPaint(normal).apply { textSize = 9f; color = Color.DKGRAY }
    private val heading = TextPaint(bold).apply { textSize = 13f }
    private val title = TextPaint(bold).apply { textSize = 20f }
    private val line = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.5f }

    private val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())

    fun create(): ByteArray {
        try {
            newPage()
            writeSummary()
            writeCategories()
            writeTransactions()
            finishPage()
            return ByteArrayOutputStream().also(document::writeTo).toByteArray()
        } finally {
            document.close()
        }
    }

    private fun writeSummary() {
        text(context.getString(R.string.report_title), title, MARGIN, 24f)
        text(
            context.getString(R.string.report_period, period, dateFormat.format(Date())), small, MARGIN, 18f
        )
        y += 8f

        fun total(type: TransactionType) = transactions.filter { it.type == type }.sumOf { it.amount }
        val income = total(TransactionType.INCOME)
        val expenses = total(TransactionType.EXPENSE)
        val columns = listOf(Column(MARGIN, 160f), Column(MARGIN + 160f, 140f, end = true))
        row(columns, listOf(context.getString(R.string.income), formatMoney(income, currency)))
        row(columns, listOf(context.getString(R.string.expenses), formatMoney(expenses, currency)))
        row(columns, listOf(context.getString(R.string.report_net), formatMoney(income - expenses, currency)), bold)
    }

    private fun writeCategories() {
        val categories = FinanceCalculator.categoryBreakdown(transactions).categories
        if (categories.isEmpty()) return
        sectionHeading(R.string.spending_by_category)
        val columns = listOf(
            Column(MARGIN, 160f), Column(MARGIN + 160f, 140f, end = true), Column(MARGIN + 310f, 60f, end = true)
        )
        categories.forEach {
            row(
                columns,
                listOf(
                    context.categoryLabel(it.name),
                    formatMoney(it.amount, currency),
                    String.format(Locale.getDefault(), "%.1f%%", it.percentage)
                )
            )
        }
    }

    private fun writeTransactions() {
        sectionHeading(R.string.transactions)
        if (transactions.isEmpty()) {
            text(context.getString(R.string.no_transactions_title), normal, MARGIN, ROW_HEIGHT)
            return
        }
        val columns = listOf(
            Column(MARGIN, 76f),
            Column(MARGIN + 80f, 160f),
            Column(MARGIN + 244f, 84f),
            Column(MARGIN + 332f, 84f),
            Column(MARGIN + 420f, RIGHT - MARGIN - 420f, end = true)
        )
        fun header() {
            row(
                columns,
                listOf(
                    R.string.filter_date, R.string.field_title, R.string.filter_category,
                    R.string.account, R.string.filter_amount
                ).map(context::getString),
                bold
            )
        }
        header()
        transactions.forEach { t ->
            if (!hasRoom(ROW_HEIGHT)) {
                newPage()
                header()
            }
            val sign = when (t.type) {
                TransactionType.INCOME -> "+"
                TransactionType.EXPENSE -> "-"
                TransactionType.TRANSFER -> ""
            }
            row(
                columns,
                listOf(
                    dateFormat.format(Date(t.date)),
                    context.titleOf(t),
                    context.categoryLabel(t.category),
                    listOfNotNull(accountNames[t.accountId], t.toAccountId?.let { accountNames[it] })
                        .joinToString(" → "),
                    sign + formatMoney(t.amount, currency)
                )
            )
        }
    }

    private fun sectionHeading(textId: Int) {
        // Not at the very bottom of a page, away from what it introduces
        if (!hasRoom(ROW_HEIGHT * 4)) newPage()
        y += 14f
        text(context.getString(textId), heading, MARGIN, 20f)
    }

    private fun row(columns: List<Column>, values: List<String>, paint: TextPaint = normal) {
        if (!hasRoom(ROW_HEIGHT)) newPage()
        y += ROW_HEIGHT
        columns.zip(values) { column, value ->
            val fitted = TextUtils.ellipsize(value, paint, column.width, TextUtils.TruncateAt.END).toString()
            val x = if (column.end) column.x + column.width - paint.measureText(fitted) else column.x
            canvas.drawText(fitted, x, y - 5f, paint)
        }
        canvas.drawLine(MARGIN, y, RIGHT, y, line)
    }

    private fun text(value: String, paint: TextPaint, x: Float, height: Float) {
        y += height
        canvas.drawText(value, x, y - 5f, paint)
    }

    private fun hasRoom(height: Float) = y + height <= PAGE_HEIGHT - MARGIN - 16f

    private fun newPage() {
        finishPage()
        pageNumber++
        page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        y = MARGIN
    }

    private fun finishPage() {
        val current = page ?: return
        val number = pageNumber.toString()
        canvas.drawText(number, RIGHT - small.measureText(number), PAGE_HEIGHT - MARGIN, small)
        document.finishPage(current)
        page = null
    }

    private companion object {
        // A4 in points (1/72 inch)
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN = 36f
        const val RIGHT = PAGE_WIDTH - MARGIN
        const val ROW_HEIGHT = 18f
    }
}
