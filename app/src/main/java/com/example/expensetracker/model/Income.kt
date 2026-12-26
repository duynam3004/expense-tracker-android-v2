package com.example.expensetracker.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Single income record stored in Room.
 *
 * Monetary values are stored as integer minor units (e.g. `$12.50` -> `1250`).
 * [source] stores the source name directly so deleting a custom source never deletes or
 * corrupts historical income records.
 */
@Entity(tableName = "incomes")
data class Income(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val amountMinor: Long,
    val source: String,
    val description: String,
    val date: Long,
    val createdAt: Long,
    val updatedAt: Long,
)

/**
 * Editable income source stored in Room.
 *
 * Default sources (`Freelance`, `Allowance`, `Gift`, `Other`) are seeded on database creation
 * and during the v1 -> v2 migration.
 */
@Entity(
    tableName = "income_sources",
    indices = [Index(value = ["name"], unique = true)],
)
data class IncomeSource(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val isDefault: Boolean = false,
    val createdAt: Long,
)

object DefaultIncomeSources {
    val names: List<String> = listOf("Freelance", "Allowance", "Gift", "Other")
}
