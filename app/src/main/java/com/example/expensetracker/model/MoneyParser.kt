package com.example.expensetracker.model

import java.math.BigInteger

enum class AmountError {
    BLANK,
    INVALID,
    TOO_MANY_DECIMALS,
    NOT_POSITIVE,
    TOO_LARGE,
}

sealed interface AmountParseResult {
    data class Success(val amountMinor: Long) : AmountParseResult
    data class Failure(val error: AmountError) : AmountParseResult
}

/**
 * Parses user-entered amounts into integer hundredths without using floating point.
 *
 * Accepted forms: `12`, `12.5`, `12.50`, and the comma-decimal equivalents `12,5` / `12,50`.
 * Signs, grouping separators, and more than two decimal places are rejected.
 */
object MoneyParser {
    /** 999,999,999.99 in minor units. Keeps individual entries and totals comfortably in range. */
    const val MAX_AMOUNT_MINOR: Long = 99_999_999_999L

    private val acceptedPattern = Regex("""^\d+(?:[.,]\d+)?$""")
    private val hundred = BigInteger.valueOf(100)
    private val maxMinor = BigInteger.valueOf(MAX_AMOUNT_MINOR)

    fun parse(raw: String): AmountParseResult {
        val input = raw.trim()
        if (input.isEmpty()) {
            return AmountParseResult.Failure(AmountError.BLANK)
        }
        if (!acceptedPattern.matches(input)) {
            return AmountParseResult.Failure(AmountError.INVALID)
        }

        val separatorIndex = input.indexOfFirst { it == '.' || it == ',' }
        if (separatorIndex >= 0 && input.length - separatorIndex - 1 > 2) {
            return AmountParseResult.Failure(AmountError.TOO_MANY_DECIMALS)
        }

        val normalized = input.replace(',', '.')
        val majorPart = normalized.substringBefore('.')
        val fractionPart = normalized.substringAfter('.', missingDelimiterValue = "").padEnd(2, '0')

        val major = majorPart.toBigIntegerOrNull()
            ?: return AmountParseResult.Failure(AmountError.INVALID)
        val minor = major.multiply(hundred).add(BigInteger(fractionPart)).also { value ->
            // Reject values outside the supported range before converting to Long.
            if (value > maxMinor) {
                return AmountParseResult.Failure(AmountError.TOO_LARGE)
            }
        }

        if (minor.signum() == 0) {
            return AmountParseResult.Failure(AmountError.NOT_POSITIVE)
        }
        return AmountParseResult.Success(minor.longValueExact())
    }

    /**
     * Formats stored minor units as the plain dot-decimal text used to prefill the amount
     * field when editing: `1250` becomes `"12.50"`, never `"$12.50"` or a locale-formatted
     * value with grouping separators. The result is always accepted by [parse].
     */
    fun formatInput(amountMinor: Long): String {
        require(amountMinor >= 0L) { "amountMinor must not be negative: $amountMinor" }
        val major = amountMinor / 100L
        val minor = amountMinor % 100L
        return "$major.${minor.toString().padStart(2, '0')}"
    }
}
