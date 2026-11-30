package com.minmtools.mount.model

import java.math.BigDecimal
import java.math.BigInteger
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

class Money(val currency: Currency) {
    // Keep the persisted unit stable across Android and JVM currency datasets.
    private val scale = when (currency.currencyCode) {
        "COP", "USD", "EUR" -> 2
        else -> error("Unsupported currency: ${currency.currencyCode}")
    }

    private val currencyCodeBoundary = Regex("""(?<=[A-Z])(?=[0-9])""")
    private val english = Regex("""-?(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:\.[0-9]{1,2})?""")
    private val colombian = Regex("""-?(?:[0-9]+|[0-9]{1,3}(?:\.[0-9]{3})+)(?:,[0-9]{1,2})?""")

    fun parse(text: String): Long? {
        val raw = text.trim()
        val normalized = when {
            english.matches(raw) -> raw.replace(",", "")
            colombian.matches(raw) -> raw.replace(".", "").replace(',', '.')
            else -> return null
        }
        return try {
            BigDecimal(normalized).movePointRight(scale).longValueExact()
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun format(minor: BigInteger): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        formatter.currency = currency
        formatter.minimumFractionDigits = scale
        formatter.maximumFractionDigits = scale
        val formatted = formatter.format(BigDecimal(minor, scale))
        return formatted.replace(currencyCodeBoundary, "\u00a0")
    }
}
