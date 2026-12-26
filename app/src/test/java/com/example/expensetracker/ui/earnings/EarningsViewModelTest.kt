package com.example.expensetracker.ui.earnings

import com.example.expensetracker.FakeIncomeRepository
import com.example.expensetracker.FakeUserPreferencesRepository
import com.example.expensetracker.MainDispatcherRule
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.Income
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class EarningsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zone = ZoneId.of("UTC")

    private fun millis(year: Int, month: Int, day: Int): Long =
        LocalDateTime.of(year, month, day, 12, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun totalsAndFilters_reflectTodayMonthAllTimeAndSource() = runTest {
        val now = millis(2026, 12, 26)
        val repo = FakeIncomeRepository()
        repo.setIncomes(
            listOf(
                Income(1L, 5_000L, "Freelance", "Logo", millis(2026, 12, 26), 1L, 1L),
                Income(2L, 10_000L, "Allowance", "", millis(2026, 12, 4), 2L, 2L),
                Income(3L, 20_000L, "Freelance", "App", millis(2026, 11, 10), 3L, 3L),
            ),
        )
        val prefs = FakeUserPreferencesRepository()
        val vm = EarningsViewModel(repo, prefs, nowProvider = { now }, zoneId = zone)

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        val initial = vm.uiState.value
        assertEquals(5_000L, initial.todayTotalMinor)
        assertEquals(15_000L, initial.monthTotalMinor)
        assertEquals(35_000L, initial.allTimeTotalMinor)
        assertEquals(3, initial.incomes.size)

        vm.selectDateFilter(IncomeDateFilter.THIS_MONTH)
        assertEquals(2, vm.uiState.value.incomes.size)
        assertEquals(15_000L, vm.uiState.value.filteredTotalMinor)

        vm.selectSource("Freelance")
        assertEquals(1, vm.uiState.value.incomes.size)
        assertEquals(5_000L, vm.uiState.value.filteredTotalMinor)

        vm.selectCurrency(DisplayCurrency.EUR)
        assertEquals(DisplayCurrency.EUR, vm.uiState.value.currency)

        job.cancel()
    }

    @Test
    fun sourceManagement_addRenameAndDeleteCustomSourcePreservesHistoricalIncomes() = runTest {
        val now = millis(2026, 12, 26)
        val repo = FakeIncomeRepository()
        val prefs = FakeUserPreferencesRepository()
        val vm = EarningsViewModel(repo, prefs, nowProvider = { now }, zoneId = zone)

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        vm.addSource("Tutoring")
        val added = vm.uiState.value.sources.first { it.name == "Tutoring" }

        repo.addIncome(4_500L, "Tutoring", "Math session", now)
        assertEquals(1, repo.observeIncomes().first().size)

        vm.renameSource(added, "Private Tutoring")
        assertEquals("Private Tutoring", repo.observeIncomes().first().single().source)

        val renamed = vm.uiState.value.sources.first { it.name == "Private Tutoring" }
        vm.deleteCustomSource(renamed)

        // Source is removed from managed list, but historical income record stays intact!
        assertEquals(false, vm.uiState.value.sources.any { it.name == "Private Tutoring" })
        val remaining = repo.observeIncomes().first()
        assertEquals(1, remaining.size)
        assertEquals("Private Tutoring", remaining.single().source)
        assertEquals(4_500L, remaining.single().amountMinor)

        job.cancel()
    }
}
