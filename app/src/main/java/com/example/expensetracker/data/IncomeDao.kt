package com.example.expensetracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.expensetracker.model.Income
import com.example.expensetracker.model.IncomeSource
import kotlinx.coroutines.flow.Flow

@Dao
interface IncomeDao {

    @Query(
        """
        SELECT * FROM incomes
        WHERE (:source IS NULL OR source = :source)
          AND (:startMillis IS NULL OR date >= :startMillis)
          AND (:endMillis IS NULL OR date < :endMillis)
        ORDER BY date DESC, createdAt DESC, id DESC
        """,
    )
    fun observeIncomes(
        source: String?,
        startMillis: Long?,
        endMillis: Long?,
    ): Flow<List<Income>>

    @Query("SELECT * FROM incomes WHERE id = :id")
    suspend fun getById(id: Long): Income?

    @Insert
    suspend fun insert(income: Income): Long

    /**
     * Updates only user-editable fields of an existing income record, preserving [Income.id] and
     * [Income.createdAt].
     */
    @Query(
        """
        UPDATE incomes
        SET amountMinor = :amountMinor,
            source = :source,
            description = :description,
            date = :date,
            updatedAt = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun updateFields(
        id: Long,
        amountMinor: Long,
        source: String,
        description: String,
        date: Long,
        updatedAt: Long,
    ): Int

    @Query("DELETE FROM incomes WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT * FROM income_sources ORDER BY isDefault DESC, name COLLATE NOCASE ASC")
    fun observeSources(): Flow<List<IncomeSource>>

    @Query("SELECT * FROM income_sources WHERE id = :id")
    suspend fun getSourceById(id: Long): IncomeSource?

    @Query("SELECT * FROM income_sources WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getSourceByName(name: String): IncomeSource?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSource(source: IncomeSource): Long

    @Query("UPDATE income_sources SET name = :newName WHERE id = :id")
    suspend fun updateSourceName(id: Long, newName: String): Int

    @Query("UPDATE incomes SET source = :newName WHERE source = :oldName")
    suspend fun updateIncomesSource(oldName: String, newName: String): Int

    @Transaction
    suspend fun renameSource(id: Long, oldName: String, newName: String) {
        updateSourceName(id, newName)
        updateIncomesSource(oldName, newName)
    }

    /**
     * Deletes a custom source from `income_sources` without deleting any `incomes` rows.
     */
    @Query("DELETE FROM income_sources WHERE id = :id AND isDefault = 0")
    suspend fun deleteCustomSourceById(id: Long): Int
}
