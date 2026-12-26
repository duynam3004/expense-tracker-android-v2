package com.example.expensetracker.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A single expense. It is both the Room entity and the model consumed by the UI.
 *
 * [amountMinor] is stored in integer hundredths (for example, $12.50 is stored as 1250).
 * [createdAt] is a Unix timestamp in milliseconds, recorded when the user saves the expense.
 */
@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["category"]),
        Index(value = ["createdAt"]),
    ],
)
data class Expense(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val amountMinor: Long,
    val description: String,
    val category: Category,
    val createdAt: Long,
)
