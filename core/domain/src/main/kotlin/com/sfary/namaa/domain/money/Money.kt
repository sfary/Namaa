package com.sfary.namaa.domain.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Currency

/**
 * An exact monetary amount: [minor] units (e.g. cents, fils) of an ISO-4217 [currency].
 * Floating point is never used to hold money anywhere in Namaa.
 */
data class Money(val minor: Long, val currency: String) {
    init {
        require(currency.length == 3 && currency.all { it in 'A'..'Z' }) { "Invalid currency code: $currency" }
    }

    operator fun plus(other: Money): Money {
        requireSameCurrency(other)
        return Money(Math.addExact(minor, other.minor), currency)
    }

    operator fun minus(other: Money): Money {
        requireSameCurrency(other)
        return Money(Math.subtractExact(minor, other.minor), currency)
    }

    operator fun unaryMinus(): Money = Money(Math.negateExact(minor), currency)

    val isNegative: Boolean get() = minor < 0
    val isZero: Boolean get() = minor == 0L

    /** Exact decimal value, e.g. 12345 minor USD → 123.45 */
    fun toBigDecimal(): BigDecimal = BigDecimal.valueOf(minor, CurrencyRules.fractionDigits(currency))

    private fun requireSameCurrency(other: Money) {
        require(currency == other.currency) { "Cannot combine $currency with ${other.currency}" }
    }

    companion object {
        fun zero(currency: String) = Money(0, currency)
    }
}

object CurrencyRules {
    /** Number of minor-unit digits for a currency (KWD=3, JPY=0, USD=2). Unknown codes default to 2. */
    fun fractionDigits(currency: String): Int = try {
        Currency.getInstance(currency).defaultFractionDigits.let { if (it < 0) 2 else it }
    } catch (e: IllegalArgumentException) {
        2
    }

    fun isKnown(currency: String): Boolean = try {
        Currency.getInstance(currency); true
    } catch (e: IllegalArgumentException) {
        false
    }

    /** All ISO currencies known to the runtime, sorted by code. */
    fun allCodes(): List<String> = Currency.getAvailableCurrencies().map { it.currencyCode }.sorted()
}

sealed class ParseResult {
    data class Ok(val minor: Long) : ParseResult()
    data object Empty : ParseResult()
    data object Invalid : ParseResult()
    data class TooManyDecimals(val allowed: Int) : ParseResult()
    data object TooLarge : ParseResult()
}

object MoneyParser {
    /** Largest accepted absolute amount in minor units (keeps sums far from Long overflow). */
    const val MAX_MINOR: Long = 999_999_999_999_999L

    /**
     * Parses user input such as "1,250.5", "١٬٢٥٠٫٥" or "  12 " into minor units of [currency].
     * Grouping separators are ignored; '.' or the Arabic decimal separator '٫' is the decimal point.
     * Input with more decimals than the currency allows is rejected rather than silently rounded.
     */
    fun parse(input: String, currency: String, allowNegative: Boolean = false): ParseResult {
        val normalized = normalizeDigits(input).replace(",", "").replace("\u066C", "").replace(" ", "")
            .replace("\u00A0", "").replace("\u066B", ".").trim()
        if (normalized.isEmpty()) return ParseResult.Empty
        if (!Regex("""^-?\d*(\.\d*)?$""").matches(normalized) || normalized == "." || normalized == "-" || normalized == "-.") {
            return ParseResult.Invalid
        }
        val value = try { BigDecimal(normalized) } catch (e: NumberFormatException) { return ParseResult.Invalid }
        if (value.signum() < 0 && !allowNegative) return ParseResult.Invalid
        val digits = CurrencyRules.fractionDigits(currency)
        if (value.stripTrailingZeros().scale() > digits) return ParseResult.TooManyDecimals(digits)
        val minor = try {
            value.setScale(digits, RoundingMode.UNNECESSARY).unscaledValue().longValueExact()
        } catch (e: ArithmeticException) {
            return ParseResult.TooLarge
        }
        if (minor > MAX_MINOR || minor < -MAX_MINOR) return ParseResult.TooLarge
        return ParseResult.Ok(minor)
    }

    /** Converts Arabic-Indic (U+0660..0669) and Extended Arabic-Indic (U+06F0..06F9) digits to ASCII. */
    fun normalizeDigits(s: String): String = buildString(s.length) {
        for (c in s) {
            append(
                when (c) {
                    in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
                    in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
                    else -> c
                }
            )
        }
    }

    /** Plain editable representation of a minor amount, e.g. 125050 USD → "1250.50" (no grouping). */
    fun toEditable(minor: Long, currency: String): String =
        BigDecimal.valueOf(minor, CurrencyRules.fractionDigits(currency)).toPlainString()
}

object MoneyMath {
    fun sum(values: Iterable<Long>): Long = values.fold(0L) { acc, v -> Math.addExact(acc, v) }

    /**
     * Integer percentage part/whole*100, rounded half-even, or null when whole is 0.
     * Uses BigDecimal so no precision is lost for large amounts.
     */
    fun percent(part: Long, whole: Long): Int? {
        if (whole == 0L) return null
        return BigDecimal.valueOf(part).multiply(BigDecimal(100))
            .divide(BigDecimal.valueOf(whole), 0, RoundingMode.HALF_EVEN).toInt()
    }

    /** Ratio with [scale] decimals (e.g. savings rate 0.2350), null when whole is 0. */
    fun ratio(part: Long, whole: Long, scale: Int = 4): BigDecimal? {
        if (whole == 0L) return null
        return BigDecimal.valueOf(part).divide(BigDecimal.valueOf(whole), scale, RoundingMode.HALF_EVEN)
    }
}
