package com.example.expensetracker.ui.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.data.ExpenseRepository
import com.example.expensetracker.data.IncomeRepository
import com.example.expensetracker.data.UserPreferencesRepository
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.FinancialOverview
import com.example.expensetracker.model.FinancialSummaryCalculator
import com.example.expensetracker.model.SummaryPeriod
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId

data class OverviewUiState(
    val isLoading: Boolean = true,
    val hasLoadError: Boolean = false,
    val selectedPeriod: SummaryPeriod = SummaryPeriod.THIS_MONTH,
    val overview: FinancialOverview = FinancialOverview(),
    val currency: DisplayCurrency = DisplayCurrency.default,
)

class OverviewViewModel(
    incomeRepository: IncomeRepository,
    expenseRepository: ExpenseRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(SummaryPeriod.THIS_MONTH)

    val uiState: StateFlow<OverviewUiState> = combine(
        incomeRepository.observeIncomes(),
        expenseRepository.observeExpenses(),
        preferencesRepository.currency.catch { emit(DisplayCurrency.default) },
        selectedPeriod,
    ) { incomes, expenses, currency, period ->
        OverviewUiState(
            isLoading = false,
            selectedPeriod = period,
            overview = FinancialSummaryCalculator.compute(
                incomes = incomes,
                expenses = expenses,
                nowMillis = nowProvider(),
                zoneId = zoneId,
            ),
            currency = currency,
        )
    }
        .catch { e ->
            if (e is CancellationException) throw e
            emit(OverviewUiState(isLoading = false, hasLoadError = true))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = OverviewUiState(),
        )

    fun selectPeriod(period: SummaryPeriod) {
        selectedPeriod.value = period
    }

    fun selectCurrency(currency: DisplayCurrency) {
        viewModelScope.launch {
            try {
                preferencesRepository.setCurrency(currency)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Non-fatal: currency picker remains functional.
            }
        }
    }

    companion object {
        fun factory(
            incomeRepository: IncomeRepository,
            expenseRepository: ExpenseRepository,
            preferencesRepository: UserPreferencesRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                OverviewViewModel(incomeRepository, expenseRepository, preferencesRepository) as T
        }
    }
}
