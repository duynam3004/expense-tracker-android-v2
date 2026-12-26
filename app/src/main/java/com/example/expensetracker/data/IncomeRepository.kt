package com.example.expensetracker.data

import com.example.expensetracker.model.Income
import com.example.expensetracker.model.IncomeSource
import kotlinx.coroutines.flow.Flow

enum class SourceMutationResult {
    SUCCESS,
    BLANK_NAME,
    DUPLICATE_NAME,
    NOT_FOUND,
    PROTECTED_DEFAULT,
}

interface IncomeRepository {
    fun observeIncomes(
        source: String? = null,
        startMillis: Long? = null,
        endMillis: Long? = null,
    ): Flow<List<Income>>

    suspend fun getIncome(id: Long): Income?

    suspend fun addIncome(
        amountMinor: Long,
        source: String,
        description: String,
        date: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long

    suspend fun updateIncome(
        id: Long,
        amountMinor: Long,
        source: String,
        description: String,
        date: Long,
        updatedAt: Long = System.currentTimeMillis(),
    ): Boolean

    suspend fun deleteIncome(id: Long)

    fun observeSources(): Flow<List<IncomeSource>>

    suspend fun addSource(
        name: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): SourceMutationResult

    suspend fun renameSource(id: Long, newName: String): SourceMutationResult

    suspend fun deleteCustomSource(id: Long): SourceMutationResult
}

class RoomIncomeRepository(
    private val dao: IncomeDao,
    private val onDataChanged: () -> Unit = {},
) : IncomeRepository {

    override fun observeIncomes(
        source: String?,
        startMillis: Long?,
        endMillis: Long?,
    ): Flow<List<Income>> = dao.observeIncomes(source, startMillis, endMillis)

    override suspend fun getIncome(id: Long): Income? = dao.getById(id)

    override suspend fun addIncome(
        amountMinor: Long,
        source: String,
        description: String,
        date: Long,
        nowMillis: Long,
    ): Long {
        val id = dao.insert(
            Income(
                amountMinor = amountMinor,
                source = source.trim(),
                description = description.trim(),
                date = date,
                createdAt = nowMillis,
                updatedAt = nowMillis,
            ),
        )
        onDataChanged()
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
        val updated = dao.updateFields(
            id = id,
            amountMinor = amountMinor,
            source = source.trim(),
            description = description.trim(),
            date = date,
            updatedAt = updatedAt,
        ) > 0
        if (updated) {
            onDataChanged()
        }
        return updated
    }

    override suspend fun deleteIncome(id: Long) {
        if (dao.deleteById(id) > 0) {
            onDataChanged()
        }
    }

    override fun observeSources(): Flow<List<IncomeSource>> = dao.observeSources()

    override suspend fun addSource(name: String, nowMillis: Long): SourceMutationResult {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return SourceMutationResult.BLANK_NAME
        if (dao.getSourceByName(trimmed) != null) return SourceMutationResult.DUPLICATE_NAME
        dao.insertSource(
            IncomeSource(
                name = trimmed,
                isDefault = false,
                createdAt = nowMillis,
            ),
        )
        return SourceMutationResult.SUCCESS
    }

    override suspend fun renameSource(id: Long, newName: String): SourceMutationResult {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return SourceMutationResult.BLANK_NAME
        val existing = dao.getSourceById(id) ?: return SourceMutationResult.NOT_FOUND
        val conflict = dao.getSourceByName(trimmed)
        if (conflict != null && conflict.id != id) {
            return SourceMutationResult.DUPLICATE_NAME
        }
        dao.renameSource(id = id, oldName = existing.name, newName = trimmed)
        return SourceMutationResult.SUCCESS
    }

    override suspend fun deleteCustomSource(id: Long): SourceMutationResult {
        val existing = dao.getSourceById(id) ?: return SourceMutationResult.NOT_FOUND
        if (existing.isDefault) return SourceMutationResult.PROTECTED_DEFAULT
        val deleted = dao.deleteCustomSourceById(id)
        return if (deleted > 0) SourceMutationResult.SUCCESS else SourceMutationResult.NOT_FOUND
    }
}
