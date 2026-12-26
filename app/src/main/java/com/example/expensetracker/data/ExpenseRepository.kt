package com.example.expensetracker.data

import com.example.expensetracker.model.Category
import com.example.expensetracker.model.Expense
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun observeExpenses(category: Category? = null): Flow<List<Expense>>

    suspend fun getExpense(id: Long): Expense?

    suspend fun addExpense(
        amountMinor: Long,
        description: String,
        category: Category,
        createdAt: Long = System.currentTimeMillis(),
    ): Long

    /**
     * Changes the amount, description and category of the expense with [id] in place.
     *
     * The expense keeps its id and original creation timestamp. Returns `false` when no expense
     * with that id exists, so callers can tell an edit was not applied.
     */
    suspend fun updateExpense(
        id: Long,
        amountMinor: Long,
        description: String,
        category: Category,
    ): Boolean

    suspend fun deleteExpense(id: Long)
}

class RoomExpenseRepository(
    private val dao: ExpenseDao,
    private val onDataChanged: () -> Unit = {},
) : ExpenseRepository {
    override fun observeExpenses(category: Category?): Flow<List<Expense>> =
        dao.observeExpenses(category?.name)

    override suspend fun getExpense(id: Long): Expense? = dao.getById(id)

    override suspend fun addExpense(
        amountMinor: Long,
        description: String,
        category: Category,
        createdAt: Long,
    ): Long {
        val id = dao.insert(
            Expense(
                amountMinor = amountMinor,
                description = description,
                category = category,
                createdAt = createdAt,
            ),
        )
        onDataChanged()
        return id
    }

    override suspend fun updateExpense(
        id: Long,
        amountMinor: Long,
        description: String,
        category: Category,
    ): Boolean {
        val updated = dao.updateFields(
            id = id,
            amountMinor = amountMinor,
            description = description,
            category = category,
        ) > 0
        if (updated) {
            onDataChanged()
        }
        return updated
    }

    override suspend fun deleteExpense(id: Long) {
        if (dao.deleteById(id) > 0) {
            onDataChanged()
        }
    }
}
