package com.example.expensetracker

import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner
import com.example.expensetracker.data.ExpenseRepository
import com.example.expensetracker.data.UserPreferencesRepository
import com.example.expensetracker.di.AppContainer
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.Expense
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Instrumentation runner that swaps the production Room/DataStore container for an in-memory one,
 * so Compose UI tests start from a deterministic, empty state and never touch user data.
 */
class ExpenseTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application =
        super.newApplication(cl, TestExpenseApplication::class.java.name, context)
}

class TestExpenseApplication : ExpenseApplication() {
    lateinit var testContainer: TestAppContainer
        private set

    override fun createContainer(): AppContainer =
        TestAppContainer().also { testContainer = it }
}

class TestAppContainer : AppContainer {
    val fakeExpenses = InMemoryExpenseRepository()
    val fakePreferences = InMemoryUserPreferencesRepository()

    override val expenseRepository: ExpenseRepository = fakeExpenses
    override val userPreferencesRepository: UserPreferencesRepository = fakePreferences

    fun reset() {
        fakeExpenses.reset()
        fakePreferences.reset()
    }
}

class InMemoryExpenseRepository : ExpenseRepository {
    private val stored = MutableStateFlow<List<Expense>>(emptyList())
    private val nextId = AtomicLong(1L)

    fun reset() {
        stored.value = emptyList()
        nextId.set(1L)
    }

    fun snapshot(): List<Expense> = stored.value

    override fun observeExpenses(category: Category?): Flow<List<Expense>> =
        stored.map { all ->
            all.filter { category == null || it.category == category }
                .sortedWith(compareByDescending<Expense> { it.createdAt }.thenByDescending { it.id })
        }

    override suspend fun getExpense(id: Long): Expense? = stored.value.firstOrNull { it.id == id }

    override suspend fun addExpense(
        amountMinor: Long,
        description: String,
        category: Category,
        createdAt: Long,
    ): Long {
        val id = nextId.getAndIncrement()
        val expense = Expense(
            id = id,
            amountMinor = amountMinor,
            description = description,
            category = category,
            createdAt = createdAt,
        )
        stored.value = stored.value + expense
        return id
    }

    override suspend fun updateExpense(
        id: Long,
        amountMinor: Long,
        description: String,
        category: Category,
    ): Boolean {
        val existing = stored.value.firstOrNull { it.id == id } ?: return false
        val updated = existing.copy(
            amountMinor = amountMinor,
            description = description,
            category = category,
        )
        stored.value = stored.value.map { if (it.id == id) updated else it }
        return true
    }

    override suspend fun deleteExpense(id: Long) {
        stored.value = stored.value.filterNot { it.id == id }
    }
}

class InMemoryUserPreferencesRepository : UserPreferencesRepository {
    private val currencyState = MutableStateFlow(DisplayCurrency.USD)

    fun reset() {
        currencyState.value = DisplayCurrency.USD
    }

    override val currency: Flow<DisplayCurrency> = currencyState

    override suspend fun setCurrency(currency: DisplayCurrency) {
        currencyState.value = currency
    }
}
