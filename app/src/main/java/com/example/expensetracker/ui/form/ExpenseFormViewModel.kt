package com.example.expensetracker.ui.form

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

data class ExpenseFormUiState(
    val isEditing: Boolean = false,
    /** True only while an existing expense is being loaded for editing. */
    val isLoading: Boolean = false,
    /** The expense could not be read because of a storage error; [retryLoad] can try again. */
    val loadFailed: Boolean = false,
    /** The expense no longer exists, either at load time or when the update was applied. */
    val notFound: Boolean = false,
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

sealed interface ExpenseFormEvent {
    data object Saved : ExpenseFormEvent
}

private data class FormState(
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
    val notFound: Boolean = false,
    val amountInput: String = "",
    val descriptionInput: String = "",
    val selectedCategory: Category? = null,
    val amountError: AmountError? = null,
    val descriptionError: DescriptionError? = null,
    val categoryError: Boolean = false,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
)

/**
 * Drives the expense form in both modes:
 * - [expenseId] `null`: add a new expense.
 * - [expenseId] non-null: load that expense, prefill the form and update the same row on save.
 *
 * The existing expense is read once when the form is created rather than observed, so a
 * database emission can never overwrite edits the user is typing. The id is kept by the
 * ViewModel and reused on save; the user-editable fields are the only values passed to the
 * repository, which leaves the row's identity and original creation timestamp untouched.
 */
class ExpenseFormViewModel(
    private val repository: ExpenseRepository,
    preferences: UserPreferencesRepository,
    private val expenseId: Long? = null,
) : ViewModel() {

    private val form = MutableStateFlow(FormState(isLoading = expenseId != null))
    private val eventChannel = Channel<ExpenseFormEvent>(Channel.BUFFERED)

    val events: Flow<ExpenseFormEvent> = eventChannel.receiveAsFlow()

    init {
        if (expenseId != null) {
            loadExpense()
        }
    }

    val uiState: StateFlow<ExpenseFormUiState> = combine(form, preferences.currency) { formState, currency ->
        ExpenseFormUiState(
            isEditing = expenseId != null,
            isLoading = formState.isLoading,
            loadFailed = formState.loadFailed,
            notFound = formState.notFound,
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
        initialValue = ExpenseFormUiState(
            isEditing = expenseId != null,
            isLoading = expenseId != null,
        ),
    )

    /** Retries loading the expense after a storage failure. Ignored when not editing or loading. */
    fun retryLoad() {
        if (expenseId == null || form.value.isLoading) return
        loadExpense()
    }

    private fun loadExpense() {
        val id = expenseId ?: return
        form.update { it.copy(isLoading = true, loadFailed = false) }
        viewModelScope.launch {
            try {
                val expense = repository.getExpense(id)
                if (expense == null) {
                    form.update { it.copy(isLoading = false, notFound = true) }
                } else {
                    form.update {
                        it.copy(
                            isLoading = false,
                            loadFailed = false,
                            notFound = false,
                            amountInput = MoneyParser.formatInput(expense.amountMinor),
                            descriptionInput = expense.description,
                            selectedCategory = expense.category,
                            amountError = null,
                            descriptionError = null,
                            categoryError = false,
                            saveFailed = false,
                        )
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                form.update { it.copy(isLoading = false, loadFailed = true) }
            }
        }
    }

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
     * Validates and saves the form. In edit mode the update targets [expenseId] and only the
     * user-editable fields. The saving flag is set synchronously before the coroutine starts,
     * so repeated taps cannot insert or update the same expense twice.
     */
    fun save() {
        val current = form.value
        if (current.isSaving || current.isLoading || current.loadFailed || current.notFound) return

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
                if (expenseId == null) {
                    repository.addExpense(
                        amountMinor = amountMinor,
                        description = description,
                        category = category,
                    )
                } else {
                    val updated = repository.updateExpense(
                        id = expenseId,
                        amountMinor = amountMinor,
                        description = description,
                        category = category,
                    )
                    if (!updated) {
                        // The row was deleted after the form loaded it. Saving again cannot
                        // succeed, so surface the missing-record state instead of an error.
                        form.update { it.copy(isSaving = false, notFound = true) }
                        return@launch
                    }
                }
                eventChannel.send(ExpenseFormEvent.Saved)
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
            expenseId: Long? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ExpenseFormViewModel(repository, preferences, expenseId) }
        }
    }
}
