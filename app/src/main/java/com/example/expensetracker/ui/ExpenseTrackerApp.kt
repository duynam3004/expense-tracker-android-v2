package com.example.expensetracker.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.expensetracker.R
import com.example.expensetracker.di.AppContainer
import com.example.expensetracker.ui.earnings.EarningsRoute
import com.example.expensetracker.ui.earnings.IncomeFormRoute
import com.example.expensetracker.ui.form.ExpenseFormRoute
import com.example.expensetracker.ui.home.HomeRoute
import com.example.expensetracker.ui.overview.OverviewRoute

object Routes {
    const val HOME = "home"
    const val EARNINGS = "earnings"
    const val OVERVIEW = "overview"
    const val ADD_EXPENSE = "add_expense"
    const val EDIT_EXPENSE_ARG = "expenseId"
    const val EDIT_EXPENSE = "edit_expense/{$EDIT_EXPENSE_ARG}"
    const val ADD_INCOME = "add_income"
    const val EDIT_INCOME_ARG = "incomeId"
    const val EDIT_INCOME = "edit_income/{$EDIT_INCOME_ARG}"

    fun editExpense(expenseId: Long): String = "edit_expense/$expenseId"
    fun editIncome(incomeId: Long): String = "edit_income/$incomeId"
}

@Composable
fun ExpenseTrackerApp(
    container: AppContainer,
    navController: NavHostController = rememberNavController(),
    initialQuickRoute: String? = null,
) {
    LaunchedEffect(initialQuickRoute) {
        if (initialQuickRoute == Routes.ADD_INCOME || initialQuickRoute == Routes.ADD_EXPENSE) {
            navController.navigate(initialQuickRoute) {
                launchSingleTop = true
            }
        }
    }

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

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
                bottomBar = {
                    PrimaryBottomBar(
                        currentRoute = Routes.HOME,
                        onNavigate = navigateTopLevel,
                    )
                },
            )
        }
        composable(Routes.EARNINGS) {
            EarningsRoute(
                container = container,
                onAddIncome = {
                    navController.navigate(Routes.ADD_INCOME) {
                        launchSingleTop = true
                    }
                },
                onEditIncome = { incomeId ->
                    navController.navigate(Routes.editIncome(incomeId)) {
                        launchSingleTop = true
                    }
                },
                bottomBar = {
                    PrimaryBottomBar(
                        currentRoute = Routes.EARNINGS,
                        onNavigate = navigateTopLevel,
                    )
                },
            )
        }
        composable(Routes.OVERVIEW) {
            OverviewRoute(
                container = container,
                bottomBar = {
                    PrimaryBottomBar(
                        currentRoute = Routes.OVERVIEW,
                        onNavigate = navigateTopLevel,
                    )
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
        composable(Routes.ADD_INCOME) {
            IncomeFormRoute(
                container = container,
                incomeId = null,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.EDIT_INCOME,
            arguments = listOf(
                navArgument(Routes.EDIT_INCOME_ARG) { type = NavType.LongType },
            ),
        ) { entry ->
            val incomeId = requireNotNull(entry.arguments?.getLong(Routes.EDIT_INCOME_ARG))
            IncomeFormRoute(
                container = container,
                incomeId = incomeId,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
    }
}

@Composable
private fun PrimaryBottomBar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
) {
    NavigationBar {
        NavigationBarItem(
            selected = currentRoute == Routes.HOME,
            onClick = { onNavigate(Routes.HOME) },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_shopping),
                    contentDescription = null,
                )
            },
            label = { Text(stringResource(R.string.nav_expenses)) },
            modifier = Modifier.testTag("nav_expenses"),
        )
        NavigationBarItem(
            selected = currentRoute == Routes.EARNINGS,
            onClick = { onNavigate(Routes.EARNINGS) },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_wallet),
                    contentDescription = null,
                )
            },
            label = { Text(stringResource(R.string.nav_earnings)) },
            modifier = Modifier.testTag("nav_earnings"),
        )
        NavigationBarItem(
            selected = currentRoute == Routes.OVERVIEW,
            onClick = { onNavigate(Routes.OVERVIEW) },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_bills),
                    contentDescription = null,
                )
            },
            label = { Text(stringResource(R.string.nav_overview)) },
            modifier = Modifier.testTag("nav_overview"),
        )
    }
}
