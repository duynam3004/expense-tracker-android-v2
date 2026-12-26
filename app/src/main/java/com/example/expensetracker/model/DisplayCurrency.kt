package com.example.expensetracker.model

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

private fun localeOf(language: String, region: String): Locale =
    Locale.Builder().setLanguage(language).setRegion(region).build()

/**
 * Currencies offered as a display preference.
 *
 * Every supported currency uses two fraction digits, which lets the app store all amounts as
 * integer hundredths ("minor units") without any loss of precision. Switching currency only
 * changes formatting; it never converts the stored values.
 */
enum class DisplayCurrency(
    val code: String,
    val displayName: String,
    private val locale: Locale,
) {
    USD("USD", "US Dollar", Locale.US),
    EUR("EUR", "Euro", Locale.GERMANY),
    GBP("GBP", "British Pound", Locale.UK),
    INR("INR", "Indian Rupee", localeOf("en", "IN")),
    NGN("NGN", "Nigerian Naira", localeOf("en", "NG")),
    ;

    val symbol: String
        get() = Currency.getInstance(code).getSymbol(locale)

    /** Formats a non-negative amount for totals and summaries, for example `$1,234.56`. */
    fun format(amountMinor: Long): String {
        val formatter = NumberFormat.getCurrencyInstance(locale).apply {
            currency = Currency.getInstance(code)
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return formatter.format(BigDecimal.valueOf(amountMinor, 2))
    }

    /** Formats a spending entry, for example `-$12.50` or `-12,50 €`. */
    fun formatExpense(amountMinor: Long): String = "-${format(amountMinor)}"

    /** Formats an income entry, for example `+$12.50` or `+12,50 €`. */
    fun formatIncome(amountMinor: Long): String = "+${format(amountMinor)}"

    /**
     * Formats a signed net balance without losing precision on negative values.
     * Zero formats as `$0.00`; positive as `+$12.50` (when [showPlus] is true); negative as `-$12.50`.
     */
    fun formatSigned(amountMinor: Long, showPlus: Boolean = true): String = when {
        amountMinor < 0L -> "-${format(kotlin.math.abs(amountMinor))}"
        amountMinor > 0L && showPlus -> "+${format(amountMinor)}"
        else -> format(amountMinor)
    }

    companion object {
        val default: DisplayCurrency = USD

        fun fromCode(code: String?): DisplayCurrency =
            entries.firstOrNull { it.code == code } ?: default
    }
}
