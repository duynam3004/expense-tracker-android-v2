package com.example.expensetracker.ui

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.expensetracker.MainActivity
import com.example.expensetracker.TestAppContainer
import com.example.expensetracker.TestExpenseApplication
import com.example.expensetracker.model.Category
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

/**
 * End-to-end Compose tests against the real MainActivity, navigation and ViewModels, using the
 * in-memory container installed by ExpenseTestRunner.
 *
 * Run on a connected device or emulator with:
 *   ./gradlew connectedDebugAndroidTest
 */
class ExpenseTrackerUiTest {

    private val app: TestExpenseApplication
        get() = ApplicationProvider.getApplicationContext()

    private val container: TestAppContainer
        get() = app.testContainer

    private val resetRule = object : ExternalResource() {
        override fun before() {
            container.reset()
        }
    }

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(resetRule).around(composeRule)

    @Before
    fun waitForHome() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("total_amount")).fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodes(hasTestTag("add_expense_screen")).fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun awaitHomeAfterNavigation() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("total_amount")).fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodes(hasTestTag("add_expense_screen")).fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun addExpense(amount: String, description: String, category: Category) {
        composeRule.onNodeWithTag("add_expense_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("amount_field")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("amount_field").performTextInput(amount)
        composeRule.onNodeWithTag("description_field").performTextInput(description)
        composeRule.onNodeWithTag("category_${category.name}").performScrollTo().performClick()
        composeRule.onNodeWithTag("save_expense_button").performScrollTo().performClick()
        awaitHomeAfterNavigation()
    }

    private fun clickFilter(tag: String) {
        composeRule.onNodeWithTag("category_filters").performScrollToNode(hasTestTag(tag))
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun freshInstall_showsEmptyStateAndZeroTotal() {
        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$0.00")
        composeRule.onNodeWithText("No expenses yet").assertIsDisplayed()
        composeRule.onNodeWithText("0 expenses").assertIsDisplayed()
        composeRule.onNodeWithTag("scope_label").assertTextEquals("All categories")
        assertEquals(emptyList<Any>(), container.fakeExpenses.snapshot())
    }

    @Test
    fun addExpense_savesAndShowsItOnHome() {
        addExpense("12.50", "Lunch with team", Category.FOOD)

        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$12.50")
        composeRule.onNodeWithText("1 expense").assertIsDisplayed()
        composeRule.onNodeWithText("Lunch with team").assertIsDisplayed()
        composeRule.onNodeWithTag("expense_item_1").assertIsDisplayed()
        // The category label appears in the filter row and on the expense row. The summary
        // shows the unsigned total, while the expense row shows an outgoing "-$12.50".
        composeRule.onAllNodesWithText("Food & Drink").assertCountEquals(2)
        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$12.50")
        composeRule.onNodeWithText("-\$12.50").assertIsDisplayed()
        assertEquals(1, container.fakeExpenses.snapshot().size)
        assertEquals(1250L, container.fakeExpenses.snapshot().single().amountMinor)
    }

    @Test
    fun addExpense_scrollsNewestExpenseIntoViewInALongList() {
        listOf("Item one", "Item two", "Item three", "Item four", "Item five").forEachIndexed { index, description ->
            addExpense("${index + 1}.00", description, Category.OTHER)
        }

        addExpense("9.99", "Newest item", Category.HEALTH)

        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$24.99")
        composeRule.onNodeWithText("6 expenses").assertIsDisplayed()
        composeRule.onNodeWithTag("expense_item_6").assertIsDisplayed()
        composeRule.onNodeWithText("Newest item").assertIsDisplayed()
        // The new row must be the first item, not merely present off-screen or lower down.
        composeRule.onNodeWithTag("expense_list")
            .onChildren()
            .onFirst()
            .assert(hasTestTag("expense_item_6"))
    }

    @Test
    fun categoryFilter_changesTotalAndVisibleExpenses() {
        addExpense("12.50", "Lunch with team", Category.FOOD)
        addExpense("2.50", "Metro ticket", Category.TRANSPORT)

        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$15.00")
        composeRule.onNodeWithText("2 expenses").assertIsDisplayed()

        clickFilter("filter_FOOD")
        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$12.50")
        composeRule.onNodeWithTag("scope_label").assertTextEquals("Food & Drink only")
        composeRule.onNodeWithText("1 expense").assertIsDisplayed()
        composeRule.onNodeWithText("Lunch with team").assertIsDisplayed()
        composeRule.onNodeWithText("Metro ticket").assertDoesNotExist()

        clickFilter("filter_TRANSPORT")
        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$2.50")
        composeRule.onNodeWithTag("scope_label").assertTextEquals("Transport only")
        composeRule.onNodeWithText("Metro ticket").assertIsDisplayed()
        composeRule.onNodeWithText("Lunch with team").assertDoesNotExist()

        clickFilter("filter_ALL")
        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$15.00")
        composeRule.onNodeWithTag("scope_label").assertTextEquals("All categories")
        composeRule.onNodeWithText("Lunch with team").assertIsDisplayed()
        composeRule.onNodeWithText("Metro ticket").assertIsDisplayed()
    }

    @Test
    fun emptyFilter_showsCategorySpecificEmptyStateAndZeroSubtotal() {
        addExpense("12.50", "Lunch with team", Category.FOOD)

        clickFilter("filter_HEALTH")

        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$0.00")
        composeRule.onNodeWithText("No Health expenses yet").assertIsDisplayed()
        composeRule.onNodeWithText("0 expenses").assertIsDisplayed()
    }

    @Test
    fun addExpenseForm_validatesEmptyAndMalformedInputBeforeSaving() {
        composeRule.onNodeWithTag("add_expense_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasTestTag("amount_field")).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("save_expense_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("amount_error", useUnmergedTree = true).assertTextEquals("Enter an amount")
        composeRule.onNodeWithTag("description_error", useUnmergedTree = true)
            .assertTextEquals("Enter a description")
        composeRule.onNodeWithTag("category_error").assertTextEquals("Choose a category")
        assertEquals(0, container.fakeExpenses.snapshot().size)

        composeRule.onNodeWithTag("amount_field").performScrollTo().performTextInput("12.345")
        composeRule.onNodeWithTag("description_field").performScrollTo().performTextInput("Coffee")
        composeRule.onNodeWithTag("category_FOOD").performScrollTo().performClick()
        composeRule.onNodeWithTag("save_expense_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("amount_error", useUnmergedTree = true)
            .assertTextEquals("Use no more than 2 decimal places")
        composeRule.onNodeWithTag("add_expense_screen").assertIsDisplayed()
        assertEquals(0, container.fakeExpenses.snapshot().size)

        composeRule.onNodeWithTag("amount_field").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("amount_field").performTextInput("3.25")
        composeRule.onNodeWithTag("save_expense_button").performScrollTo().performClick()
        awaitHomeAfterNavigation()
        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$3.25")
        composeRule.onNodeWithText("Coffee").assertIsDisplayed()
    }

    @Test
    fun deleteExpense_requiresConfirmationAndUpdatesTotal() {
        addExpense("12.50", "Lunch with team", Category.FOOD)

        composeRule.onNodeWithTag("delete_expense_1").performClick()
        composeRule.onNodeWithText("Delete expense?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Delete expense?").assertDoesNotExist()
        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$12.50")

        composeRule.onNodeWithTag("delete_expense_1").performClick()
        composeRule.onNodeWithText("Delete expense?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No expenses yet").assertIsDisplayed()
        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$0.00")
        composeRule.onNodeWithTag("expense_item_1").assertDoesNotExist()
        assertEquals(0, container.fakeExpenses.snapshot().size)
    }

    @Test
    fun currencyPicker_reformatsWithoutConvertingOrClosingDialog() {
        addExpense("12.50", "Lunch with team", Category.FOOD)

        composeRule.onNodeWithTag("currency_button").performClick()
        composeRule.onNodeWithText("Display currency").assertIsDisplayed()
        composeRule.onNodeWithText(
            "This only changes the symbol and number formatting. Past expenses are not converted.",
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("currency_EUR").performClick()
        composeRule.waitForIdle()

        // Selection applies immediately while the dialog stays open.
        composeRule.onNodeWithText("Display currency").assertIsDisplayed()
        composeRule.onNodeWithTag("total_amount").assertTextContains("12,50", substring = true)
        composeRule.onNodeWithTag("total_amount").assertTextContains("€", substring = true)
        assertEquals(1250L, container.fakeExpenses.snapshot().single().amountMinor)

        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Display currency").assertDoesNotExist()
        composeRule.onNodeWithTag("currency_button").assertTextContains("EUR", substring = true)
        composeRule.onNodeWithTag("total_amount").assertTextContains("12,50", substring = true)
        composeRule.onNodeWithTag("total_amount").assertTextContains("€", substring = true)
    }

    @Test
    fun activityRecreation_keepsSavedExpenses() {
        addExpense("9.99", "Streaming plan", Category.ENTERTAINMENT)
        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$9.99")

        composeRule.activityRule.scenario.recreate()
        awaitHomeAfterNavigation()

        composeRule.onNodeWithTag("total_amount").assertTextEquals("\$9.99")
        composeRule.onNodeWithText("Streaming plan").assertIsDisplayed()
        composeRule.onNodeWithText("1 expense").assertIsDisplayed()
    }
}
