package com.example.expensetracker.ui.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.expensetracker.data.ExpenseRepository
import com.example.expensetracker.data.UserPreferencesRepository
import com.example.expensetracker.model.AmountError
import com.example.expensetracker.model.AmountParseResult
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.MoneyParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DescriptionError {
    BLANK,
}

data class AddExpenseUiState(
    val amountInput: String = "",
    val descriptionInput: String = "",
    val selectedCategory: Category? = null,
    val amountError: AmountError? = null,
    val descriptionError: DescriptionError? = null,
    val categoryError: Boolean = false,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val currency: DisplayCurrency = DisplayCurrency.default,
)

sealed interface AddExpenseEvent {
    data object Saved : AddExpenseEvent
}

private data class FormState(
    val amountInput: String = "",
    val descriptionInput: String = "",
    val selectedCategory: Category? = null,
    val amountError: AmountError? = null,
    val descriptionError: DescriptionError? = null,
    val categoryError: Boolean = false,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
)

class AddExpenseViewModel(
    private val repository: ExpenseRepository,
    preferences: UserPreferencesRepository,
) : ViewModel() {

    private val form = MutableStateFlow(FormState())
    private val eventChannel = Channel<AddExpenseEvent>(Channel.BUFFERED)

    val events: Flow<AddExpenseEvent> = eventChannel.receiveAsFlow()

    val uiState: StateFlow<AddExpenseUiState> = combine(form, preferences.currency) { formState, currency ->
        AddExpenseUiState(
            amountInput = formState.amountInput,
            descriptionInput = formState.descriptionInput,
            selectedCategory = formState.selectedCategory,
            amountError = formState.amountError,
            descriptionError = formState.descriptionError,
            categoryError = formState.categoryError,
            isSaving = formState.isSaving,
            saveFailed = formState.saveFailed,
            currency = currency,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AddExpenseUiState(),
    )

    fun onAmountChange(value: String) {
        form.update {
            it.copy(
                amountInput = value.take(MAX_AMOUNT_INPUT_LENGTH),
                amountError = null,
                saveFailed = false,
            )
        }
    }

    fun onDescriptionChange(value: String) {
        form.update {
            it.copy(
                descriptionInput = value.take(MAX_DESCRIPTION_LENGTH),
                descriptionError = null,
                saveFailed = false,
            )
        }
    }

    fun onCategorySelected(category: Category) {
        form.update {
            it.copy(
                selectedCategory = category,
                categoryError = false,
                saveFailed = false,
            )
        }
    }

    /**
     * Validates and saves the form. The saving flag is set synchronously before the coroutine
     * starts, so repeated taps cannot insert the same expense twice.
     */
    fun save() {
        val current = form.value
        if (current.isSaving) return

        val amountResult = MoneyParser.parse(current.amountInput)
        val amountError = (amountResult as? AmountParseResult.Failure)?.error
        val descriptionError = if (current.descriptionInput.isBlank()) DescriptionError.BLANK else null
        val categoryError = current.selectedCategory == null

        if (amountError != null || descriptionError != null || categoryError) {
            form.update {
                it.copy(
                    amountError = amountError,
                    descriptionError = descriptionError,
                    categoryError = categoryError,
                    saveFailed = false,
                )
            }
            return
        }

        val amountMinor = (amountResult as AmountParseResult.Success).amountMinor
        val description = current.descriptionInput.trim()
        val category = requireNotNull(current.selectedCategory)

        form.update {
            it.copy(
                isSaving = true,
                saveFailed = false,
                amountError = null,
                descriptionError = null,
                categoryError = false,
            )
        }

        viewModelScope.launch {
            try {
                repository.addExpense(
                    amountMinor = amountMinor,
                    description = description,
                    category = category,
                )
                eventChannel.send(AddExpenseEvent.Saved)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                form.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }

    companion object {
        const val MAX_DESCRIPTION_LENGTH = 100
        private const val MAX_AMOUNT_INPUT_LENGTH = 24

        fun factory(
            repository: ExpenseRepository,
            preferences: UserPreferencesRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { AddExpenseViewModel(repository, preferences) }
        }
    }
}
