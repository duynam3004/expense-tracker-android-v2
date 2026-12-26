package com.example.expensetracker.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DefaultIncomeSources
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class IncomeDatabaseTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private var db: ExpenseDatabase? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.cacheDir, "test_income_${System.nanoTime()}.db")
    }

    @After
    fun tearDown() {
        db?.close()
        dbFile.delete()
    }

    @Test
    fun freshDatabase_seedsDefaultSourcesAndPersistsIncomesAcrossReopen() = runBlocking {
        var refreshCount = 0
        db = Room.databaseBuilder(context, ExpenseDatabase::class.java, dbFile.absolutePath)
            .addMigrations(ExpenseDatabase.MIGRATION_1_2)
            .addCallback(ExpenseDatabase.SEED_CALLBACK)
            .allowMainThreadQueries()
            .build()

        val repo = RoomIncomeRepository(db!!.incomeDao(), onDataChanged = { refreshCount++ })
        val sources = repo.observeSources().first()
        assertEquals(DefaultIncomeSources.names.toSet(), sources.map { it.name }.toSet())

        val id = repo.addIncome(12_500L, "Freelance", "Site", 1_000L, nowMillis = 2_000L)
        assertEquals(1, refreshCount)

        repo.addSource("Dividends")
        val custom = repo.observeSources().first().first { it.name == "Dividends" }
        repo.addIncome(3_000L, "Dividends", "Q4", 1_500L, nowMillis = 2_500L)
        assertEquals(2, refreshCount)

        // Deleting a custom source preserves historical income records
        assertEquals(SourceMutationResult.SUCCESS, repo.deleteCustomSource(custom.id))
        db!!.close()

        db = Room.databaseBuilder(context, ExpenseDatabase::class.java, dbFile.absolutePath)
            .addMigrations(ExpenseDatabase.MIGRATION_1_2)
            .addCallback(ExpenseDatabase.SEED_CALLBACK)
            .allowMainThreadQueries()
            .build()
        val reopenedRepo = RoomIncomeRepository(db!!.incomeDao())
        val persisted = reopenedRepo.observeIncomes().first()
        assertEquals(2, persisted.size)
        assertTrue(persisted.any { it.id == id && it.source == "Freelance" })
        assertTrue(persisted.any { it.source == "Dividends" && it.amountMinor == 3_000L })
    }

    @Test
    fun migration1To2_preservesExistingExpensesAndCreatesIncomeTables() = runBlocking {
        // Create a v1 database directly via FrameworkSQLiteOpenHelperFactory
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amountMinor` INTEGER NOT NULL, `description` TEXT NOT NULL, `category` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_expenses_category` ON `expenses` (`category`)",
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_expenses_createdAt` ON `expenses` (`createdAt`)",
                    )
                    db.execSQL(
                        "INSERT INTO `expenses` (`id`, `amountMinor`, `description`, `category`, `createdAt`) VALUES (1, 1250, 'Coffee', 'FOOD', 1000)",
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase.close()

        db = Room.databaseBuilder(context, ExpenseDatabase::class.java, dbFile.absolutePath)
            .addMigrations(ExpenseDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        val expenses = db!!.expenseDao().observeExpenses(null).first()
        assertEquals(1, expenses.size)
        assertEquals(Category.FOOD, expenses.single().category)
        assertEquals(1_250L, expenses.single().amountMinor)

        val sources = db!!.incomeDao().observeSources().first()
        assertEquals(DefaultIncomeSources.names.toSet(), sources.map { it.name }.toSet())
    }
}
