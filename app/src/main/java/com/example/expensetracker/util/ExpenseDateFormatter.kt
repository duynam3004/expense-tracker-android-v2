package com.example.expensetracker.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ExpenseDateFormatter {
    // The UI is English-only, so date labels must not switch to the device locale's month or
    // AM/PM names (for example, Vietnamese would render "thg 12 ... CH").
    fun format(
        epochMillis: Long,
        locale: Locale = Locale.US,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String = DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", locale)
        .format(Instant.ofEpochMilli(epochMillis).atZone(zoneId))
}
