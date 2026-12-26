package com.example.expensetracker.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.Expense
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Runs the real Room database against Robolectric's Android runtime as local JVM tests.
 *
 * Covers the DAO queries, repository mapping, ordering, category filtering, in-place updates
 * (including identity/timestamp preservation), deletion and on-disk persistence across closing
 * and reopening the database file.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExpenseDatabaseTest {

    private lateinit var context: Context
    private lateinit var database: ExpenseDatabase
    private lateinit var dao: ExpenseDao
    private lateinit var repository: RoomExpenseRepository
    private lateinit var databaseName: String

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // Robolectric gives every test method its own temporary data directory, so a fixed
        // short name is isolated. Keeping it short also avoids Windows path-length limits.
        databaseName = "expenses-test.db"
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
        dao = database.expenseDao()
        repository = RoomExpenseRepository(dao)
    }

    private fun allExpenses(): List<Expense> = runBlocking {
        repository.observeExpenses(null).first()
    }

    @Test
    fun `a fresh database contains no expenses`() = runBlocking {
        assertTrue(repository.observeExpenses(null).first().isEmpty())
        assertTrue(repository.observeExpenses(Category.FOOD).first().isEmpty())
    }

    @Test
    fun `repository persists every field and assigns a positive id`() = runBlocking {
        val id = repository.addExpense(
            amountMinor = 1250L,
            description = "Lunch with team",
            category = Category.FOOD,
            createdAt = 1_700_000_000_000L,
        )

        assertTrue(id > 0L)
        val loaded = repository.observeExpenses(null).first()
        assertEquals(
            listOf(
                Expense(
                    id = id,
                    amountMinor = 1250L,
                    description = "Lunch with team",
                    category = Category.FOOD,
                    createdAt = 1_700_000_000_000L,
                ),
            ),
            loaded,
        )
    }

    @Test
    fun `all categories and boundary values round-trip without loss`() = runBlocking {
        val maxDescription = "d".repeat(100)
        val foodId = repository.addExpense(
            amountMinor = 99_999_999_999L,
            description = maxDescription,
            category = Category.FOOD,
            createdAt = 1_000L,
        )
        Category.entries.filter { it != Category.FOOD }.forEachIndexed { index, category ->
            repository.addExpense(
                amountMinor = index + 1L,
                description = "${category.name} entry",
                category = category,
                createdAt = 2_000L + index,
            )
        }

        val loaded = allExpenses()

        assertEquals(Category.entries.size, loaded.size)
        assertEquals(Category.entries.toSet(), loaded.map { it.category }.toSet())
        val food = loaded.single { it.id == foodId }
        assertEquals(99_999_999_999L, food.amountMinor)
        assertEquals(maxDescription, food.description)
    }

    @Test
    fun `expenses are ordered newest first with id descending as tie-breaker`() = runBlocking {
        val oldest = repository.addExpense(100L, "Oldest", Category.OTHER, createdAt = 1_000L)
        val tiedFirst = repository.addExpense(200L, "Tie A", Category.OTHER, createdAt = 3_000L)
        val tiedSecond = repository.addExpense(300L, "Tie B", Category.OTHER, createdAt = 3_000L)
        val middle = repository.addExpense(400L, "Middle", Category.OTHER, createdAt = 2_000L)

        val ids = allExpenses().map { it.id }

        assertEquals(listOf(tiedSecond, tiedFirst, middle, oldest), ids)
    }

    @Test
    fun `category filter returns only matching rows in newest-first order`() = runBlocking {
        val foodOld = repository.addExpense(100L, "Old food", Category.FOOD, createdAt = 1_000L)
        val transport = repository.addExpense(200L, "Bus", Category.TRANSPORT, createdAt = 2_000L)
        val foodNew = repository.addExpense(300L, "New food", Category.FOOD, createdAt = 3_000L)
        val bills = repository.addExpense(400L, "Electricity", Category.BILLS, createdAt = 4_000L)

        assertEquals(
            listOf(foodNew, foodOld),
            repository.observeExpenses(Category.FOOD).first().map { it.id },
        )
        assertEquals(
            listOf(transport),
            repository.observeExpenses(Category.TRANSPORT).first().map { it.id },
        )
        assertTrue(repository.observeExpenses(Category.HEALTH).first().isEmpty())
        assertEquals(
            listOf(bills, foodNew, transport, foodOld),
            allExpenses().map { it.id },
        )
    }

    @Test
    fun `observed expenses update after insert and delete`() = runBlocking {
        assertEquals(emptyList<Expense>(), repository.observeExpenses(null).first())

        val id = repository.addExpense(525L, "Coffee", Category.FOOD, createdAt = 5_000L)
        assertEquals(
            listOf("Coffee"),
            repository.observeExpenses(null).first().map { it.description },
        )

        repository.deleteExpense(id)
        assertEquals(emptyList<Expense>(), repository.observeExpenses(null).first())
    }

    @Test
    fun `deleting removes only the targeted row and unknown ids are a no-op`() = runBlocking {
        val keep = repository.addExpense(100L, "Keep", Category.SHOPPING, createdAt = 1_000L)
        val remove = repository.addExpense(200L, "Remove", Category.SHOPPING, createdAt = 2_000L)

        repository.deleteExpense(remove)
        assertEquals(listOf(keep), allExpenses().map { it.id })

        repository.deleteExpense(9_999L)
        assertEquals(0, dao.deleteById(9_999L))
        assertEquals(listOf(keep), allExpenses().map { it.id })
    }

    @Test
    fun `a new expense gets a larger id than earlier rows`() = runBlocking {
        val first = repository.addExpense(100L, "First", Category.OTHER, createdAt = 1_000L)
        val second = repository.addExpense(100L, "Second", Category.OTHER, createdAt = 2_000L)
        val third = repository.addExpense(100L, "Third", Category.OTHER, createdAt = 3_000L)

        assertNotEquals(first, second)
        assertTrue(first < second && second < third)
    }

    @Test
    fun `data survives closing and reopening the database`() = runBlocking {
        val lunch = repository.addExpense(1250L, "Lunch", Category.FOOD, createdAt = 1_000L)
        val bus = repository.addExpense(250L, "Bus", Category.TRANSPORT, createdAt = 2_000L)
        val groceries = repository.addExpense(4599L, "Groceries", Category.FOOD, createdAt = 3_000L)
        assertEquals(3, allExpenses().size)

        // Simulate an app process restart: close the connection and open the same file again.
        database.close()
        openDatabase()

        val restored = allExpenses()
        assertEquals(listOf(groceries, bus, lunch), restored.map { it.id })
        assertEquals(listOf(4599L, 250L, 1250L), restored.map { it.amountMinor })
        assertEquals(
            listOf("Groceries", "Bus", "Lunch"),
            restored.map { it.description },
        )
        assertEquals(
            listOf(groceries, lunch),
            repository.observeExpenses(Category.FOOD).first().map { it.id },
        )

        // Deletions performed after reopening must also persist.
        repository.deleteExpense(bus)
        database.close()
        openDatabase()
        assertEquals(listOf(groceries, lunch), allExpenses().map { it.id })
    }

    @Test
    fun `updating an expense changes only its editable fields and preserves id and creation time`() = runBlocking {
        val lunch = repository.addExpense(1250L, "Lunch", Category.FOOD, createdAt = 1_000L)
        val bus = repository.addExpense(250L, "Bus", Category.TRANSPORT, createdAt = 2_000L)
        val groceries = repository.addExpense(4599L, "Groceries", Category.FOOD, createdAt = 3_000L)

        val updated = repository.updateExpense(
            id = lunch,
            amountMinor = 1899L,
            description = "Team dinner",
            category = Category.ENTERTAINMENT,
        )

        assertTrue(updated)
        assertEquals(
            listOf(groceries, bus, lunch),
            allExpenses().map { it.id },
        )
        val editedLunch = repository.getExpense(lunch)
        assertEquals(
            Expense(
                id = lunch,
                amountMinor = 1899L,
                description = "Team dinner",
                category = Category.ENTERTAINMENT,
                createdAt = 1_000L,
            ),
            editedLunch,
        )
        assertEquals(4599L, repository.getExpense(groceries)?.amountMinor)
        assertEquals(250L, repository.getExpense(bus)?.amountMinor)
        assertEquals(3, allExpenses().size)
    }

    @Test
    fun `an edited category moves the row between filtered lists with its new values`() = runBlocking {
        val lunch = repository.addExpense(1250L, "Lunch", Category.FOOD, createdAt = 1_000L)
        val groceries = repository.addExpense(4599L, "Groceries", Category.FOOD, createdAt = 2_000L)

        assertTrue(repository.updateExpense(lunch, 1500L, "Cinema", Category.ENTERTAINMENT))

        assertEquals(
            listOf(groceries),
            repository.observeExpenses(Category.FOOD).first().map { it.id },
        )
        val entertainment = repository.observeExpenses(Category.ENTERTAINMENT).first()
        assertEquals(listOf(lunch), entertainment.map { it.id })
        assertEquals(1500L, entertainment.single().amountMinor)
        assertEquals("Cinema", entertainment.single().description)
        assertEquals(1_000L, entertainment.single().createdAt)
        assertEquals(2, allExpenses().size)
    }

    @Test
    fun `updating an unknown expense reports false and changes nothing`() = runBlocking {
        val lunch = repository.addExpense(1250L, "Lunch", Category.FOOD, createdAt = 1_000L)

        assertFalse(repository.updateExpense(9_999L, 500L, "Ghost", Category.OTHER))
        assertEquals(0, dao.updateFields(9_999L, 500L, "Ghost", Category.OTHER))
        assertNull(repository.getExpense(9_999L))
        assertEquals(
            listOf(Expense(lunch, 1250L, "Lunch", Category.FOOD, 1_000L)),
            allExpenses(),
        )
    }

    @Test
    fun `observed expenses reflect updated values`() = runBlocking {
        val id = repository.addExpense(1250L, "Lunch", Category.FOOD, createdAt = 1_000L)
        assertEquals(1250L, repository.observeExpenses(null).first().single().amountMinor)

        assertTrue(repository.updateExpense(id, 1450L, "Lunch for two", Category.FOOD))

        val updated = repository.observeExpenses(null).first().single()
        assertEquals(
            Expense(id, 1450L, "Lunch for two", Category.FOOD, 1_000L),
            updated,
        )
        assertEquals(listOf(updated), repository.observeExpenses(Category.FOOD).first())
    }

    @Test
    fun `updates accept the maximum amount and description length without loss`() = runBlocking {
        val id = repository.addExpense(1L, "Tiny", Category.OTHER, createdAt = 1_000L)
        val maxDescription = "e".repeat(100)

        assertTrue(
            repository.updateExpense(
                id,
                amountMinor = 99_999_999_999L,
                description = maxDescription,
                category = Category.SHOPPING,
            ),
        )

        val stored = allExpenses().single()
        assertEquals(id, stored.id)
        assertEquals(99_999_999_999L, stored.amountMinor)
        assertEquals(maxDescription, stored.description)
        assertEquals(Category.SHOPPING, stored.category)
        assertEquals(1_000L, stored.createdAt)
    }

    @Test
    fun `updates survive closing and reopening the database`() = runBlocking {
        val lunch = repository.addExpense(1250L, "Lunch", Category.FOOD, createdAt = 1_000L)
        val bus = repository.addExpense(250L, "Bus", Category.TRANSPORT, createdAt = 2_000L)
        assertTrue(repository.updateExpense(lunch, 1800L, "Dinner", Category.ENTERTAINMENT))

        database.close()
        openDatabase()

        assertEquals(listOf(bus, lunch), allExpenses().map { it.id })
        assertEquals(
            Expense(lunch, 1800L, "Dinner", Category.ENTERTAINMENT, 1_000L),
            repository.getExpense(lunch),
        )
        assertTrue(repository.observeExpenses(Category.FOOD).first().isEmpty())
        assertEquals(
            listOf(lunch),
            repository.observeExpenses(Category.ENTERTAINMENT).first().map { it.id },
        )
        assertEquals(250L, repository.getExpense(bus)?.amountMinor)
    }
}
