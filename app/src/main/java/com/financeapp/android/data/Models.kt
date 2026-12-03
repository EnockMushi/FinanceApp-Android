package com.financeapp.android.data

import java.time.YearMonth

const val TYPE_INCOME = "income"
const val TYPE_EXPENSE = "expense"

const val STATUS_RECEIVED = "received"
const val STATUS_EXPECTED = "expected"
const val STATUS_COMPLETED = "completed"
const val STATUS_PLANNED = "planned"

const val FREQ_DAILY = "daily"
const val FREQ_WEEKLY = "weekly"
const val FREQ_MONTHLY = "monthly"
const val FREQ_QUARTERLY = "quarterly"
const val FREQ_YEARLY = "yearly"

fun defaultStatus(type: String): String =
    if (type == TYPE_INCOME) STATUS_RECEIVED else STATUS_COMPLETED

fun statusLabel(type: String, status: String): String = when (status) {
    STATUS_RECEIVED -> "Received"
    STATUS_EXPECTED -> "Expected"
    STATUS_COMPLETED -> "Completed"
    STATUS_PLANNED -> "Planned"
    "pending" -> "Pending"
    "partially_paid" -> "Partially paid"
    "paid" -> "Paid"
    else -> status.replaceFirstChar { it.uppercase() }
}

data class Category(
    val id: Long,
    val name: String,
    val colorIndex: Int,
)

data class Entry(
    val id: Long = 0L,
    val type: String,
    val categoryId: Long,
    val amountCents: Long,
    val description: String = "",
    val dateEpochDay: Long,
    val status: String = defaultStatus(type),
    val receiptPath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val isIncome: Boolean get() = type == TYPE_INCOME
    val isActual: Boolean
        get() = status == STATUS_RECEIVED || status == STATUS_COMPLETED
}

data class Budget(
    val id: Long = 0L,
    val categoryId: Long,
    val monthKey: String,
    val amountCents: Long,
)

data class Debt(
    val id: Long = 0L,
    val creditor: String,
    val amountCents: Long,
    val remainingCents: Long,
    val dueEpochDay: Long? = null,
    val description: String = "",
    val status: String = "pending",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val paidCents: Long get() = (amountCents - remainingCents).coerceAtLeast(0L)
    val progress: Float get() = if (amountCents <= 0) 0f else (paidCents.toFloat() / amountCents).coerceIn(0f, 1f)
}

data class DebtPayment(
    val id: Long = 0L,
    val debtId: Long,
    val amountCents: Long,
    val dateEpochDay: Long,
    val note: String = "",
)

data class RecurringEntry(
    val id: Long = 0L,
    val type: String,
    val categoryId: Long,
    val amountCents: Long,
    val description: String = "",
    val frequency: String = FREQ_MONTHLY,
    val startEpochDay: Long,
    val nextEpochDay: Long,
    val status: String = defaultStatus(type),
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

data class FinanceData(
    val categories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val entries: List<Entry> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val debtPayments: List<DebtPayment> = emptyList(),
    val recurring: List<RecurringEntry> = emptyList(),
) {
    fun category(id: Long): Category? =
        categories.firstOrNull { it.id == id } ?: incomeCategories.firstOrNull { it.id == id }

    fun categoryName(id: Long): String = category(id)?.name ?: "Uncategorised"
}

data class AppSettings(
    val currencyCode: String = "TZS",
    val currencySymbol: String = "TSh",
    val decimalPlaces: Int = 0,
    val monthlyGoalCents: Long = 0L,
    val themeMode: String = "system",
    val privacyMode: Boolean = false,
    val displayName: String = "",
)

data class MonthSnapshot(
    val month: YearMonth,
    val incomeCents: Long,
    val expectedIncomeCents: Long,
    val expenseCents: Long,
    val plannedExpenseCents: Long,
    val netCents: Long,
    val dailyAverageCents: Long,
    val transactionCount: Int,
)

data class MonthBar(
    val year: Int,
    val month: Int,
    val incomeCents: Long,
    val expenseCents: Long,
)

data class CategoryTotal(
    val categoryId: Long,
    val name: String,
    val colorIndex: Int,
    val amountCents: Long,
    val share: Float,
)

data class BudgetRow(
    val categoryId: Long,
    val name: String,
    val colorIndex: Int,
    val spentCents: Long,
    val budgetCents: Long,
) {
    val remainingCents: Long get() = budgetCents - spentCents
    val progress: Float get() = if (budgetCents <= 0L) 0f else (spentCents.toFloat() / budgetCents).coerceIn(0f, 1f)
    val overBudget: Boolean get() = budgetCents > 0L && spentCents > budgetCents
}

fun centsText(cents: Long): String {
    val negative = cents < 0
    val abs = kotlin.math.abs(cents)
    val whole = abs / 100
    val frac = abs % 100
    val body = if (frac == 0L) whole.toString() else "$whole.${frac.toString().padStart(2, '0')}"
    return if (negative) "-$body" else body
}
