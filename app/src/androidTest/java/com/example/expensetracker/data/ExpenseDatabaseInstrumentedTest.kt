package com.example.expensetracker.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.expensetracker.model.Category
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs the real Room database on a physical device or emulator, including closing and reopening
 * the database file to prove that expenses persist outside the process's memory.
 */
@RunWith(AndroidJUnit4::class)
class ExpenseDatabaseInstrumentedTest {

    private lateinit var context: Context
    private lateinit var database: ExpenseDatabase
    private lateinit var repository: RoomExpenseRepository

    private val databaseName = "instrumented-persistence-test.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(databaseName)
        openDatabase()
    }

    @After
    fun tearDown() {
        if (::database.isInitialized && database.isOpen) {
            database.close()
        }
        if (::context.isInitialized) {
            context.deleteDatabase(databaseName)
        }
    }

    private fun openDatabase() {
        database = Room.databaseBuilder(context, ExpenseDatabase::class.java, databaseName)
            .allowMainThreadQueries()
            .build()
        repository = RoomExpenseRepository(database.expenseDao())
    }

    @Test
    fun expensesPersistAcrossDatabaseReopenOnDevice() = runBlocking {
        assertEquals(emptyList<Any>(), repository.observeExpenses(null).first())

        val lunchId = repository.addExpense(1250L, "Lunch", Category.FOOD, createdAt = 1_000L)
        val busId = repository.addExpense(250L, "Bus", Category.TRANSPORT, createdAt = 2_000L)
        val groceriesId = repository.addExpense(4599L, "Groceries", Category.FOOD, createdAt = 3_000L)

        database.close()
        openDatabase()

        val all = repository.observeExpenses(null).first()
        assertEquals(listOf(groceriesId, busId, lunchId), all.map { it.id })
        assertEquals(listOf(4599L, 250L, 1250L), all.map { it.amountMinor })
        assertEquals(
            listOf(groceriesId, lunchId),
            repository.observeExpenses(Category.FOOD).first().map { it.id },
        )

        repository.deleteExpense(busId)
        database.close()
        openDatabase()

        assertEquals(
            listOf(groceriesId, lunchId),
            repository.observeExpenses(null).first().map { it.id },
        )
    }
}
