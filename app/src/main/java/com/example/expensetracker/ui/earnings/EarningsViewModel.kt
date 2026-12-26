package com.example.expensetracker.ui.earnings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.data.IncomeRepository
import com.example.expensetracker.data.SourceMutationResult
import com.example.expensetracker.data.UserPreferencesRepository
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.FinancialSummaryCalculator
import com.example.expensetracker.model.Income
import com.example.expensetracker.model.IncomeSource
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
import kotlinx.coroutines.launch
import java.time.ZoneId

enum class IncomeDateFilter {
    ALL_TIME,
    THIS_MONTH,
    TODAY,
}

enum class EarningsMessage {
    DELETE_FAILED,
    CURRENCY_UPDATE_FAILED,
    SOURCE_BLANK,
    SOURCE_DUPLICATE,
    SOURCE_PROTECTED,
    SOURCE_ERROR,
}

data class EarningsUiState(
    val isLoading: Boolean = true,
    val hasLoadError: Boolean = false,
    val incomes: List<Income> = emptyList(),
    val sources: List<IncomeSource> = emptyList(),
    val selectedSource: String? = null,
    val selectedDateFilter: IncomeDateFilter = IncomeDateFilter.ALL_TIME,
    val todayTotalMinor: Long = 0L,
    val monthTotalMinor: Long = 0L,
    val allTimeTotalMinor: Long = 0L,
    val filteredTotalMinor: Long = 0L,
    val currency: DisplayCurrency = DisplayCurrency.default,
    val pendingDelete: Income? = null,
)

class EarningsViewModel(
    private val incomeRepository: IncomeRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    private val selectedSource = MutableStateFlow<String?>(null)
    private val selectedDateFilter = MutableStateFlow(IncomeDateFilter.ALL_TIME)
    private val pendingDelete = MutableStateFlow<Income?>(null)

    private val _messages = Channel<EarningsMessage>(Channel.BUFFERED)
    val messages: Flow<EarningsMessage> = _messages.receiveAsFlow()

    private val allIncomes = incomeRepository.observeIncomes()
        .catch { emit(emptyList()) }

    val uiState: StateFlow<EarningsUiState> = combine(
        allIncomes,
        incomeRepository.observeSources().catch { emit(emptyList()) },
        preferencesRepository.currency.catch { emit(DisplayCurrency.default) },
        selectedSource,
        selectedDateFilter,
    ) { incomes, sources, currency, sourceFilter, dateFilter ->
        val now = nowProvider()
        val (dayStart, dayEnd) = FinancialSummaryCalculator.dayBoundsMillis(now, zoneId)
        val (monthStart, monthEnd) = FinancialSummaryCalculator.monthBoundsMillis(now, zoneId)

        val todayTotal = incomes.filter { it.date in dayStart until dayEnd }.sumOf { it.amountMinor }
        val monthTotal = incomes.filter { it.date in monthStart until monthEnd }.sumOf { it.amountMinor }
        val allTimeTotal = incomes.sumOf { it.amountMinor }

        val filtered = incomes.filter { income ->
            val matchesSource = sourceFilter == null || income.source == sourceFilter
            val matchesDate = when (dateFilter) {
                IncomeDateFilter.ALL_TIME -> true
                IncomeDateFilter.THIS_MONTH -> income.date in monthStart until monthEnd
                IncomeDateFilter.TODAY -> income.date in dayStart until dayEnd
            }
            matchesSource && matchesDate
        }

        EarningsUiState(
            isLoading = false,
            incomes = filtered,
            sources = sources,
            selectedSource = sourceFilter,
            selectedDateFilter = dateFilter,
            todayTotalMinor = todayTotal,
            monthTotalMinor = monthTotal,
            allTimeTotalMinor = allTimeTotal,
            filteredTotalMinor = filtered.sumOf { it.amountMinor },
            currency = currency,
        )
    }
        .combine(pendingDelete) { state, deleteTarget ->
            state.copy(pendingDelete = deleteTarget)
        }
        .catch { e ->
            if (e is CancellationException) throw e
            emit(EarningsUiState(isLoading = false, hasLoadError = true))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = EarningsUiState(),
        )

    fun selectSource(source: String?) {
        selectedSource.value = source
    }

    fun selectDateFilter(filter: IncomeDateFilter) {
        selectedDateFilter.value = filter
    }

    fun selectCurrency(currency: DisplayCurrency) {
        viewModelScope.launch {
            try {
                preferencesRepository.setCurrency(currency)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.trySend(EarningsMessage.CURRENCY_UPDATE_FAILED)
            }
        }
    }

    fun requestDelete(income: Income) {
        pendingDelete.value = income
    }

    fun dismissDelete() {
        pendingDelete.value = null
    }

    fun confirmDelete() {
        val target = pendingDelete.value ?: return
        pendingDelete.value = null
        viewModelScope.launch {
            try {
                incomeRepository.deleteIncome(target.id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.trySend(EarningsMessage.DELETE_FAILED)
            }
        }
    }

    fun addSource(name: String) {
        viewModelScope.launch {
            try {
                when (incomeRepository.addSource(name)) {
                    SourceMutationResult.SUCCESS -> Unit
                    SourceMutationResult.BLANK_NAME -> _messages.trySend(EarningsMessage.SOURCE_BLANK)
                    SourceMutationResult.DUPLICATE_NAME -> _messages.trySend(EarningsMessage.SOURCE_DUPLICATE)
                    SourceMutationResult.PROTECTED_DEFAULT -> _messages.trySend(EarningsMessage.SOURCE_PROTECTED)
                    SourceMutationResult.NOT_FOUND -> _messages.trySend(EarningsMessage.SOURCE_ERROR)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.trySend(EarningsMessage.SOURCE_ERROR)
            }
        }
    }

    fun renameSource(source: IncomeSource, newName: String) {
        viewModelScope.launch {
            try {
                val result = incomeRepository.renameSource(source.id, newName)
                when (result) {
                    SourceMutationResult.SUCCESS -> {
                        if (selectedSource.value == source.name) {
                            selectedSource.value = newName.trim()
                        }
                    }
                    SourceMutationResult.BLANK_NAME -> _messages.trySend(EarningsMessage.SOURCE_BLANK)
                    SourceMutationResult.DUPLICATE_NAME -> _messages.trySend(EarningsMessage.SOURCE_DUPLICATE)
                    SourceMutationResult.PROTECTED_DEFAULT -> _messages.trySend(EarningsMessage.SOURCE_PROTECTED)
                    SourceMutationResult.NOT_FOUND -> _messages.trySend(EarningsMessage.SOURCE_ERROR)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.trySend(EarningsMessage.SOURCE_ERROR)
            }
        }
    }

    fun deleteCustomSource(source: IncomeSource) {
        viewModelScope.launch {
            try {
                when (incomeRepository.deleteCustomSource(source.id)) {
                    SourceMutationResult.SUCCESS -> {
                        if (selectedSource.value == source.name) {
                            selectedSource.value = null
                        }
                    }
                    SourceMutationResult.PROTECTED_DEFAULT -> _messages.trySend(EarningsMessage.SOURCE_PROTECTED)
                    else -> _messages.trySend(EarningsMessage.SOURCE_ERROR)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.trySend(EarningsMessage.SOURCE_ERROR)
            }
        }
    }

    companion object {
        fun factory(
            incomeRepository: IncomeRepository,
            preferencesRepository: UserPreferencesRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                EarningsViewModel(incomeRepository, preferencesRepository) as T
        }
    }
}
