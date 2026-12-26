package com.example.expensetracker.ui.earnings

import com.example.expensetracker.FakeIncomeRepository
import com.example.expensetracker.FakeUserPreferencesRepository
import com.example.expensetracker.MainDispatcherRule
import com.example.expensetracker.model.AmountError
import com.example.expensetracker.model.Income
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IncomeFormViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun addIncome_allowsOptionalEmptyDescriptionAndSaves() = runTest {
        val repo = FakeIncomeRepository()
        val prefs = FakeUserPreferencesRepository()
        val vm = IncomeFormViewModel(repo, prefs, incomeId = null, nowProvider = { 100_000L })

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        vm.onAmountChanged("125.50")
        vm.onSourceSelected("Freelance")
        vm.save()

        assertEquals(IncomeFormEvent.Saved, vm.events.first())
        val saved = repo.observeIncomes().first().single()
        assertEquals(12_550L, saved.amountMinor)
        assertEquals("Freelance", saved.source)
        assertEquals("", saved.description)

        job.cancel()
    }

    @Test
    fun addIncome_validatesAmountAndSource() = runTest {
        val repo = FakeIncomeRepository()
        val prefs = FakeUserPreferencesRepository()
        val vm = IncomeFormViewModel(repo, prefs, incomeId = null)

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        vm.save()
        assertEquals(AmountError.BLANK, vm.uiState.value.amountError)
        assertTrue(vm.uiState.value.sourceError)
        assertTrue(repo.observeIncomes().first().isEmpty())

        job.cancel()
    }

    @Test
    fun editIncome_prefillsAndUpdatesPreservingIdAndCreatedAt() = runTest {
        val repo = FakeIncomeRepository()
        repo.setIncomes(
            listOf(
                Income(7L, 2_500L, "Gift", "Birthday", 50_000L, 10_000L, 10_000L),
            ),
        )
        val prefs = FakeUserPreferencesRepository()
        val vm = IncomeFormViewModel(repo, prefs, incomeId = 7L)

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        assertEquals("25.00", vm.uiState.value.amountInput)
        assertEquals("Gift", vm.uiState.value.selectedSource)
        assertEquals("Birthday", vm.uiState.value.descriptionInput)

        vm.onAmountChanged("30.00")
        vm.onSourceSelected("Allowance")
        vm.save()

        assertEquals(IncomeFormEvent.Saved, vm.events.first())
        val updated = repo.observeIncomes().first().single()
        assertEquals(7L, updated.id)
        assertEquals(10_000L, updated.createdAt)
        assertEquals(3_000L, updated.amountMinor)
        assertEquals("Allowance", updated.source)

        job.cancel()
    }
}
