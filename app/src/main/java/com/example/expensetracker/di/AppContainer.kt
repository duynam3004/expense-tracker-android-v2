package com.example.expensetracker.di

import android.content.Context
import com.example.expensetracker.data.DataStoreUserPreferencesRepository
import com.example.expensetracker.data.ExpenseDatabase
import com.example.expensetracker.data.ExpenseRepository
import com.example.expensetracker.data.RoomExpenseRepository
import com.example.expensetracker.data.UserPreferencesRepository

/**
 * Small manual dependency-injection container.
 *
 * Keeping construction here (instead of adding a DI framework) makes the dependency graph easy
 * to follow and lets instrumentation tests swap in fakes through a test Application.
 */
interface AppContainer {
    val expenseRepository: ExpenseRepository
    val userPreferencesRepository: UserPreferencesRepository
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    private val database: ExpenseDatabase by lazy {
        ExpenseDatabase.create(appContext)
    }

    override val expenseRepository: ExpenseRepository by lazy {
        RoomExpenseRepository(database.expenseDao())
    }

    override val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(appContext)
    }
}
