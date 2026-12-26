package com.example.expensetracker

import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner
import com.example.expensetracker.data.ExpenseRepository
import com.example.expensetracker.data.IncomeRepository
import com.example.expensetracker.data.SourceMutationResult
import com.example.expensetracker.data.UserPreferencesRepository
import com.example.expensetracker.di.AppContainer
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DefaultIncomeSources
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.Expense
import com.example.expensetracker.model.Income
import com.example.expensetracker.model.IncomeSource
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
    val fakeIncomes = InMemoryIncomeRepository()
    val fakePreferences = InMemoryUserPreferencesRepository()

    override val expenseRepository: ExpenseRepository = fakeExpenses
    override val incomeRepository: IncomeRepository = fakeIncomes
    override val userPreferencesRepository: UserPreferencesRepository = fakePreferences

    fun reset() {
        fakeExpenses.reset()
        fakeIncomes.reset()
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

class InMemoryIncomeRepository : IncomeRepository {
    private val stored = MutableStateFlow<List<Income>>(emptyList())
    private val sources = MutableStateFlow(defaultSources())
    private val nextId = AtomicLong(1L)
    private val nextSourceId = AtomicLong(DefaultIncomeSources.names.size + 1L)

    private fun defaultSources(): List<IncomeSource> =
        DefaultIncomeSources.names.mapIndexed { index, name ->
            IncomeSource(id = index + 1L, name = name, isDefault = true, createdAt = 1L)
        }

    fun reset() {
        stored.value = emptyList()
        sources.value = defaultSources()
        nextId.set(1L)
        nextSourceId.set(DefaultIncomeSources.names.size + 1L)
    }

    fun snapshot(): List<Income> = stored.value

    override fun observeIncomes(
        source: String?,
        startMillis: Long?,
        endMillis: Long?,
    ): Flow<List<Income>> = stored.map { all ->
        all.filter { item ->
            (source == null || item.source == source) &&
                (startMillis == null || item.date >= startMillis) &&
                (endMillis == null || item.date < endMillis)
        }.sortedWith(compareByDescending<Income> { it.date }.thenByDescending { it.createdAt }.thenByDescending { it.id })
    }

    override suspend fun getIncome(id: Long): Income? = stored.value.firstOrNull { it.id == id }

    override suspend fun addIncome(
        amountMinor: Long,
        source: String,
        description: String,
        date: Long,
        nowMillis: Long,
    ): Long {
        val id = nextId.getAndIncrement()
        val income = Income(
            id = id,
            amountMinor = amountMinor,
            source = source.trim(),
            description = description.trim(),
            date = date,
            createdAt = nowMillis,
            updatedAt = nowMillis,
        )
        stored.value = stored.value + income
        return id
    }

    override suspend fun updateIncome(
        id: Long,
        amountMinor: Long,
        source: String,
        description: String,
        date: Long,
        updatedAt: Long,
    ): Boolean {
        val existing = stored.value.firstOrNull { it.id == id } ?: return false
        val updated = existing.copy(
            amountMinor = amountMinor,
            source = source.trim(),
            description = description.trim(),
            date = date,
            updatedAt = updatedAt,
        )
        stored.value = stored.value.map { if (it.id == id) updated else it }
        return true
    }

    override suspend fun deleteIncome(id: Long) {
        stored.value = stored.value.filterNot { it.id == id }
    }

    override fun observeSources(): Flow<List<IncomeSource>> = sources

    override suspend fun addSource(name: String, nowMillis: Long): SourceMutationResult {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return SourceMutationResult.BLANK_NAME
        if (sources.value.any { it.name.equals(trimmed, ignoreCase = true) }) {
            return SourceMutationResult.DUPLICATE_NAME
        }
        sources.value = sources.value + IncomeSource(
            id = nextSourceId.getAndIncrement(),
            name = trimmed,
            isDefault = false,
            createdAt = nowMillis,
        )
        return SourceMutationResult.SUCCESS
    }

    override suspend fun renameSource(id: Long, newName: String): SourceMutationResult {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return SourceMutationResult.BLANK_NAME
        val existing = sources.value.firstOrNull { it.id == id } ?: return SourceMutationResult.NOT_FOUND
        if (sources.value.any { it.id != id && it.name.equals(trimmed, ignoreCase = true) }) {
            return SourceMutationResult.DUPLICATE_NAME
        }
        sources.value = sources.value.map { if (it.id == id) it.copy(name = trimmed) else it }
        stored.value = stored.value.map { if (it.source == existing.name) it.copy(source = trimmed) else it }
        return SourceMutationResult.SUCCESS
    }

    override suspend fun deleteCustomSource(id: Long): SourceMutationResult {
        val existing = sources.value.firstOrNull { it.id == id } ?: return SourceMutationResult.NOT_FOUND
        if (existing.isDefault) return SourceMutationResult.PROTECTED_DEFAULT
        sources.value = sources.value.filterNot { it.id == id }
        return SourceMutationResult.SUCCESS
    }
}
