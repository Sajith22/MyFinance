package com.sajith.myfinance.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** The number the user typed, or null unless it's above zero. */
fun parseAmount(text: String): Double? =
    text.trim().toDoubleOrNull()?.takeIf { it > 0 && it.isFinite() }

/** For example "LKR 1,250.00", or "-LKR 40.00" below zero. */
fun formatMoney(amount: Double, currency: String): String {
    // So that a rounding leftover of -0.001 isn't shown as "-0.00"
    val rounded = Math.round(amount * 100) / 100.0
    val sign = if (rounded < 0) "-" else ""
    return "$sign$currency ${String.format(Locale.getDefault(), "%,.2f", Math.abs(rounded))}"
}

/** Without needless decimals, and always with a dot, so an amount field can read it back. */
fun plainAmount(amount: Double): String =
    DecimalFormat("0.##", DecimalFormatSymbols(Locale.ROOT)).format(amount)
