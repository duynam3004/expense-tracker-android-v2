package com.example.expensetracker.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.expensetracker.di.AppContainer
import com.example.expensetracker.ui.form.ExpenseFormRoute
import com.example.expensetracker.ui.home.HomeRoute

object Routes {
    const val HOME = "home"
    const val ADD_EXPENSE = "add_expense"
    const val EDIT_EXPENSE_ARG = "expenseId"
    const val EDIT_EXPENSE = "edit_expense/{$EDIT_EXPENSE_ARG}"

    fun editExpense(expenseId: Long): String = "edit_expense/$expenseId"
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
                onEditExpense = { expenseId ->
                    navController.navigate(Routes.editExpense(expenseId)) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Routes.ADD_EXPENSE) {
            ExpenseFormRoute(
                container = container,
                expenseId = null,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.EDIT_EXPENSE,
            arguments = listOf(
                navArgument(Routes.EDIT_EXPENSE_ARG) { type = NavType.LongType },
            ),
        ) { entry ->
            val expenseId = requireNotNull(entry.arguments?.getLong(Routes.EDIT_EXPENSE_ARG))
            ExpenseFormRoute(
                container = container,
                expenseId = expenseId,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
    }
}
