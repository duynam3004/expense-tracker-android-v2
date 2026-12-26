package com.example.expensetracker.model

import java.time.Instant
import java.time.ZoneId

enum class SummaryPeriod {
    TODAY,
    THIS_MONTH,
    ALL_TIME,
}

data class PeriodSummary(
    val totalIncomeMinor: Long = 0L,
    val totalExpenseMinor: Long = 0L,
    val incomeCount: Int = 0,
    val expenseCount: Int = 0,
) {
    val netBalanceMinor: Long
        get() = totalIncomeMinor - totalExpenseMinor
}

data class FinancialOverview(
    val today: PeriodSummary = PeriodSummary(),
    val thisMonth: PeriodSummary = PeriodSummary(),
    val allTime: PeriodSummary = PeriodSummary(),
) {
    fun forPeriod(period: SummaryPeriod): PeriodSummary = when (period) {
        SummaryPeriod.TODAY -> today
        SummaryPeriod.THIS_MONTH -> thisMonth
        SummaryPeriod.ALL_TIME -> allTime
    }
}

object FinancialSummaryCalculator {

    fun dayBoundsMillis(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Pair<Long, Long> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val start = today.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return start to end
    }

    fun monthBoundsMillis(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Pair<Long, Long> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val firstOfMonth = today.withDayOfMonth(1)
        val start = firstOfMonth.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = firstOfMonth.plusMonths(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return start to end
    }

    fun compute(
        incomes: List<Income>,
        expenses: List<Expense>,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): FinancialOverview {
        val (dayStart, dayEnd) = dayBoundsMillis(nowMillis, zoneId)
        val (monthStart, monthEnd) = monthBoundsMillis(nowMillis, zoneId)

        return FinancialOverview(
            today = summarize(
                incomes = incomes.filter { it.date in dayStart until dayEnd },
                expenses = expenses.filter { it.createdAt in dayStart until dayEnd },
            ),
            thisMonth = summarize(
                incomes = incomes.filter { it.date in monthStart until monthEnd },
                expenses = expenses.filter { it.createdAt in monthStart until monthEnd },
            ),
            allTime = summarize(incomes = incomes, expenses = expenses),
        )
    }

    private fun summarize(
        incomes: List<Income>,
        expenses: List<Expense>,
    ): PeriodSummary = PeriodSummary(
        totalIncomeMinor = incomes.sumOf { it.amountMinor },
        totalExpenseMinor = expenses.sumOf { it.amountMinor },
        incomeCount = incomes.size,
        expenseCount = expenses.size,
    )
}
