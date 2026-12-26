package com.example.expensetracker.ui.add

import com.example.expensetracker.FakeExpenseRepository
import com.example.expensetracker.FakeUserPreferencesRepository
import com.example.expensetracker.MainDispatcherRule
import com.example.expensetracker.model.AmountError
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DisplayCurrency
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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
class AddExpenseViewModelTest {

    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    private fun TestScope.createViewModel(
        repository: FakeExpenseRepository = FakeExpenseRepository(),
        preferences: FakeUserPreferencesRepository = FakeUserPreferencesRepository(),
    ): AddExpenseViewModel = AddExpenseViewModel(repository, preferences).also { viewModel ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }

    private fun TestScope.collectEvents(viewModel: AddExpenseViewModel): MutableList<AddExpenseEvent> {
        val events = mutableListOf<AddExpenseEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.toList(events)
        }
        return events
    }

    private fun AddExpenseViewModel.fillValidForm() {
        onAmountChange("12.50")
        onDescriptionChange("Lunch with team")
        onCategorySelected(Category.FOOD)
    }

    @Test
    fun `starts with a blank form and USD currency`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("", state.amountInput)
        assertEquals("", state.descriptionInput)
        assertNull(state.selectedCategory)
        assertNull(state.amountError)
        assertNull(state.descriptionError)
        assertFalse(state.categoryError)
        assertFalse(state.isSaving)
        assertFalse(state.saveFailed)
        assertEquals(DisplayCurrency.USD, state.currency)
    }

    @Test
    fun `saving an empty form reports every required field error`() = runTest {
        val repository = FakeExpenseRepository()
        val viewModel = createViewModel(repository)
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AmountError.BLANK, state.amountError)
        assertEquals(DescriptionError.BLANK, state.descriptionError)
        assertTrue(state.categoryError)
        assertEquals(0, repository.addCalls)
        assertTrue(repository.currentExpenses().isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun `whitespace only description is rejected`() = runTest {
        val repository = FakeExpenseRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.onAmountChange("5")
        viewModel.onDescriptionChange("   \t  ")
        viewModel.onCategorySelected(Category.OTHER)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(DescriptionError.BLANK, viewModel.uiState.value.descriptionError)
        assertNull(viewModel.uiState.value.amountError)
        assertFalse(viewModel.uiState.value.categoryError)
        assertEquals(0, repository.addCalls)
    }

    @Test
    fun `invalid amounts surface the matching parser error and do not save`() = runTest {
        val cases = listOf(
            "abc" to AmountError.INVALID,
            "-5" to AmountError.INVALID,
            "12.345" to AmountError.TOO_MANY_DECIMALS,
            "0" to AmountError.NOT_POSITIVE,
            "0.00" to AmountError.NOT_POSITIVE,
            "1000000000.00" to AmountError.TOO_LARGE,
        )

        cases.forEach { (input, expectedError) ->
            val repository = FakeExpenseRepository()
            val viewModel = createViewModel(repository)
            advanceUntilIdle()

            viewModel.onAmountChange(input)
            viewModel.onDescriptionChange("Something")
            viewModel.onCategorySelected(Category.OTHER)
            viewModel.save()
            advanceUntilIdle()

            assertEquals("Input $input", expectedError, viewModel.uiState.value.amountError)
            assertEquals("Input $input", 0, repository.addCalls)
            assertFalse("Input $input", viewModel.uiState.value.isSaving)
        }
    }

    @Test
    fun `a valid form saves trimmed values in minor units and emits Saved`() = runTest {
        val repository = FakeExpenseRepository()
        val preferences = FakeUserPreferencesRepository(DisplayCurrency.EUR)
        val viewModel = createViewModel(repository, preferences)
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        viewModel.onAmountChange("  12,5  ")
        viewModel.onDescriptionChange("  Lunch with team  ")
        viewModel.onCategorySelected(Category.FOOD)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(1, repository.addCalls)
        val saved = requireNotNull(repository.lastAdded)
        assertEquals(1250L, saved.amountMinor)
        assertEquals("Lunch with team", saved.description)
        assertEquals(Category.FOOD, saved.category)
        assertTrue(saved.createdAt > 0L)
        assertEquals(listOf(AddExpenseEvent.Saved), events)

        // The form stays locked after success so a second tap cannot insert again while the
        // screen is navigating back.
        val state = viewModel.uiState.value
        assertTrue(state.isSaving)
        assertFalse(state.saveFailed)
        assertNull(state.amountError)
        assertNull(state.descriptionError)
        assertFalse(state.categoryError)
        assertEquals(DisplayCurrency.EUR, state.currency)
    }

    @Test
    fun `maximum supported amount is accepted and saved exactly`() = runTest {
        val repository = FakeExpenseRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.onAmountChange("999999999.99")
        viewModel.onDescriptionChange("Large purchase")
        viewModel.onCategorySelected(Category.SHOPPING)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(99_999_999_999L, repository.lastAdded?.amountMinor)
    }

    @Test
    fun `one decimal place is padded to hundredths when saved`() = runTest {
        val repository = FakeExpenseRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.onAmountChange("0.1")
        viewModel.onDescriptionChange("Gum")
        viewModel.onCategorySelected(Category.OTHER)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(10L, repository.lastAdded?.amountMinor)
    }

    @Test
    fun `repeated save taps while a save is in flight insert only once`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repository = FakeExpenseRepository().apply { addGate = gate }
        val viewModel = createViewModel(repository)
        val events = collectEvents(viewModel)
        advanceUntilIdle()
        viewModel.fillValidForm()

        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSaving)
        assertEquals(1, repository.addCalls)

        viewModel.save()
        viewModel.save()
        advanceUntilIdle()
        assertEquals(1, repository.addCalls)
        assertTrue(events.isEmpty())

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.addCalls)
        // Still locked after the save completes so the in-flight UI cannot submit a duplicate.
        assertTrue(viewModel.uiState.value.isSaving)
        assertEquals(listOf(AddExpenseEvent.Saved), events)
        assertEquals(1, repository.currentExpenses().size)
    }

    @Test
    fun `insert failure keeps form data shows save error and allows a retry`() = runTest {
        val repository = FakeExpenseRepository().apply {
            addFailure = IllegalStateException("disk full")
        }
        val viewModel = createViewModel(repository)
        val events = collectEvents(viewModel)
        advanceUntilIdle()
        viewModel.fillValidForm()

        viewModel.save()
        advanceUntilIdle()

        val failedState = viewModel.uiState.value
        assertTrue(failedState.saveFailed)
        assertFalse(failedState.isSaving)
        assertEquals("12.50", failedState.amountInput)
        assertEquals("Lunch with team", failedState.descriptionInput)
        assertEquals(Category.FOOD, failedState.selectedCategory)
        assertTrue(events.isEmpty())
        assertEquals(1, repository.addCalls)
        assertTrue(repository.currentExpenses().isEmpty())

        repository.addFailure = null
        viewModel.save()
        advanceUntilIdle()

        val savedState = viewModel.uiState.value
        assertFalse(savedState.saveFailed)
        assertEquals(2, repository.addCalls)
        assertEquals(listOf(AddExpenseEvent.Saved), events)
        assertEquals(1, repository.currentExpenses().size)
    }

    @Test
    fun `editing a field clears its own validation error without clearing the others`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()
        assertEquals(AmountError.BLANK, viewModel.uiState.value.amountError)
        assertEquals(DescriptionError.BLANK, viewModel.uiState.value.descriptionError)
        assertTrue(viewModel.uiState.value.categoryError)

        viewModel.onAmountChange("3")
        assertNull(viewModel.uiState.value.amountError)
        assertEquals(DescriptionError.BLANK, viewModel.uiState.value.descriptionError)
        assertTrue(viewModel.uiState.value.categoryError)

        viewModel.onDescriptionChange("Coffee")
        assertNull(viewModel.uiState.value.descriptionError)
        assertTrue(viewModel.uiState.value.categoryError)

        viewModel.onCategorySelected(Category.FOOD)
        assertFalse(viewModel.uiState.value.categoryError)
    }

    @Test
    fun `editing amount after a failed insert clears the save error`() = runTest {
        val repository = FakeExpenseRepository().apply {
            addFailure = IllegalStateException("disk full")
        }
        val viewModel = createViewModel(repository)
        advanceUntilIdle()
        viewModel.fillValidForm()
        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.saveFailed)

        viewModel.onAmountChange("13.00")

        assertFalse(viewModel.uiState.value.saveFailed)
        assertEquals("13.00", viewModel.uiState.value.amountInput)
    }

    @Test
    fun `editing description after a failed insert clears the save error`() = runTest {
        val repository = FakeExpenseRepository().apply {
            addFailure = IllegalStateException("disk full")
        }
        val viewModel = createViewModel(repository)
        advanceUntilIdle()
        viewModel.fillValidForm()
        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.saveFailed)

        viewModel.onDescriptionChange("Lunch with the team")

        assertFalse(viewModel.uiState.value.saveFailed)
        assertEquals("Lunch with the team", viewModel.uiState.value.descriptionInput)
    }

    @Test
    fun `selecting a category after a failed insert clears the save error`() = runTest {
        val repository = FakeExpenseRepository().apply {
            addFailure = IllegalStateException("disk full")
        }
        val viewModel = createViewModel(repository)
        advanceUntilIdle()
        viewModel.fillValidForm()
        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.saveFailed)

        viewModel.onCategorySelected(Category.BILLS)

        assertFalse(viewModel.uiState.value.saveFailed)
        assertEquals(Category.BILLS, viewModel.uiState.value.selectedCategory)
    }

    @Test
    fun `amount input error clears when the amount is edited`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAmountChange("abc")
        viewModel.onDescriptionChange("Snack")
        viewModel.onCategorySelected(Category.FOOD)
        viewModel.save()
        advanceUntilIdle()
        assertEquals(AmountError.INVALID, viewModel.uiState.value.amountError)

        viewModel.onAmountChange("3.25")
        assertNull(viewModel.uiState.value.amountError)
    }

    @Test
    fun `description is truncated at one hundred characters`() = runTest {
        val repository = FakeExpenseRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()
        val longText = "a".repeat(130)

        viewModel.onDescriptionChange(longText)

        assertEquals(AddExpenseViewModel.MAX_DESCRIPTION_LENGTH, viewModel.uiState.value.descriptionInput.length)
        assertEquals("a".repeat(100), viewModel.uiState.value.descriptionInput)

        viewModel.onAmountChange("1")
        viewModel.onCategorySelected(Category.OTHER)
        viewModel.save()
        advanceUntilIdle()
        assertEquals("a".repeat(100), repository.lastAdded?.description)
    }

    @Test
    fun `changing the selected category replaces the previous choice`() = runTest {
        val repository = FakeExpenseRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        viewModel.onCategorySelected(Category.FOOD)
        viewModel.onCategorySelected(Category.TRANSPORT)
        viewModel.onAmountChange("2.50")
        viewModel.onDescriptionChange("Metro")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(Category.TRANSPORT, viewModel.uiState.value.selectedCategory)
        assertEquals(Category.TRANSPORT, repository.lastAdded?.category)
    }
}
