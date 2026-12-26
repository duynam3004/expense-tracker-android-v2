package com.example.expensetracker.util

import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseDateFormatterTest {
    @Test
    fun `formats a timestamp in the requested zone and locale`() {
        assertEquals(
            "Jan 1, 1970 · 12:00 AM",
            ExpenseDateFormatter.format(
                epochMillis = 0L,
                locale = Locale.US,
                zoneId = ZoneOffset.UTC,
            ),
        )
    }

    @Test
    fun `uses a 12-hour clock and includes the year`() {
        assertEquals(
            "Nov 14, 2023 · 10:13 PM",
            ExpenseDateFormatter.format(
                epochMillis = 1_700_000_000_000L,
                locale = Locale.US,
                zoneId = ZoneOffset.UTC,
            ),
        )
    }

    @Test
    fun `default formatting stays English on a non-English device locale`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("vi-VN"))
            assertEquals(
                "Jan 1, 1970 · 12:00 AM",
                ExpenseDateFormatter.format(
                    epochMillis = 0L,
                    zoneId = ZoneOffset.UTC,
                ),
            )
        } finally {
            Locale.setDefault(original)
        }
    }
}
