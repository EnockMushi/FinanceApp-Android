package com.financeapp.android.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

val MONTH_LABEL: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
val SHORT_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM", Locale.US)
val DAY_LABEL: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)

fun monthKey(month: YearMonth): String = "%04d-%02d".format(month.year, month.monthValue)

fun monthFromKey(key: String): YearMonth = runCatching {
    YearMonth.of(key.substring(0, 4).toInt(), key.substring(5, 7).toInt())
}.getOrDefault(YearMonth.now())

fun monthLabel(month: YearMonth): String = month.format(MONTH_LABEL)

fun monthShort(month: YearMonth): String = month.format(SHORT_MONTH)

fun LocalDate.inMonth(month: YearMonth): Boolean = YearMonth.from(this) == month

fun Entry.localDate(): LocalDate = LocalDate.ofEpochDay(dateEpochDay)

fun monthSnapshot(
    entries: List<Entry>,
    month: YearMonth,
    today: LocalDate = LocalDate.now(),
): MonthSnapshot {
    var income = 0L
    var expectedIncome = 0L
    var expenses = 0L
    var planned = 0L
    var count = 0
    for (entry in entries) {
        if (!entry.localDate().inMonth(month)) continue
        count++
        if (entry.isIncome) {
            if (entry.status == STATUS_RECEIVED) income += entry.amountCents
            else expectedIncome += entry.amountCents
        } else {
            if (entry.status == STATUS_COMPLETED) expenses += entry.amountCents
            else planned += entry.amountCents
        }
    }
    val days = when {
        month == YearMonth.from(today) -> today.dayOfMonth
        month.isAfter(YearMonth.from(today)) -> 1
        else -> month.lengthOfMonth()
    }.coerceAtLeast(1)
    return MonthSnapshot(
        month = month,
        incomeCents = income,
        expectedIncomeCents = expectedIncome,
        expenseCents = expenses,
        plannedExpenseCents = planned,
        netCents = income - expenses,
        dailyAverageCents = expenses / days,
        transactionCount = count,
    )
}

fun monthlyBars(
    entries: List<Entry>,
    endMonth: YearMonth,
    count: Int = 6,
): List<MonthBar> {
    val months = (count - 1 downTo 0).map { endMonth.minusMonths(it.toLong()) }
    val grouped = entries.groupBy { YearMonth.from(it.localDate()) }
    return months.map { month ->
        var income = 0L
        var expense = 0L
        for (entry in grouped[month].orEmpty()) {
            if (!entry.isActual) continue
            if (entry.isIncome) income += entry.amountCents else expense += entry.amountCents
        }
        MonthBar(month.year, month.monthValue, income, expense)
    }
}

data class DateRange(val start: LocalDate, val end: LocalDate) {
    operator fun contains(date: LocalDate): Boolean =
        !date.isBefore(start) && !date.isAfter(end)
}

data class RangeSummary(
    val incomeCents: Long,
    val expenseCents: Long,
    val expectedIncomeCents: Long,
    val plannedExpenseCents: Long,
    val count: Int,
) {
    val netCents: Long get() = incomeCents - expenseCents
    val savingsRate: Float
        get() = if (incomeCents <= 0L) 0f else (netCents.toFloat() / incomeCents).coerceIn(-1f, 1f)
}

fun rangeSummary(entries: List<Entry>, range: DateRange): RangeSummary {
    var income = 0L
    var expense = 0L
    var expected = 0L
    var planned = 0L
    var count = 0
    for (entry in entries) {
        if (entry.localDate() !in range) continue
        count++
        if (entry.isIncome) {
            if (entry.status == STATUS_RECEIVED) income += entry.amountCents else expected += entry.amountCents
        } else {
            if (entry.status == STATUS_COMPLETED) expense += entry.amountCents else planned += entry.amountCents
        }
    }
    return RangeSummary(income, expense, expected, planned, count)
}

enum class RangePreset(val label: String) {
    THIS_MONTH("This month"),
    LAST_MONTH("Last month"),
    LAST_90("Last 90 days"),
    THIS_YEAR("This year"),
    ALL_TIME("All time"),
}

fun rangeFor(
    preset: RangePreset,
    entries: List<Entry>,
    today: LocalDate = LocalDate.now(),
): DateRange = when (preset) {
    RangePreset.THIS_MONTH -> DateRange(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()))
    RangePreset.LAST_MONTH -> {
        val last = YearMonth.from(today).minusMonths(1)
        DateRange(last.atDay(1), last.atEndOfMonth())
    }
    RangePreset.LAST_90 -> DateRange(today.minusDays(89), today)
    RangePreset.THIS_YEAR -> DateRange(LocalDate.of(today.year, 1, 1), LocalDate.of(today.year, 12, 31))
    RangePreset.ALL_TIME -> {
        val dates = entries.map { it.localDate() }
        if (dates.isEmpty()) DateRange(today.minusMonths(6), today)
        else DateRange(dates.min(), dates.max())
    }
}

fun categoryTotals(
    entries: List<Entry>,
    categories: List<Category>,
    type: String,
    range: DateRange,
): List<CategoryTotal> {
    val byId = categories.associateBy { it.id }
    val totals = LinkedHashMap<Long, Long>()
    var grandTotal = 0L
    for (entry in entries) {
        if (!entry.isActual || entry.type != type) continue
        if (entry.localDate() !in range) continue
        totals[entry.categoryId] = (totals[entry.categoryId] ?: 0L) + entry.amountCents
        grandTotal += entry.amountCents
    }
    return totals.map { (id, amount) ->
        val category = byId[id]
        CategoryTotal(
            categoryId = id,
            name = category?.name ?: "Uncategorised",
            colorIndex = category?.colorIndex ?: 0,
            amountCents = amount,
            share = if (grandTotal <= 0L) 0f else amount.toFloat() / grandTotal,
        )
    }.sortedByDescending { it.amountCents }
}

fun budgetRows(
    entries: List<Entry>,
    categories: List<Category>,
    budgets: List<Budget>,
    month: YearMonth,
): List<BudgetRow> {
    val key = monthKey(month)
    val budgetByCategory = budgets
        .filter { it.monthKey == key }
        .associate { it.categoryId to it.amountCents }
    val spentByCategory = HashMap<Long, Long>()
    for (entry in entries) {
        if (entry.isIncome || entry.status != STATUS_COMPLETED) continue
        if (!entry.localDate().inMonth(month)) continue
        spentByCategory[entry.categoryId] =
            (spentByCategory[entry.categoryId] ?: 0L) + entry.amountCents
    }
    return categories.map { category ->
        BudgetRow(
            categoryId = category.id,
            name = category.name,
            colorIndex = category.colorIndex,
            spentCents = spentByCategory[category.id] ?: 0L,
            budgetCents = budgetByCategory[category.id] ?: 0L,
        )
    }.sortedWith(
        compareByDescending<BudgetRow> { it.budgetCents > 0L }
            .thenByDescending { it.spentCents }
            .thenBy { it.name },
    )
}

fun monthlyBarsForRange(
    entries: List<Entry>,
    range: DateRange,
    maxMonths: Int = 12,
): List<MonthBar> {
    val start = YearMonth.from(range.start)
    val end = YearMonth.from(range.end)
    var months = generateSequence(start) { current ->
        if (current < end) current.plusMonths(1) else null
    }.toList()
    if (months.size > maxMonths) months = months.takeLast(maxMonths)
    val grouped = entries.groupBy { YearMonth.from(it.localDate()) }
    return months.map { month ->
        var income = 0L
        var expense = 0L
        for (entry in grouped[month].orEmpty()) {
            if (!entry.isActual) continue
            if (entry.isIncome) income += entry.amountCents else expense += entry.amountCents
        }
        MonthBar(month.year, month.monthValue, income, expense)
    }
}

fun nextRecurringDate(date: LocalDate, frequency: String): LocalDate = when (frequency) {
    FREQ_DAILY -> date.plusDays(1)
    FREQ_WEEKLY -> date.plusWeeks(1)
    FREQ_QUARTERLY -> date.plusMonths(3)
    FREQ_YEARLY -> date.plusYears(1)
    else -> date.plusMonths(1)
}

fun frequencyLabel(frequency: String): String = when (frequency) {
    FREQ_DAILY -> "Daily"
    FREQ_WEEKLY -> "Weekly"
    FREQ_MONTHLY -> "Monthly"
    FREQ_QUARTERLY -> "Quarterly"
    FREQ_YEARLY -> "Yearly"
    else -> frequency.replaceFirstChar { it.uppercase() }
}

fun friendlyDate(epochDay: Long): String {
    val date = LocalDate.ofEpochDay(epochDay)
    val today = LocalDate.now()
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(DAY_LABEL)
    }
}

fun longDate(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(DAY_LABEL)

fun greeting(): String {
    val hour = java.time.LocalTime.now().hour
    return when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
}
