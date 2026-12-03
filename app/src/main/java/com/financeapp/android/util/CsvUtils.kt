package com.financeapp.android.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.financeapp.android.data.AppSettings
import com.financeapp.android.data.Entry
import com.financeapp.android.data.FinanceData
import com.financeapp.android.data.formatMoney
import com.financeapp.android.data.friendlyDate
import java.io.File

private fun csvCell(value: String): String {
    val escaped = value.replace("\"", "\"\"")
    return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) {
        "\"$escaped\""
    } else {
        escaped
    }
}

/** Writes the current ledger to a CSV file and opens the Android share sheet. */
fun shareCsv(context: Context, data: FinanceData, settings: AppSettings) {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "financeapp-ledger.csv")
    val header = "Date,Type,Category,Description,Amount,Currency,Status,Receipt"
    val rows = data.entries.map { entry ->
        val category = data.categoryName(entry.categoryId)
        listOf(
            friendlyDate(entry.dateEpochDay),
            if (entry.isIncome) "Income" else "Expense",
            category,
            entry.description,
            (if (entry.isIncome) "+" else "-") + formatMoney(entry.amountCents, settings),
            settings.currencyCode,
            entry.status,
            entry.receiptPath.orEmpty(),
        ).joinToString(",") { csvCell(it) }
    }
    file.writeText((listOf(header) + rows).joinToString("\n"), Charsets.UTF_8)

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "FinanceApp ledger")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share ledger"))
}

/** Entry point used when the user taps "Share CSV" inside the UI. */
fun shareCsv(context: Context, entries: List<Entry>, data: FinanceData, settings: AppSettings) {
    shareCsv(context, data.copy(entries = entries), settings)
}
