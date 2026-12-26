package com.example.expensetracker

import com.example.expensetracker.data.ExpenseRepository
import com.example.expensetracker.data.IncomeRepository
import com.example.expensetracker.data.SourceMutationResult
import com.example.expensetracker.data.UserPreferencesRepository
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DefaultIncomeSources
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.Expense
import com.example.expensetracker.model.Income
import com.example.expensetracker.model.IncomeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class FakeExpenseRepository : ExpenseRepository {
    private val stored = MutableStateFlow<List<Expense>>(emptyList())
    private var nextId = 1L

    var observeFailure: Exception? = null
    var addFailure: Exception? = null
    var updateFailure: Exception? = null
    var deleteFailure: Exception? = null
    var getFailure: Exception? = null
    var addGate: CompletableDeferred<Unit>? = null
    var updateGate: CompletableDeferred<Unit>? = null

    var addCalls: Int = 0
        private set
    var lastAdded: Expense? = null
        private set
    var getCalls: Int = 0
        private set
    var updateCalls: Int = 0
        private set
    var lastUpdated: Expense? = null
        private set

    fun setExpenses(vararg expenses: Expense) {
        stored.value = expenses.toList()
        nextId = (expenses.maxOfOrNull { it.id } ?: 0L) + 1L
    }

    fun currentExpenses(): List<Expense> = stored.value

    override fun observeExpenses(category: Category?): Flow<List<Expense>> = flow {
        observeFailure?.let { throw it }
        emitAll(
            stored.map { all ->
                all.filter { category == null || it.category == category }
                    .sortedWith(compareByDescending<Expense> { it.createdAt }.thenByDescending { it.id })
            },
        )
    }

    override suspend fun getExpense(id: Long): Expense? {
        getCalls++
        getFailure?.let { throw it }
        return stored.value.firstOrNull { it.id == id }
    }

    override suspend fun addExpense(
        amountMinor: Long,
        description: String,
        category: Category,
        createdAt: Long,
    ): Long {
        addCalls++
        addFailure?.let { throw it }
        addGate?.await()
        val expense = Expense(
            id = nextId++,
            amountMinor = amountMinor,
            description = description,
            category = category,
            createdAt = createdAt,
        )
        lastAdded = expense
        stored.value = stored.value + expense
        return expense.id
    }

    override suspend fun updateExpense(
        id: Long,
        amountMinor: Long,
        description: String,
        category: Category,
    ): Boolean {
        updateCalls++
        updateFailure?.let { throw it }
        updateGate?.await()
        val existing = stored.value.firstOrNull { it.id == id } ?: return false
        // Deliberately mirrors the production DAO: only user-editable fields change.
        val updated = existing.copy(
            amountMinor = amountMinor,
            description = description,
            category = category,
        )
        lastUpdated = updated
        stored.value = stored.value.map { if (it.id == id) updated else it }
        return true
    }

    override suspend fun deleteExpense(id: Long) {
        deleteFailure?.let { throw it }
        stored.value = stored.value.filterNot { it.id == id }
    }
}

class FakeUserPreferencesRepository(
    initialCurrency: DisplayCurrency = DisplayCurrency.default,
) : UserPreferencesRepository {
    private val currencyState = MutableStateFlow(initialCurrency)

    var failWrites: Boolean = false

    override val currency: Flow<DisplayCurrency> = currencyState

    override suspend fun setCurrency(currency: DisplayCurrency) {
        if (failWrites) throw IllegalStateException("Simulated preference write failure")
        currencyState.value = currency
    }
}

class FakeIncomeRepository : IncomeRepository {
    private val stored = MutableStateFlow<List<Income>>(emptyList())
    private val sources = MutableStateFlow(
        DefaultIncomeSources.names.mapIndexed { index, name ->
            IncomeSource(id = index + 1L, name = name, isDefault = true, createdAt = 1L)
        },
    )
    private var nextId = 1L
    private var nextSourceId = DefaultIncomeSources.names.size + 1L

    var addFailure: Throwable? = null
    var updateFailure: Throwable? = null
    var deleteFailure: Throwable? = null
    var loadFailure: Throwable? = null

    fun setIncomes(items: List<Income>) {
        stored.value = items
        nextId = (items.maxOfOrNull { it.id } ?: 0L) + 1L
    }

    override fun observeIncomes(
        source: String?,
        startMillis: Long?,
        endMillis: Long?,
    ): Flow<List<Income>> = stored.map { list ->
        list.filter { item ->
            (source == null || item.source == source) &&
                (startMillis == null || item.date >= startMillis) &&
                (endMillis == null || item.date < endMillis)
        }.sortedWith(compareByDescending<Income> { it.date }.thenByDescending { it.createdAt }.thenByDescending { it.id })
    }

    override suspend fun getIncome(id: Long): Income? {
        loadFailure?.let { throw it }
        return stored.value.firstOrNull { it.id == id }
    }

    override suspend fun addIncome(
        amountMinor: Long,
        source: String,
        description: String,
        date: Long,
        nowMillis: Long,
    ): Long {
        addFailure?.let { throw it }
        val id = nextId++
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
        updateFailure?.let { throw it }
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
        deleteFailure?.let { throw it }
        stored.value = stored.value.filterNot { it.id == id }
    }

    override fun observeSources(): Flow<List<IncomeSource>> = sources

    override suspend fun addSource(name: String, nowMillis: Long): SourceMutationResult {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return SourceMutationResult.BLANK_NAME
        if (sources.value.any { it.name.equals(trimmed, ignoreCase = true) }) {
            return SourceMutationResult.DUPLICATE_NAME
        }
        val created = IncomeSource(
            id = nextSourceId++,
            name = trimmed,
            isDefault = false,
            createdAt = nowMillis,
        )
        sources.value = sources.value + created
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
