package com.example.expensetracker.ui.form

import com.example.expensetracker.FakeExpenseRepository
import com.example.expensetracker.FakeUserPreferencesRepository
import com.example.expensetracker.MainDispatcherRule
import com.example.expensetracker.model.AmountError
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.Expense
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
class ExpenseFormViewModelTest {

    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    private fun TestScope.createViewModel(
        repository: FakeExpenseRepository = FakeExpenseRepository(),
        preferences: FakeUserPreferencesRepository = FakeUserPreferencesRepository(),
        expenseId: Long? = null,
    ): ExpenseFormViewModel = ExpenseFormViewModel(repository, preferences, expenseId).also { viewModel ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }

    private fun TestScope.collectEvents(viewModel: ExpenseFormViewModel): MutableList<ExpenseFormEvent> {
        val events = mutableListOf<ExpenseFormEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.toList(events)
        }
        return events
    }

    private fun ExpenseFormViewModel.fillValidForm() {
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
        assertEquals(listOf(ExpenseFormEvent.Saved), events)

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
        assertEquals(listOf(ExpenseFormEvent.Saved), events)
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
        assertEquals(listOf(ExpenseFormEvent.Saved), events)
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

        assertEquals(ExpenseFormViewModel.MAX_DESCRIPTION_LENGTH, viewModel.uiState.value.descriptionInput.length)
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

    private fun editFixture(): Expense = Expense(
        id = 7L,
        amountMinor = 1250L,
        description = "Lunch with team",
        category = Category.FOOD,
        createdAt = 1_700_000_000_000L,
    )

    @Test
    fun `edit mode prefills the existing expense with a plain amount regardless of display currency`() = runTest {
        val repository = FakeExpenseRepository().apply { setExpenses(editFixture()) }
        val preferences = FakeUserPreferencesRepository(DisplayCurrency.EUR)
        val viewModel = createViewModel(repository, preferences, expenseId = 7L)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isEditing)
        assertFalse(state.isLoading)
        assertFalse(state.loadFailed)
        assertFalse(state.notFound)
        assertEquals("12.50", state.amountInput)
        assertEquals("Lunch with team", state.descriptionInput)
        assertEquals(Category.FOOD, state.selectedCategory)
        assertNull(state.amountError)
        assertNull(state.descriptionError)
        assertFalse(state.categoryError)
        assertFalse(state.isSaving)
        assertFalse(state.saveFailed)
        assertEquals(DisplayCurrency.EUR, state.currency)
        assertEquals(1, repository.getCalls)
        assertEquals(0, repository.addCalls)
        assertEquals(0, repository.updateCalls)
    }

    @Test
    fun `saving an edited expense updates only the targeted record and preserves id and creation time`() = runTest {
        val edited = editFixture()
        val untouched = Expense(
            id = 9L,
            amountMinor = 999L,
            description = "Bus pass",
            category = Category.TRANSPORT,
            createdAt = 1_700_000_500_000L,
        )
        val repository = FakeExpenseRepository().apply { setExpenses(edited, untouched) }
        val viewModel = createViewModel(repository, expenseId = 7L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        viewModel.onAmountChange("18,75")
        viewModel.onDescriptionChange("  Team dinner  ")
        viewModel.onCategorySelected(Category.ENTERTAINMENT)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(1, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertEquals(listOf(ExpenseFormEvent.Saved), events)
        val stored = repository.currentExpenses().single { it.id == 7L }
        assertEquals(edited.copy(amountMinor = 1875L, description = "Team dinner", category = Category.ENTERTAINMENT), stored)
        assertEquals(edited.id, stored.id)
        assertEquals(edited.createdAt, stored.createdAt)
        assertEquals(untouched, repository.currentExpenses().single { it.id == 9L })
        assertEquals(2, repository.currentExpenses().size)

        // Locked after success so a second tap cannot update again while navigating back.
        val state = viewModel.uiState.value
        assertTrue(state.isSaving)
        assertFalse(state.saveFailed)
        assertFalse(state.notFound)
        assertTrue(state.isEditing)
    }

    @Test
    fun `editing still validates amount and description before updating`() = runTest {
        val repository = FakeExpenseRepository().apply { setExpenses(editFixture()) }
        val viewModel = createViewModel(repository, expenseId = 7L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        val invalidAmounts = listOf(
            "abc" to AmountError.INVALID,
            "12.345" to AmountError.TOO_MANY_DECIMALS,
            "0" to AmountError.NOT_POSITIVE,
            "1000000000.00" to AmountError.TOO_LARGE,
        )
        invalidAmounts.forEach { (input, expectedError) ->
            viewModel.onAmountChange(input)
            viewModel.onDescriptionChange("Valid description")
            viewModel.save()
            advanceUntilIdle()

            assertEquals("Input $input", expectedError, viewModel.uiState.value.amountError)
            assertEquals("Input $input", 0, repository.updateCalls)
            assertFalse("Input $input", viewModel.uiState.value.isSaving)
            assertEquals("Input $input", editFixture(), repository.currentExpenses().single())
        }

        viewModel.onAmountChange("5.00")
        viewModel.onDescriptionChange("   \t ")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(DescriptionError.BLANK, viewModel.uiState.value.descriptionError)
        assertNull(viewModel.uiState.value.amountError)
        assertEquals(0, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertEquals(editFixture(), repository.currentExpenses().single())
        assertTrue(events.isEmpty())
    }

    @Test
    fun `repeated save taps while an update is in flight update only once`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repository = FakeExpenseRepository().apply {
            setExpenses(editFixture())
            updateGate = gate
        }
        val viewModel = createViewModel(repository, expenseId = 7L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()
        viewModel.onAmountChange("20.00")

        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSaving)
        assertEquals(1, repository.updateCalls)

        viewModel.save()
        viewModel.save()
        advanceUntilIdle()
        assertEquals(1, repository.updateCalls)
        assertTrue(events.isEmpty())

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertTrue(viewModel.uiState.value.isSaving)
        assertEquals(listOf(ExpenseFormEvent.Saved), events)
        assertEquals(2000L, repository.currentExpenses().single().amountMinor)
        assertEquals(editFixture().createdAt, repository.currentExpenses().single().createdAt)
    }

    @Test
    fun `update failure keeps the edited form shows an edit save error and allows a retry`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(editFixture())
            updateFailure = IllegalStateException("disk full")
        }
        val viewModel = createViewModel(repository, expenseId = 7L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()
        viewModel.onAmountChange("21.00")
        viewModel.onDescriptionChange("Dinner")
        viewModel.onCategorySelected(Category.OTHER)

        viewModel.save()
        advanceUntilIdle()

        val failedState = viewModel.uiState.value
        assertTrue(failedState.saveFailed)
        assertFalse(failedState.isSaving)
        assertFalse(failedState.notFound)
        assertTrue(failedState.isEditing)
        assertEquals("21.00", failedState.amountInput)
        assertEquals("Dinner", failedState.descriptionInput)
        assertEquals(Category.OTHER, failedState.selectedCategory)
        assertEquals(1, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertEquals(editFixture(), repository.currentExpenses().single())
        assertTrue(events.isEmpty())

        repository.updateFailure = null
        viewModel.save()
        advanceUntilIdle()

        val savedState = viewModel.uiState.value
        assertFalse(savedState.saveFailed)
        assertEquals(2, repository.updateCalls)
        assertEquals(listOf(ExpenseFormEvent.Saved), events)
        val stored = repository.currentExpenses().single()
        assertEquals(2100L, stored.amountMinor)
        assertEquals("Dinner", stored.description)
        assertEquals(Category.OTHER, stored.category)
        assertEquals(editFixture().id, stored.id)
        assertEquals(editFixture().createdAt, stored.createdAt)
    }

    @Test
    fun `editing a field after a failed update clears the save error`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(editFixture())
            updateFailure = IllegalStateException("disk full")
        }
        val viewModel = createViewModel(repository, expenseId = 7L)
        advanceUntilIdle()
        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.saveFailed)

        viewModel.onDescriptionChange("Dinner")

        assertFalse(viewModel.uiState.value.saveFailed)
        assertEquals("Dinner", viewModel.uiState.value.descriptionInput)
    }

    @Test
    fun `missing expense at load time shows not found and cannot be saved`() = runTest {
        val repository = FakeExpenseRepository()
        val viewModel = createViewModel(repository, expenseId = 404L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isEditing)
        assertTrue(state.notFound)
        assertFalse(state.isLoading)
        assertFalse(state.loadFailed)
        assertEquals(1, repository.getCalls)

        viewModel.save()
        viewModel.retryLoad()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.notFound)
        assertEquals(0, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertTrue(repository.currentExpenses().isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun `expense deleted before saving shows not found and does not insert a replacement`() = runTest {
        val repository = FakeExpenseRepository().apply { setExpenses(editFixture()) }
        val viewModel = createViewModel(repository, expenseId = 7L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.notFound)

        repository.deleteExpense(7L)
        viewModel.onAmountChange("30.00")
        viewModel.onDescriptionChange("Replacement")
        viewModel.save()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.notFound)
        assertFalse(state.isLoading)
        assertFalse(state.isSaving)
        assertFalse(state.saveFailed)
        assertEquals(1, repository.updateCalls)
        assertEquals(0, repository.addCalls)
        assertTrue(repository.currentExpenses().isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun `load failure shows a load error and retry loads the expense`() = runTest {
        val repository = FakeExpenseRepository().apply {
            setExpenses(editFixture())
            getFailure = IllegalStateException("io error")
        }
        val viewModel = createViewModel(repository, expenseId = 7L)
        val events = collectEvents(viewModel)
        advanceUntilIdle()

        val failedState = viewModel.uiState.value
        assertTrue(failedState.isEditing)
        assertTrue(failedState.loadFailed)
        assertFalse(failedState.isLoading)
        assertFalse(failedState.notFound)

        viewModel.save()
        advanceUntilIdle()
        assertEquals(0, repository.updateCalls)
        assertEquals(0, repository.addCalls)

        repository.getFailure = null
        viewModel.retryLoad()
        advanceUntilIdle()

        val loadedState = viewModel.uiState.value
        assertFalse(loadedState.loadFailed)
        assertFalse(loadedState.isLoading)
        assertFalse(loadedState.notFound)
        assertEquals("12.50", loadedState.amountInput)
        assertEquals("Lunch with team", loadedState.descriptionInput)
        assertEquals(Category.FOOD, loadedState.selectedCategory)
        assertEquals(2, repository.getCalls)
        assertTrue(events.isEmpty())
    }
}
