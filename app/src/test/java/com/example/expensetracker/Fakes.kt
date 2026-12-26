package com.example.expensetracker

import com.example.expensetracker.data.ExpenseRepository
import com.example.expensetracker.data.UserPreferencesRepository
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.Expense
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
