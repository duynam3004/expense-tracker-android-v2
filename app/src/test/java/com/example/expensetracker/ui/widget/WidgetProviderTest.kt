package com.example.expensetracker.ui.widget

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.expensetracker.R
import com.example.expensetracker.model.DisplayCurrency
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WidgetProviderTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun buildRemoteViews_displaysMonthlyIncomeExpensesAndNegativeNetBalance() {
        val remoteViews = PocketLedgerWidgetProvider.buildRemoteViews(
            context = context,
            monthlyIncomeMinor = 10_000L,
            monthlyExpenseMinor = 15_000L,
            netBalanceMinor = -5_000L,
            currency = DisplayCurrency.USD,
            minWidthDp = 250,
            minHeightDp = 140,
        )

        val host = FrameLayout(context)
        val view = remoteViews.apply(context, host)

        assertEquals("-$50.00", view.findViewById<TextView>(R.id.widget_net_balance).text.toString())
        assertEquals("Income: +$100.00", view.findViewById<TextView>(R.id.widget_monthly_income).text.toString())
        assertEquals("Expenses: -$150.00", view.findViewById<TextView>(R.id.widget_monthly_expenses).text.toString())
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.widget_monthly_row).visibility)
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.widget_presets_row).visibility)
    }

    @Test
    fun buildRemoteViews_hidesSecondaryRowsForCompactSizes() {
        val remoteViews = PocketLedgerWidgetProvider.buildRemoteViews(
            context = context,
            monthlyIncomeMinor = 5_000L,
            monthlyExpenseMinor = 2_000L,
            netBalanceMinor = 3_000L,
            currency = DisplayCurrency.USD,
            minWidthDp = 130,
            minHeightDp = 80,
        )

        val host = FrameLayout(context)
        val view = remoteViews.apply(context, host)

        assertEquals("+$30.00", view.findViewById<TextView>(R.id.widget_net_balance).text.toString())
        assertEquals(View.GONE, view.findViewById<View>(R.id.widget_monthly_row).visibility)
        assertEquals(View.GONE, view.findViewById<View>(R.id.widget_presets_row).visibility)
    }
}
