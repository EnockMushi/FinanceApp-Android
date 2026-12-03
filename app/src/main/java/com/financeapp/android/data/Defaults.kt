package com.financeapp.android.data

data class DefaultCategory(val name: String, val colorIndex: Int)

val DEFAULT_EXPENSE_CATEGORIES = listOf(
    DefaultCategory("Food & Dining", 0),
    DefaultCategory("Transportation", 1),
    DefaultCategory("Shopping", 2),
    DefaultCategory("Entertainment", 3),
    DefaultCategory("Utilities", 4),
    DefaultCategory("Health", 5),
    DefaultCategory("Rent/Mortgage", 6),
    DefaultCategory("Education", 7),
    DefaultCategory("Airtime & Data", 8),
    DefaultCategory("Bank Charges", 9),
    DefaultCategory("Other", 10),
)

val DEFAULT_INCOME_CATEGORIES = listOf(
    DefaultCategory("Salary", 0),
    DefaultCategory("Business", 1),
    DefaultCategory("Freelance", 2),
    DefaultCategory("Investments", 3),
    DefaultCategory("Rental Income", 4),
    DefaultCategory("Gifts", 5),
    DefaultCategory("Refunds", 6),
    DefaultCategory("Other", 10),
)

data class CurrencyPreset(
    val code: String,
    val symbol: String,
    val decimals: Int,
)

val CURRENCY_PRESETS = listOf(
    CurrencyPreset("TZS", "TSh", 0),
    CurrencyPreset("KES", "KSh", 2),
    CurrencyPreset("UGX", "USh", 0),
    CurrencyPreset("ZMW", "ZK", 2),
    CurrencyPreset("BWP", "P", 2),
    CurrencyPreset("ZAR", "R", 2),
    CurrencyPreset("NGN", "₦", 2),
    CurrencyPreset("USD", "$", 2),
    CurrencyPreset("EUR", "€", 2),
    CurrencyPreset("GBP", "£", 2),
    CurrencyPreset("INR", "₹", 2),
    CurrencyPreset("JPY", "¥", 0),
    CurrencyPreset("AED", "د.إ", 2),
)
