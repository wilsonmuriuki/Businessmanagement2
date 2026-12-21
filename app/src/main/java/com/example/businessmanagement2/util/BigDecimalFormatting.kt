package com.example.businessmanagement2.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object BigDecimalFormatting {

    private val kesFormatter: DecimalFormat by lazy {
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ','
            decimalSeparator = '.'
        }
        DecimalFormat("#,##0.00", symbols).apply {
            roundingMode = RoundingMode.HALF_UP
        }
    }

    /**
     * Formats a BigDecimal amount as KES currency (e.g. "KES 1,234.50" or "1,234.50").
     */
    fun formatKes(amount: BigDecimal?, includeSymbol: Boolean = true): String {
        val value = amount ?: BigDecimal.ZERO
        val formatted = kesFormatter.format(value)
        return if (includeSymbol) "KES $formatted" else formatted
    }

    /**
     * Formats a quantity value with appropriate decimal places based on the QuantityUnit.
     */
    fun formatQuantity(quantity: BigDecimal?, unit: QuantityUnit): String {
        val value = quantity ?: BigDecimal.ZERO
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ','
            decimalSeparator = '.'
        }
        val pattern = if (unit.decimalPlaces > 0) {
            "#,##0." + "0".repeat(unit.decimalPlaces)
        } else {
            "#,##0"
        }
        val formatter = DecimalFormat(pattern, symbols).apply {
            roundingMode = RoundingMode.HALF_UP
        }
        return "${formatter.format(value)} ${unit.symbol}"
    }

    /**
     * Parses a string input into a BigDecimal safely, returning ZERO if invalid.
     */
    fun parseBigDecimal(input: String?): BigDecimal {
        if (input.isNullOrBlank()) return BigDecimal.ZERO
        return try {
            BigDecimal(input.trim().replace(",", ""))
        } catch (e: NumberFormatException) {
            BigDecimal.ZERO
        }
    }
}
