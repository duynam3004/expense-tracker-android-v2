package com.example.expensetracker.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.Expense
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun editsPersistAcrossDatabaseReopenAndPreserveIdentityOnDevice() = runBlocking {
        val lunchId = repository.addExpense(1250L, "Lunch", Category.FOOD, createdAt = 1_000L)
        val busId = repository.addExpense(250L, "Bus", Category.TRANSPORT, createdAt = 2_000L)
        val groceriesId = repository.addExpense(4599L, "Groceries", Category.FOOD, createdAt = 3_000L)

        assertTrue(repository.updateExpense(lunchId, 1899L, "Team dinner", Category.ENTERTAINMENT))
        assertFalse(repository.updateExpense(9_999L, 500L, "Ghost", Category.OTHER))

        database.close()
        openDatabase()

        val all = repository.observeExpenses(null).first()
        assertEquals(listOf(groceriesId, busId, lunchId), all.map { it.id })
        assertEquals(
            Expense(lunchId, 1899L, "Team dinner", Category.ENTERTAINMENT, 1_000L),
            all.single { it.id == lunchId },
        )
        assertEquals(
            Expense(busId, 250L, "Bus", Category.TRANSPORT, 2_000L),
            repository.getExpense(busId),
        )
        assertEquals(null, repository.getExpense(9_999L))
        assertEquals(
            listOf(groceriesId),
            repository.observeExpenses(Category.FOOD).first().map { it.id },
        )
        assertEquals(
            listOf(lunchId),
            repository.observeExpenses(Category.ENTERTAINMENT).first().map { it.id },
        )
    }
}
