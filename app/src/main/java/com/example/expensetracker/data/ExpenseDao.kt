package com.example.expensetracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.expensetracker.model.Category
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

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: Long): Expense?

    @Insert
    suspend fun insert(expense: Expense): Long

    /**
     * Updates only the user-editable fields of an existing row. The primary key and the
     * original [Expense.createdAt] are deliberately not part of the statement, so editing an
     * expense can never rewrite its identity or its place in the chronological history.
     *
     * @return the number of rows changed: 1 when the expense exists, 0 when it does not.
     */
    @Query(
        """
        UPDATE expenses
        SET amountMinor = :amountMinor, description = :description, category = :category
        WHERE id = :id
        """,
    )
    suspend fun updateFields(
        id: Long,
        amountMinor: Long,
        description: String,
        category: Category,
    ): Int

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
