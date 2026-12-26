package com.example.expensetracker

import android.app.Application
import com.example.expensetracker.di.AppContainer
import com.example.expensetracker.di.DefaultAppContainer

open class ExpenseApplication : Application() {
    lateinit var container: AppContainer
        private set

    protected open fun createContainer(): AppContainer = DefaultAppContainer(this)

    override fun onCreate() {
        super.onCreate()
        container = createContainer()
    }
}
