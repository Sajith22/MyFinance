package com.sajith.myfinance.export

import com.sajith.myfinance.MyFinanceApp
import com.sajith.myfinance.R
import com.sajith.myfinance.domain.CsvExport
import com.sajith.myfinance.domain.FinanceCalculator
import com.sajith.myfinance.domain.TimeFrame
import com.sajith.myfinance.domain.newestFirst
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.ui.accountLabel
import com.sajith.myfinance.ui.categoryLabel
import com.sajith.myfinance.ui.labelOf
import com.sajith.myfinance.ui.localized
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Makes CSV and PDF files of the user's transactions, in the app's language. */
class ReportExporter(private val app: MyFinanceApp) {

    suspend fun csv(timeFrame: TimeFrame): String = withContext(Dispatchers.Default) {
        val context = app.localized()
        CsvExport.toCsv(
            transactions = transactionsIn(timeFrame),
            header = listOf(
                R.string.filter_date, R.string.filter_type, R.string.field_title, R.string.filter_category,
                R.string.account, R.string.to_account, R.string.filter_amount
            ).map(context::getString),
            accountNames = accountNames(),
            typeName = { context.getString(labelOf(it.type)) },
            categoryName = context::categoryLabel
        )
    }

    suspend fun pdf(timeFrame: TimeFrame): ByteArray = withContext(Dispatchers.Default) {
        PdfReport(
            context = app.localized(),
            currency = app.settingsRepository.settings.value.currency,
            period = app.localized().getString(labelOf(timeFrame)),
            transactions = transactionsIn(timeFrame),
            accountNames = accountNames()
        ).create()
    }

    private suspend fun transactionsIn(timeFrame: TimeFrame): List<Transaction> =
        FinanceCalculator
            .inTimeFrame(app.transactionRepository.observeAll().first(), timeFrame, Calendar.getInstance())
            .sortedWith(newestFirst)

    private suspend fun accountNames(): Map<Long, String> {
        val context = app.localized()
        return app.database.accountDao().observeAll().first().associate { it.id to context.accountLabel(it) }
    }
}
