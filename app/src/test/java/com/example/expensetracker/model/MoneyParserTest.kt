package com.example.expensetracker.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyParserTest {

    @Test
    fun `parses whole amounts as minor units`() {
        assertEquals(AmountParseResult.Success(1200L), MoneyParser.parse("12"))
        assertEquals(AmountParseResult.Success(100L), MoneyParser.parse("1"))
        assertEquals(AmountParseResult.Success(500L), MoneyParser.parse("5.00"))
    }

    @Test
    fun `parses one and two decimal places`() {
        assertEquals(AmountParseResult.Success(1250L), MoneyParser.parse("12.5"))
        assertEquals(AmountParseResult.Success(1250L), MoneyParser.parse("12.50"))
        assertEquals(AmountParseResult.Success(1L), MoneyParser.parse("0.01"))
        assertEquals(AmountParseResult.Success(10L), MoneyParser.parse("0.1"))
    }

    @Test
    fun `accepts comma as a decimal separator`() {
        assertEquals(AmountParseResult.Success(1250L), MoneyParser.parse("12,5"))
        assertEquals(AmountParseResult.Success(1250L), MoneyParser.parse("12,50"))
    }

    @Test
    fun `ignores surrounding whitespace`() {
        assertEquals(AmountParseResult.Success(1250L), MoneyParser.parse("  12.50  "))
    }

    @Test
    fun `accepts the maximum supported amount`() {
        assertEquals(
            AmountParseResult.Success(MoneyParser.MAX_AMOUNT_MINOR),
            MoneyParser.parse("999999999.99"),
        )
    }

    @Test
    fun `rejects zero amounts`() {
        assertEquals(AmountParseResult.Failure(AmountError.NOT_POSITIVE), MoneyParser.parse("0"))
        assertEquals(AmountParseResult.Failure(AmountError.NOT_POSITIVE), MoneyParser.parse("0.00"))
        assertEquals(AmountParseResult.Failure(AmountError.NOT_POSITIVE), MoneyParser.parse("000.0"))
    }

    @Test
    fun `reports blank input`() {
        assertEquals(AmountParseResult.Failure(AmountError.BLANK), MoneyParser.parse(""))
        assertEquals(AmountParseResult.Failure(AmountError.BLANK), MoneyParser.parse("   "))
    }

    @Test
    fun `rejects malformed input`() {
        val malformed = listOf("abc", "-5", "+5", "12.", ".50", "12..3", "$12", "1 2", "1,234.56")
        malformed.forEach { input ->
            assertEquals(
                "Expected $input to be invalid",
                AmountParseResult.Failure(AmountError.INVALID),
                MoneyParser.parse(input),
            )
        }
    }

    @Test
    fun `rejects more than two decimal places`() {
        assertEquals(
            AmountParseResult.Failure(AmountError.TOO_MANY_DECIMALS),
            MoneyParser.parse("12.345"),
        )
        assertEquals(
            AmountParseResult.Failure(AmountError.TOO_MANY_DECIMALS),
            MoneyParser.parse("12,345"),
        )
    }

    @Test
    fun `rejects amounts above the supported maximum`() {
        assertEquals(
            AmountParseResult.Failure(AmountError.TOO_LARGE),
            MoneyParser.parse("1000000000.00"),
        )
        assertEquals(
            AmountParseResult.Failure(AmountError.TOO_LARGE),
            MoneyParser.parse("999999999999999999999999999"),
        )
    }

    @Test
    fun `formats minor units as plain dot decimals for the edit form`() {
        assertEquals("12.50", MoneyParser.formatInput(1250L))
        assertEquals("12.05", MoneyParser.formatInput(1205L))
        assertEquals("0.05", MoneyParser.formatInput(5L))
        assertEquals("1.00", MoneyParser.formatInput(100L))
        assertEquals("999999999.99", MoneyParser.formatInput(MoneyParser.MAX_AMOUNT_MINOR))
    }

    @Test
    fun `formatted input parses back to the same minor units`() {
        val values = listOf(1L, 5L, 99L, 100L, 101L, 1250L, 1205L, 99_999_999_999L)
        values.forEach { minor ->
            assertEquals(
                "Minor units $minor",
                AmountParseResult.Success(minor),
                MoneyParser.parse(MoneyParser.formatInput(minor)),
            )
        }
    }
}
