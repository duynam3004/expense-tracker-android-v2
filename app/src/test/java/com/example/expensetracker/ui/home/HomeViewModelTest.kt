package com.example.expensetracker.ui.home

import com.example.expensetracker.FakeExpenseRepository
import com.example.expensetracker.FakeUserPreferencesRepository
import com.example.expensetracker.MainDispatcherRule
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.Expense
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    private val foodLunch = Expense(
        id = 1L,
        amountMinor = 1250L,
        description = "Lunch",
        category = Category.FOOD,
        createdAt = 1_000L,
    )
    private val busTicket = Expense(
        id = 2L,
        amountMinor = 250L,
        description = "Bus ticket",
        category = Category.TRANSPORT,
        createdAt = 2_000L,
    )
    private val groceries = Expense(
        id = 3L,
        amountMinor = 4599L,
        description = "Groceries",
        category = Category.FOOD,
        createdAt = 3_000L,
    )

    private fun kotlinx.coroutines.test.TestScope.createViewModel(
        repository: FakeExpenseRepository = FakeExpenseRepository(),
        preferences: FakeUserPreferencesRepository = FakeUserPreferencesRepository(),
    ): HomeViewModel = HomeViewModel(repository, preferences).also { viewModel ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }

    @Test
    fun `starts empty with USD currency and zero total`() = runTest {
        val viewModel = createViewModel()

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.expenses.isEmpty())
        assertEquals(DisplayCurrency.USD, state.currency)
        assertEquals(0L, state.totalMinor)
        assertFalse(state.isLoading)
        assertFalse(state.hasLoadError)
        assertNull(state.selectedCategory)
        assertNull(state.pendingDelete)
    }

    @Test
    fun `all categories total includes every expense and list is newest first`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(foodLunch, busTicket, groceries)
        }
        val viewModel = createViewModel(repository)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(3L, 2L, 1L), state.expenses.map { it.id })
        assertEquals(1250L + 250L + 4599L, state.totalMinor)
        assertEquals(6099L, state.totalMinor)
        assertNull(state.selectedCategory)
    }

    @Test
    fun `total sums large amounts in integer minor units without precision loss`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(
                Expense(1L, 99_999_999_999L, "First max", Category.OTHER, 1_000L),
                Expense(2L, 99_999_999_999L, "Second max", Category.OTHER, 2_000L),
                Expense(3L, 1L, "One cent", Category.OTHER, 3_000L),
            )
        }
        val viewModel = createViewModel(repository)

        advanceUntilIdle()

        assertEquals(199_999_999_999L, viewModel.uiState.value.totalMinor)
        assertEquals("$1,999,999,999.99", viewModel.uiState.value.currency.format(viewModel.uiState.value.totalMinor))
    }

    @Test
    fun `filtering by category changes both visible list and total`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(foodLunch, busTicket, groceries)
        }
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.selectCategory(Category.FOOD)
        advanceUntilIdle()
        assertEquals(Category.FOOD, viewModel.uiState.value.selectedCategory)
        assertEquals(listOf(3L, 1L), viewModel.uiState.value.expenses.map { it.id })
        assertEquals(5849L, viewModel.uiState.value.totalMinor)

        viewModel.selectCategory(Category.TRANSPORT)
        advanceUntilIdle()
        assertEquals(Category.TRANSPORT, viewModel.uiState.value.selectedCategory)
        assertEquals(listOf(busTicket), viewModel.uiState.value.expenses)
        assertEquals(250L, viewModel.uiState.value.totalMinor)

        viewModel.selectCategory(null)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.selectedCategory)
        assertEquals(3, viewModel.uiState.value.expenses.size)
        assertEquals(6099L, viewModel.uiState.value.totalMinor)
    }

    @Test
    fun `empty category filter shows zero subtotal without hiding other expenses`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(foodLunch, groceries)
        }
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.selectCategory(Category.HEALTH)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.expenses.isEmpty())
        assertEquals(0L, state.totalMinor)
        assertEquals(Category.HEALTH, state.selectedCategory)

        viewModel.selectCategory(Category.FOOD)
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.expenses.size)
        assertEquals(5849L, viewModel.uiState.value.totalMinor)
    }

    @Test
    fun `total updates as new expenses arrive for the active filter`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(foodLunch)
        }
        val viewModel = createViewModel(repository)
        advanceUntilIdle()
        viewModel.selectCategory(Category.FOOD)
        advanceUntilIdle()
        assertEquals(1250L, viewModel.uiState.value.totalMinor)

        repository.addExpense(
            amountMinor = 800L,
            description = "Coffee",
            category = Category.FOOD,
            createdAt = 5_000L,
        )
        advanceUntilIdle()
        assertEquals(2050L, viewModel.uiState.value.totalMinor)
        assertEquals(2, viewModel.uiState.value.expenses.size)

        repository.addExpense(
            amountMinor = 9999L,
            description = "Train",
            category = Category.TRANSPORT,
            createdAt = 6_000L,
        )
        advanceUntilIdle()
        assertEquals(2050L, viewModel.uiState.value.totalMinor)
        assertEquals(2, viewModel.uiState.value.expenses.size)
    }

    @Test
    fun `deleting the pending expense removes it and recalculates the total`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(foodLunch, busTicket, groceries)
        }
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.requestDelete(busTicket)
        advanceUntilIdle()
        assertEquals(busTicket, viewModel.uiState.value.pendingDelete)
        assertEquals(3, viewModel.uiState.value.expenses.size)

        viewModel.confirmDelete()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.pendingDelete)
        assertEquals(listOf(3L, 1L), state.expenses.map { it.id })
        assertEquals(5849L, state.totalMinor)
        assertEquals(listOf(foodLunch, groceries), repository.currentExpenses())
    }

    @Test
    fun `dismissing the delete dialog keeps the expense`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(foodLunch, busTicket)
        }
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.requestDelete(foodLunch)
        advanceUntilIdle()
        viewModel.dismissDelete()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.pendingDelete)
        assertEquals(2, viewModel.uiState.value.expenses.size)
        assertEquals(1500L, viewModel.uiState.value.totalMinor)
    }

    @Test
    fun `confirm without a pending delete does nothing`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(foodLunch)
        }
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.confirmDelete()
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.expenses.size)
        assertEquals(listOf(foodLunch), repository.currentExpenses())
    }

    @Test
    fun `delete failure emits an error message and leaves data intact`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(foodLunch, busTicket)
            deleteFailure = IllegalStateException("disk full")
        }
        val viewModel = createViewModel(repository)
        advanceUntilIdle()
        val messages = mutableListOf<HomeMessage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.messages.toList(messages)
        }

        viewModel.requestDelete(foodLunch)
        advanceUntilIdle()
        viewModel.confirmDelete()
        advanceUntilIdle()

        assertEquals(listOf(HomeMessage.DELETE_FAILED), messages)
        assertNull(viewModel.uiState.value.pendingDelete)
        assertEquals(listOf(foodLunch, busTicket), repository.currentExpenses())
        assertEquals(1500L, viewModel.uiState.value.totalMinor)
    }

    @Test
    fun `changing display currency reformats without converting stored amounts`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(foodLunch, groceries)
        }
        val viewModel = createViewModel(repository)
        advanceUntilIdle()
        val totalBefore = viewModel.uiState.value.totalMinor
        val expensesBefore = viewModel.uiState.value.expenses

        viewModel.setCurrency(DisplayCurrency.EUR)
        advanceUntilIdle()

        assertEquals(DisplayCurrency.EUR, viewModel.uiState.value.currency)
        assertEquals(totalBefore, viewModel.uiState.value.totalMinor)
        assertEquals(expensesBefore, viewModel.uiState.value.expenses)
        assertEquals(listOf(3L, 1L), viewModel.uiState.value.expenses.map { it.id })

        viewModel.setCurrency(DisplayCurrency.INR)
        advanceUntilIdle()
        assertEquals(DisplayCurrency.INR, viewModel.uiState.value.currency)
        assertEquals(totalBefore, viewModel.uiState.value.totalMinor)
    }

    @Test
    fun `initial currency preference is exposed in state`() = runTest {
        val preferences = FakeUserPreferencesRepository(DisplayCurrency.GBP)
        val viewModel = createViewModel(preferences = preferences)

        advanceUntilIdle()

        assertEquals(DisplayCurrency.GBP, viewModel.uiState.value.currency)
    }

    @Test
    fun `currency write failure emits an error message and keeps the previous currency`() = runTest {
        val preferences = FakeUserPreferencesRepository(DisplayCurrency.USD).apply {
            failWrites = true
        }
        val viewModel = createViewModel(preferences = preferences)
        advanceUntilIdle()
        val messages = mutableListOf<HomeMessage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.messages.toList(messages)
        }

        viewModel.setCurrency(DisplayCurrency.NGN)
        advanceUntilIdle()

        assertEquals(listOf(HomeMessage.CURRENCY_UPDATE_FAILED), messages)
        assertEquals(DisplayCurrency.USD, viewModel.uiState.value.currency)
    }

    @Test
    fun `repository read failure produces a load error state instead of crashing`() = runTest {
        val repository = FakeExpenseRepository().apply {
            observeFailure = IllegalStateException("database unavailable")
        }
        val viewModel = createViewModel(repository)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.hasLoadError)
        assertFalse(state.isLoading)
        assertTrue(state.expenses.isEmpty())
        assertEquals(0L, state.totalMinor)
        assertNull(state.pendingDelete)
    }
}
