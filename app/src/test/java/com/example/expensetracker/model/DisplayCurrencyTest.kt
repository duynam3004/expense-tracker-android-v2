package com.example.expensetracker.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayCurrencyTest {

    @Test
    fun `defaults to USD and falls back for unknown codes`() {
        assertEquals(DisplayCurrency.USD, DisplayCurrency.default)
        assertEquals(DisplayCurrency.USD, DisplayCurrency.fromCode(null))
        assertEquals(DisplayCurrency.USD, DisplayCurrency.fromCode("XYZ"))
        assertEquals(DisplayCurrency.GBP, DisplayCurrency.fromCode("GBP"))
    }

    @Test
    fun `maps every code back to its currency`() {
        DisplayCurrency.entries.forEach { currency ->
            assertEquals(currency, DisplayCurrency.fromCode(currency.code))
        }
    }

    @Test
    fun `formats USD with two decimals and grouping`() {
        assertEquals("$1,234.56", DisplayCurrency.USD.format(123_456L))
        assertEquals("$0.00", DisplayCurrency.USD.format(0L))
        assertEquals("$0.05", DisplayCurrency.USD.format(5L))
    }

    @Test
    fun `formats expenses with a leading minus sign`() {
        assertEquals("-$12.50", DisplayCurrency.USD.formatExpense(1250L))
        val euro = DisplayCurrency.EUR.formatExpense(1250L)
        assertTrue(euro.startsWith("-"))
        assertTrue(euro.contains("12,50"))
        assertTrue(euro.contains("€"))
    }

    @Test
    fun `formats other supported currencies with their local conventions`() {
        val euro = DisplayCurrency.EUR.format(123_456L)
        assertTrue(euro.contains("1.234,56"))
        assertTrue(euro.contains("€"))

        val pound = DisplayCurrency.GBP.format(123_456L)
        assertTrue(pound.contains("£"))
        assertTrue(pound.contains("1,234.56"))

        val rupee = DisplayCurrency.INR.format(123_456L)
        assertTrue(rupee.contains("₹"))
        assertTrue(rupee.contains("1,234.56"))

        val naira = DisplayCurrency.NGN.format(12_345L)
        assertTrue(naira.contains("123.45"))
        assertFalse(naira.contains("$"))
    }

    @Test
    fun `every supported currency uses exactly two fraction digits`() {
        DisplayCurrency.entries.forEach { currency ->
            val formatted = currency.format(5L)
            assertTrue("$currency should show hundredths: $formatted", formatted.contains("05"))
        }
    }
}
