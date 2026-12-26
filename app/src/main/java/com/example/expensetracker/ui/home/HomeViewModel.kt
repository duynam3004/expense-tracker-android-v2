package com.example.expensetracker.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.expensetracker.data.ExpenseRepository
import com.example.expensetracker.data.UserPreferencesRepository
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.Expense
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val expenses: List<Expense> = emptyList(),
    val selectedCategory: Category? = null,
    val currency: DisplayCurrency = DisplayCurrency.default,
    val totalMinor: Long = 0L,
    val isLoading: Boolean = true,
    val pendingDelete: Expense? = null,
    val hasLoadError: Boolean = false,
)

enum class HomeMessage {
    DELETE_FAILED,
    CURRENCY_UPDATE_FAILED,
}

class HomeViewModel(
    private val repository: ExpenseRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    private val selectedCategory = MutableStateFlow<Category?>(null)
    private val pendingDelete = MutableStateFlow<Expense?>(null)
    private val messageChannel = Channel<HomeMessage>(Channel.BUFFERED)

    val messages: Flow<HomeMessage> = messageChannel.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val filteredExpenses: Flow<List<Expense>> =
        selectedCategory.flatMapLatest { category -> repository.observeExpenses(category) }

    /**
     * The summary and the list come from the same combined state, so the displayed total always
     * matches exactly the expenses currently visible for the chosen filter.
     */
    val uiState: StateFlow<HomeUiState> = combine(
        selectedCategory,
        filteredExpenses,
        preferences.currency,
        pendingDelete,
    ) { category, expenses, currency, deleteTarget ->
        HomeUiState(
            expenses = expenses,
            selectedCategory = category,
            currency = currency,
            totalMinor = expenses.sumOf { it.amountMinor },
            isLoading = false,
            pendingDelete = deleteTarget,
        )
    }
        .catch {
            emit(
                HomeUiState(
                    selectedCategory = selectedCategory.value,
                    pendingDelete = pendingDelete.value,
                    isLoading = false,
                    hasLoadError = true,
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(),
        )

    fun selectCategory(category: Category?) {
        selectedCategory.value = category
    }

    fun requestDelete(expense: Expense) {
        pendingDelete.value = expense
    }

    fun dismissDelete() {
        pendingDelete.value = null
    }

    fun confirmDelete() {
        val target = pendingDelete.value ?: return
        pendingDelete.value = null
        viewModelScope.launch {
            try {
                repository.deleteExpense(target.id)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                messageChannel.send(HomeMessage.DELETE_FAILED)
            }
        }
    }

    fun setCurrency(currency: DisplayCurrency) {
        viewModelScope.launch {
            try {
                preferences.setCurrency(currency)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                messageChannel.send(HomeMessage.CURRENCY_UPDATE_FAILED)
            }
        }
    }

    companion object {
        fun factory(
            repository: ExpenseRepository,
            preferences: UserPreferencesRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(repository, preferences) }
        }
    }
}
