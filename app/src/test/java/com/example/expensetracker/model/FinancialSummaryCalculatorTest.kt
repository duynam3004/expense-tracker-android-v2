package com.example.expensetracker.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class FinancialSummaryCalculatorTest {

    private val zone = ZoneId.of("UTC")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        LocalDateTime.of(year, month, day, hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun compute_aggregatesDailyMonthlyAndAllTimeWithNegativeNetBalance() {
        val now = millis(2026, 12, 26, 14)

        val incomes = listOf(
            // Today
            Income(1L, 5_000L, "Freelance", "Quick fix", millis(2026, 12, 26, 9), 1L, 1L),
            // Earlier this month
            Income(2L, 10_000L, "Allowance", "", millis(2026, 12, 5, 10), 2L, 2L),
            // Previous month
            Income(3L, 25_000L, "Gift", "Birthday", millis(2026, 11, 20, 10), 3L, 3L),
        )
        val expenses = listOf(
            // Today (exceeds today's income -> negative today net balance)
            Expense(1L, 8_000L, "Groceries", Category.FOOD, millis(2026, 12, 26, 11)),
            // Earlier this month (makes month net positive: 15_000 - 12_000 = +3_000)
            Expense(2L, 4_000L, "Metro", Category.TRANSPORT, millis(2026, 12, 10, 8)),
            // Previous month (makes all-time net positive: 40_000 - 15_000 = +25_000)
            Expense(3L, 3_000L, "Phone", Category.BILLS, millis(2026, 11, 15, 8)),
        )

        val overview = FinancialSummaryCalculator.compute(
            incomes = incomes,
            expenses = expenses,
            nowMillis = now,
            zoneId = zone,
        )

        assertEquals(5_000L, overview.today.totalIncomeMinor)
        assertEquals(8_000L, overview.today.totalExpenseMinor)
        assertEquals(-3_000L, overview.today.netBalanceMinor)

        assertEquals(15_000L, overview.thisMonth.totalIncomeMinor)
        assertEquals(12_000L, overview.thisMonth.totalExpenseMinor)
        assertEquals(3_000L, overview.thisMonth.netBalanceMinor)

        assertEquals(40_000L, overview.allTime.totalIncomeMinor)
        assertEquals(15_000L, overview.allTime.totalExpenseMinor)
        assertEquals(25_000L, overview.allTime.netBalanceMinor)
    }

    @Test
    fun displayCurrency_formatsSignedBalancesWithoutConversion() {
        assertEquals("+$12.50", DisplayCurrency.USD.formatSigned(1_250L))
        assertEquals("-$30.00", DisplayCurrency.USD.formatSigned(-3_000L))
        assertEquals("$0.00", DisplayCurrency.USD.formatSigned(0L))
        assertEquals("-30,00\u00A0€", DisplayCurrency.EUR.formatSigned(-3_000L))
        assertEquals("+12,50\u00A0€", DisplayCurrency.EUR.formatIncome(1_250L))
    }
}
