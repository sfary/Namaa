package com.sfary.namaa.domain

import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.Money
import com.sfary.namaa.domain.money.MoneyMath
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.domain.money.ParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.math.BigDecimal

class MoneyTest {
    @Test fun fractionDigitsFollowIso4217() {
        assertEquals(2, CurrencyRules.fractionDigits("USD"))
        assertEquals(3, CurrencyRules.fractionDigits("KWD"))
        assertEquals(0, CurrencyRules.fractionDigits("JPY"))
        assertEquals(2, CurrencyRules.fractionDigits("SAR"))
        assertEquals(2, CurrencyRules.fractionDigits("XYZ")) // unknown → 2
    }

    @Test fun parsesPlainAndGroupedInput() {
        assertEquals(ParseResult.Ok(125050), MoneyParser.parse("1,250.50", "USD"))
        assertEquals(ParseResult.Ok(125050), MoneyParser.parse("1250.5", "USD"))
        assertEquals(ParseResult.Ok(1200), MoneyParser.parse("12", "USD"))
        assertEquals(ParseResult.Ok(50), MoneyParser.parse(".5", "USD"))
        assertEquals(ParseResult.Ok(1500), MoneyParser.parse("1.5", "KWD"))
        assertEquals(ParseResult.Ok(1500), MoneyParser.parse("1500", "JPY"))
    }

    @Test fun parsesArabicIndicDigitsAndSeparators() {
        assertEquals(ParseResult.Ok(125050), MoneyParser.parse("١٬٢٥٠٫٥٠", "USD"))
        assertEquals(ParseResult.Ok(99), MoneyParser.parse("۰٫۹۹", "USD"))
    }

    @Test fun rejectsInvalidInput() {
        assertEquals(ParseResult.Empty, MoneyParser.parse("  ", "USD"))
        assertEquals(ParseResult.Invalid, MoneyParser.parse("12a", "USD"))
        assertEquals(ParseResult.Invalid, MoneyParser.parse("1.2.3", "USD"))
        assertEquals(ParseResult.Invalid, MoneyParser.parse("-5", "USD"))
        assertEquals(ParseResult.Ok(-500), MoneyParser.parse("-5", "USD", allowNegative = true))
        assertEquals(ParseResult.TooManyDecimals(2), MoneyParser.parse("1.005", "USD"))
        assertEquals(ParseResult.TooManyDecimals(0), MoneyParser.parse("1.5", "JPY"))
        assertEquals(ParseResult.Ok(100), MoneyParser.parse("1.000", "USD")) // trailing zeros fine
        assertEquals(ParseResult.TooLarge, MoneyParser.parse("99999999999999999", "USD"))
    }

    @Test fun editableRoundTrip() {
        assertEquals("1250.50", MoneyParser.toEditable(125050, "USD"))
        assertEquals("0.005", MoneyParser.toEditable(5, "KWD"))
        assertEquals("1500", MoneyParser.toEditable(1500, "JPY"))
        assertEquals(BigDecimal("-3.25"), Money(-325, "USD").toBigDecimal())
    }

    @Test fun arithmeticIsExactAndCurrencySafe() {
        val a = Money(10_10, "USD"); val b = Money(20_20, "USD")
        assertEquals(Money(30_30, "USD"), a + b)
        assertEquals(Money(-10_10, "USD"), a - b)
        assertThrows(IllegalArgumentException::class.java) { a + Money(1, "EUR") }
        assertThrows(ArithmeticException::class.java) { Money(Long.MAX_VALUE, "USD") + Money(1, "USD") }
        assertThrows(IllegalArgumentException::class.java) { Money(1, "usd") }
    }

    @Test fun percentagesAndRatios() {
        assertEquals(25, MoneyMath.percent(250, 1000))
        assertEquals(67, MoneyMath.percent(2, 3))
        assertEquals(150, MoneyMath.percent(1500, 1000))
        assertNull(MoneyMath.percent(5, 0))
        assertEquals(BigDecimal("0.3333"), MoneyMath.ratio(1, 3))
        assertEquals(6000L, MoneyMath.sum(listOf(1000L, 2000L, 3000L)))
    }
}
