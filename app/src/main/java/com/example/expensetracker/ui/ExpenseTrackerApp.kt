package com.example.expensetracker.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.expensetracker.di.AppContainer
import com.example.expensetracker.ui.add.AddExpenseRoute
import com.example.expensetracker.ui.home.HomeRoute

object Routes {
    const val HOME = "home"
    const val ADD_EXPENSE = "add_expense"
}

@Composable
fun ExpenseTrackerApp(
    container: AppContainer,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
    ) {
        composable(Routes.HOME) {
            HomeRoute(
                container = container,
                onAddExpense = {
                    navController.navigate(Routes.ADD_EXPENSE) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Routes.ADD_EXPENSE) {
            AddExpenseRoute(
                container = container,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
    }
}
