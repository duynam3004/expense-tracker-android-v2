package com.example.expensetracker.data

import com.example.expensetracker.model.Category
import com.example.expensetracker.model.Expense
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun observeExpenses(category: Category? = null): Flow<List<Expense>>

    suspend fun addExpense(
        amountMinor: Long,
        description: String,
        category: Category,
        createdAt: Long = System.currentTimeMillis(),
    ): Long

    suspend fun deleteExpense(id: Long)
}

class RoomExpenseRepository(
    private val dao: ExpenseDao,
) : ExpenseRepository {
    override fun observeExpenses(category: Category?): Flow<List<Expense>> =
        dao.observeExpenses(category?.name)

    override suspend fun addExpense(
        amountMinor: Long,
        description: String,
        category: Category,
        createdAt: Long,
    ): Long = dao.insert(
        Expense(
            amountMinor = amountMinor,
            description = description,
            category = category,
            createdAt = createdAt,
        ),
    )

    override suspend fun deleteExpense(id: Long) {
        dao.deleteById(id)
    }
}
