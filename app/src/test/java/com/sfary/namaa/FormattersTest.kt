package com.sfary.namaa

import com.sfary.namaa.core.Formatters
import com.sfary.namaa.data.settings.AppSettings
import com.sfary.namaa.data.settings.DateFormatPref
import com.sfary.namaa.data.settings.DigitsPref
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class FormattersTest {
    private val en = Locale.forLanguageTag("en-US")
    private val ar = Locale.forLanguageTag("ar")

    @Test fun moneyUsesCurrencyDigits() {
        val f = Formatters(en, AppSettings())
        assertEquals("1,250.50 USD", f.money(125050, "USD"))
        assertEquals("1.500 KWD", f.money(1500, "KWD"))
        assertEquals("1,500 JPY", f.money(1500, "JPY"))
        assertEquals("+12.00 USD", f.money(1200, "USD", signed = true))
        assertEquals("-12.00 USD", f.money(-1200, "USD", signed = true))
    }

    @Test fun digitPreferenceIsApplied() {
        val arabic = Formatters(en, AppSettings(digits = DigitsPref.ARABIC_INDIC))
        assertEquals("١٬٢٥٠٫٥٠ USD", arabic.money(125050, "USD"))
        val western = Formatters(ar, AppSettings(digits = DigitsPref.WESTERN))
        assertEquals(true, western.money(125050, "USD").startsWith("1"))
    }

    @Test fun dateFormatPreference() {
        val d = LocalDate.of(2026, 3, 9)
        assertEquals("09/03/2026", Formatters(en, AppSettings(dateFormat = DateFormatPref.DMY)).date(d))
        assertEquals("03/09/2026", Formatters(en, AppSettings(dateFormat = DateFormatPref.MDY)).date(d))
        assertEquals("2026-03-09", Formatters(en, AppSettings(dateFormat = DateFormatPref.YMD)).date(d))
        assertEquals("٠٩/٠٣/٢٠٢٦", Formatters(en, AppSettings(dateFormat = DateFormatPref.DMY, digits = DigitsPref.ARABIC_INDIC)).date(d))
    }
}
