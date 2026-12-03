package com.financeapp.android.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

private val grouping: NumberFormat = NumberFormat.getIntegerInstance(Locale.US)

/**
 * Money is stored as integer cents (scale 2) regardless of the display
 * currency, so totals stay exact. Only the display changes when the user
 * picks a different currency or number of decimals.
 */
fun formatMoney(
    cents: Long,
    settings: AppSettings,
    privacy: Boolean = false,
): String {
    if (privacy) return "••••••"
    val decimals = settings.decimalPlaces.coerceIn(0, 2)
    val negative = cents < 0
    val absolute = kotlin.math.abs(cents)
    val whole = absolute / 100
    val fraction = absolute % 100
    val fractionText = when (decimals) {
        0 -> ""
        1 -> "." + (fraction / 10)
        else -> "." + fraction.toString().padStart(2, '0')
    }
    val number = grouping.format(whole) + fractionText
    val symbol = settings.currencySymbol.ifBlank { settings.currencyCode }
    val body = when {
        symbol.isBlank() -> number
        symbol in setOf("$", "€", "£", "¥", "₹", "₦") -> symbol + number
        else -> "$symbol $number"
    }
    return if (negative) "-$body" else body
}

fun parseAmountToCents(input: String): Long? {
    val cleaned = input
        .replace(",", "")
        .replace(" ", "")
        .replace("−", "-")
        .trim()
    if (cleaned.isEmpty() || cleaned == "-" || cleaned == ".") return null
    val decimal = cleaned.toBigDecimalOrNull() ?: return null
    if (decimal < BigDecimal.ZERO) return null
    return try {
        decimal.multiply(BigDecimal(100))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    } catch (_: ArithmeticException) {
        null
    }
}

fun centsToInput(cents: Long): String =
    BigDecimal.valueOf(cents, 2).stripTrailingZeros().toPlainString()

fun currencyLabel(settings: AppSettings): String =
    "${settings.currencyCode.ifBlank { "?" }} ${settings.currencySymbol}".trim()
