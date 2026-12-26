package com.example.expensetracker.ui.earnings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.data.IncomeRepository
import com.example.expensetracker.data.UserPreferencesRepository
import com.example.expensetracker.model.AmountError
import com.example.expensetracker.model.AmountParseResult
import com.example.expensetracker.model.DefaultIncomeSources
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.MoneyParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class IncomeFormMode {
    ADD,
    EDIT,
}

enum class IncomeFormEvent {
    Saved,
}

data class IncomeFormUiState(
    val mode: IncomeFormMode = IncomeFormMode.ADD,
    val isLoading: Boolean = false,
    val isNotFound: Boolean = false,
    val loadError: Boolean = false,
    val amountInput: String = "",
    val descriptionInput: String = "",
    val selectedSource: String? = null,
    val dateMillis: Long = System.currentTimeMillis(),
    val availableSources: List<String> = DefaultIncomeSources.names,
    val currency: DisplayCurrency = DisplayCurrency.default,
    val amountError: AmountError? = null,
    val sourceError: Boolean = false,
    val saveError: Boolean = false,
    val isSaving: Boolean = false,
)

class IncomeFormViewModel(
    private val incomeRepository: IncomeRepository,
    preferencesRepository: UserPreferencesRepository,
    private val incomeId: Long? = null,
    private val nowProvider: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val mode: IncomeFormMode = if (incomeId == null) IncomeFormMode.ADD else IncomeFormMode.EDIT

    private val formState = MutableStateFlow(
        IncomeFormUiState(
            mode = mode,
            isLoading = mode == IncomeFormMode.EDIT,
            dateMillis = nowProvider(),
        ),
    )

    private val _events = Channel<IncomeFormEvent>(Channel.BUFFERED)
    val events: Flow<IncomeFormEvent> = _events.receiveAsFlow()

    val uiState: StateFlow<IncomeFormUiState> = combine(
        formState,
        incomeRepository.observeSources().catch { emit(emptyList()) },
        preferencesRepository.currency.catch { emit(DisplayCurrency.default) },
    ) { state, sources, currency ->
        val sourceNames = if (sources.isNotEmpty()) {
            sources.map { it.name }
        } else {
            DefaultIncomeSources.names
        }
        val mergedSources = if (state.selectedSource != null && state.selectedSource !in sourceNames) {
            sourceNames + state.selectedSource
        } else {
            sourceNames
        }
        state.copy(
            availableSources = mergedSources,
            currency = currency,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = formState.value,
    )

    init {
        if (incomeId != null) {
            loadIncome(incomeId)
        }
    }

    fun retryLoad() {
        val id = incomeId ?: return
        loadIncome(id)
    }

    private fun loadIncome(id: Long) {
        formState.update { it.copy(isLoading = true, isNotFound = false, loadError = false) }
        viewModelScope.launch {
            try {
                val income = incomeRepository.getIncome(id)
                if (income == null) {
                    formState.update { it.copy(isLoading = false, isNotFound = true) }
                } else {
                    formState.update {
                        it.copy(
                            isLoading = false,
                            amountInput = MoneyParser.formatInput(income.amountMinor),
                            descriptionInput = income.description,
                            selectedSource = income.source,
                            dateMillis = income.date,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                formState.update { it.copy(isLoading = false, loadError = true) }
            }
        }
    }

    fun onAmountChanged(value: String) {
        formState.update { it.copy(amountInput = value, amountError = null, saveError = false) }
    }

    fun onDescriptionChanged(value: String) {
        formState.update {
            it.copy(
                descriptionInput = value.take(MAX_DESCRIPTION_LENGTH),
                saveError = false,
            )
        }
    }

    fun onSourceSelected(source: String) {
        formState.update { it.copy(selectedSource = source, sourceError = false, saveError = false) }
    }

    fun onDateSelected(dateMillis: Long) {
        formState.update { it.copy(dateMillis = dateMillis, saveError = false) }
    }

    fun save() {
        val current = formState.value
        if (current.isLoading || current.isNotFound || current.loadError || current.isSaving) return

        val parsed = MoneyParser.parse(current.amountInput)
        val amountError = (parsed as? AmountParseResult.Failure)?.error
        val source = current.selectedSource?.trim()?.takeIf { it.isNotEmpty() }

        if (amountError != null || source == null) {
            formState.update {
                it.copy(
                    amountError = amountError,
                    sourceError = source == null,
                )
            }
            return
        }

        val amountMinor = (parsed as AmountParseResult.Success).amountMinor
        val description = current.descriptionInput.trim()

        formState.update { it.copy(isSaving = true, saveError = false) }
        viewModelScope.launch {
            try {
                if (incomeId == null) {
                    incomeRepository.addIncome(
                        amountMinor = amountMinor,
                        source = source,
                        description = description,
                        date = current.dateMillis,
                    )
                    _events.send(IncomeFormEvent.Saved)
                } else {
                    val updated = incomeRepository.updateIncome(
                        id = incomeId,
                        amountMinor = amountMinor,
                        source = source,
                        description = description,
                        date = current.dateMillis,
                    )
                    if (updated) {
                        _events.send(IncomeFormEvent.Saved)
                    } else {
                        formState.update { it.copy(isSaving = false, isNotFound = true) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                formState.update { it.copy(isSaving = false, saveError = true) }
            }
        }
    }

    companion object {
        const val MAX_DESCRIPTION_LENGTH = 100

        fun factory(
            incomeRepository: IncomeRepository,
            preferencesRepository: UserPreferencesRepository,
            incomeId: Long?,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                IncomeFormViewModel(incomeRepository, preferencesRepository, incomeId) as T
        }
    }
}
