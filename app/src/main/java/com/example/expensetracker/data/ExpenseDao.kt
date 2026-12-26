package com.example.expensetracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.expensetracker.model.Expense
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    /**
     * Streams expenses newest first. Passing a null category returns every expense;
     * passing a category name returns only that category.
     */
    @Query(
        """
        SELECT * FROM expenses
        WHERE (:category IS NULL OR category = :category)
        ORDER BY createdAt DESC, id DESC
        """,
    )
    fun observeExpenses(category: String?): Flow<List<Expense>>

    @Insert
    suspend fun insert(expense: Expense): Long

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
