package com.example.expensetracker.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.expensetracker.ExpenseApplication
import com.example.expensetracker.MainActivity
import com.example.expensetracker.R
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.FinancialSummaryCalculator
import com.example.expensetracker.ui.Routes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PocketLedgerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == ACTION_QUICK_PRESET_COFFEE || action == ACTION_QUICK_PRESET_LUNCH) {
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val container = (context.applicationContext as ExpenseApplication).container
                    if (action == ACTION_QUICK_PRESET_COFFEE) {
                        container.expenseRepository.addExpense(
                            amountMinor = 500L,
                            description = "Coffee",
                            category = Category.FOOD,
                        )
                    } else {
                        container.expenseRepository.addExpense(
                            amountMinor = 1_500L,
                            description = "Lunch",
                            category = Category.FOOD,
                        )
                    }
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(context, PocketLedgerWidgetProvider::class.java),
                    )
                    updateWidgets(context, manager, ids)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_QUICK_PRESET_COFFEE = "com.example.expensetracker.ACTION_PRESET_COFFEE"
        const val ACTION_QUICK_PRESET_LUNCH = "com.example.expensetracker.ACTION_PRESET_LUNCH"

        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, PocketLedgerWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val intent = Intent(context, PocketLedgerWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }

        internal suspend fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            if (appWidgetIds.isEmpty()) return
            val app = context.applicationContext as ExpenseApplication
            val container = app.container
            val incomes = container.incomeRepository.observeIncomes().first()
            val expenses = container.expenseRepository.observeExpenses().first()
            val currency = container.userPreferencesRepository.currency.first()

            val overview = FinancialSummaryCalculator.compute(
                incomes = incomes,
                expenses = expenses,
            )
            val month = overview.thisMonth

            appWidgetIds.forEach { widgetId ->
                val options = appWidgetManager.getAppWidgetOptions(widgetId)
                val views = buildRemoteViews(
                    context = context,
                    monthlyIncomeMinor = month.totalIncomeMinor,
                    monthlyExpenseMinor = month.totalExpenseMinor,
                    netBalanceMinor = month.netBalanceMinor,
                    currency = currency,
                    minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250),
                    minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140),
                )
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }

        internal fun buildRemoteViews(
            context: Context,
            monthlyIncomeMinor: Long,
            monthlyExpenseMinor: Long,
            netBalanceMinor: Long,
            currency: DisplayCurrency,
            minWidthDp: Int,
            minHeightDp: Int,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_pocket_ledger)
            views.setTextViewText(R.id.widget_net_balance, currency.formatSigned(netBalanceMinor))
            views.setTextViewText(
                R.id.widget_monthly_income,
                "${context.getString(R.string.widget_income_label)}: ${currency.formatIncome(monthlyIncomeMinor)}",
            )
            views.setTextViewText(
                R.id.widget_monthly_expenses,
                "${context.getString(R.string.widget_expenses_label)}: ${currency.formatExpense(monthlyExpenseMinor)}",
            )

            // Compact layout adaptation for smaller widget sizes
            val showMonthlyRow = minWidthDp >= 180
            val showPresetsRow = minHeightDp >= 125 && minWidthDp >= 180
            views.setViewVisibility(R.id.widget_monthly_row, if (showMonthlyRow) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_presets_row, if (showPresetsRow) View.VISIBLE else View.GONE)

            views.setOnClickPendingIntent(
                R.id.widget_root,
                launchRoutePendingIntent(context, route = null, requestCode = 100),
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_add_income,
                launchRoutePendingIntent(context, route = Routes.ADD_INCOME, requestCode = 101),
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_add_expense,
                launchRoutePendingIntent(context, route = Routes.ADD_EXPENSE, requestCode = 102),
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_preset_coffee,
                presetBroadcastPendingIntent(context, ACTION_QUICK_PRESET_COFFEE, requestCode = 103),
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_preset_lunch,
                presetBroadcastPendingIntent(context, ACTION_QUICK_PRESET_LUNCH, requestCode = 104),
            )
            return views
        }

        private fun launchRoutePendingIntent(
            context: Context,
            route: String?,
            requestCode: Int,
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (route != null) {
                    putExtra(MainActivity.EXTRA_START_ROUTE, route)
                }
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun presetBroadcastPendingIntent(
            context: Context,
            action: String,
            requestCode: Int,
        ): PendingIntent {
            val intent = Intent(context, PocketLedgerWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
