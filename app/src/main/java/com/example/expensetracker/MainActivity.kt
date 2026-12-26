package com.example.expensetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.expensetracker.ui.ExpenseTrackerApp
import com.example.expensetracker.ui.theme.ExpenseTrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as ExpenseApplication).container
        val quickRoute = intent?.getStringExtra(EXTRA_START_ROUTE)
        setContent {
            ExpenseTrackerTheme {
                ExpenseTrackerApp(
                    container = container,
                    initialQuickRoute = quickRoute,
                )
            }
        }
    }

    companion object {
        const val EXTRA_START_ROUTE = "extra_start_route"
    }
}
