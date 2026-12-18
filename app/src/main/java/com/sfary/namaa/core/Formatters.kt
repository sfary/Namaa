package com.sfary.namaa.core

import com.sfary.namaa.data.settings.AppSettings
import com.sfary.namaa.data.settings.DigitsPref
import com.sfary.namaa.domain.money.CurrencyRules
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Locale-aware formatting of money, numbers, dates and times that honours the user's digit and
 * date-format preferences. Currency codes stay Latin (e.g. "1,250.00 SAR" / "١٬٢٥٠٫٠٠ SAR").
 */
class Formatters(baseLocale: Locale, private val settings: AppSettings) {
    val locale: Locale = when (settings.digits) {
        DigitsPref.DEFAULT -> baseLocale
        DigitsPref.WESTERN -> Locale.Builder().setLocale(baseLocale).setUnicodeLocaleKeyword("nu", "latn").build()
        DigitsPref.ARABIC_INDIC -> Locale.Builder().setLocale(baseLocale).setUnicodeLocaleKeyword("nu", "arab").build()
    }

    private val symbols = DecimalFormatSymbols.getInstance(locale)
    private val decimalStyle = DecimalStyle.of(locale)

    private val dateFormatter: DateTimeFormatter =
        (settings.dateFormat.pattern?.let { DateTimeFormatter.ofPattern(it, locale) }
            ?: DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)).withDecimalStyle(decimalStyle)
    private val longDateFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", locale).withDecimalStyle(decimalStyle)
    private val monthFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", locale).withDecimalStyle(decimalStyle)
    private val shortDayFormatter = DateTimeFormatter.ofPattern("EEE d MMM", locale).withDecimalStyle(decimalStyle)
    private val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).withDecimalStyle(decimalStyle)

    fun amount(minor: Long, currency: String): String {
        val digits = CurrencyRules.fractionDigits(currency)
        val df = DecimalFormat("#,##0" + if (digits > 0) "." + "0".repeat(digits) else "", symbols)
        return df.format(BigDecimal.valueOf(minor, digits))
    }

    /** "1,250.00 USD"; with [signed] a leading + for positive values. */
    fun money(minor: Long, currency: String, signed: Boolean = false): String {
        val sign = if (signed && minor > 0) "+" else ""
        return "$sign${amount(minor, currency)} $currency"
    }

    fun number(value: Long): String = NumberFormat.getIntegerInstance(locale).format(value)
    fun percent(value: Int): String = NumberFormat.getIntegerInstance(locale).format(value) + "%"
    fun date(d: LocalDate): String = dateFormatter.format(d)
    fun longDate(d: LocalDate): String = longDateFormatter.format(d)
    fun shortDay(d: LocalDate): String = shortDayFormatter.format(d)
    fun month(d: LocalDate): String = monthFormatter.format(d)
    fun time(t: LocalTime): String = timeFormatter.format(t)
    fun time(minutes: Int): String = time(LocalTime.of(minutes / 60, minutes % 60))
    fun dateTime(dt: LocalDateTime): String = date(dt.toLocalDate()) + " " + time(dt.toLocalTime())
    fun pattern(p: String, d: LocalDate): String = DateTimeFormatter.ofPattern(p, locale).withDecimalStyle(decimalStyle).format(d)
}
