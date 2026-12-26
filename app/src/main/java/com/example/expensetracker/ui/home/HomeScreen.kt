package com.example.expensetracker.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.expensetracker.R
import com.example.expensetracker.di.AppContainer
import com.example.expensetracker.model.Category
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.Expense
import com.example.expensetracker.ui.components.CategoryBadge
import com.example.expensetracker.ui.components.accentColor
import com.example.expensetracker.ui.components.iconRes
import com.example.expensetracker.ui.components.labelRes
import com.example.expensetracker.util.ExpenseDateFormatter
import kotlin.math.roundToInt

@Composable
fun HomeRoute(
    container: AppContainer,
    onAddExpense: () -> Unit,
    onEditExpense: (Long) -> Unit,
    bottomBar: @Composable () -> Unit = {},
) {
    val factory = remember(container) {
        HomeViewModel.factory(
            repository = container.expenseRepository,
            preferences = container.userPreferencesRepository,
        )
    }
    val viewModel: HomeViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val deleteError = stringResource(R.string.delete_error)
    val currencyError = stringResource(R.string.currency_update_failed)

    LaunchedEffect(viewModel, deleteError, currencyError) {
        viewModel.messages.collect { message ->
            val text = when (message) {
                HomeMessage.DELETE_FAILED -> deleteError
                HomeMessage.CURRENCY_UPDATE_FAILED -> currencyError
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    HomeScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onAddExpense = onAddExpense,
        onEditExpense = onEditExpense,
        onCategorySelected = viewModel::selectCategory,
        onCurrencySelected = viewModel::setCurrency,
        onDeleteRequested = viewModel::requestDelete,
        onDeleteDismissed = viewModel::dismissDelete,
        onDeleteConfirmed = viewModel::confirmDelete,
        bottomBar = bottomBar,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    snackbarHostState: SnackbarHostState,
    onAddExpense: () -> Unit,
    onEditExpense: (Long) -> Unit,
    onCategorySelected: (Category?) -> Unit,
    onCurrencySelected: (DisplayCurrency) -> Unit,
    onDeleteRequested: (Expense) -> Unit,
    onDeleteDismissed: () -> Unit,
    onDeleteConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
) {
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }
    var titleTapCount by remember { mutableStateOf(0) }
    var showEasterEgg by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = bottomBar,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.home_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            titleTapCount += 1
                            if (titleTapCount >= 7) {
                                titleTapCount = 0
                                showEasterEgg = true
                            }
                        },
                    )
                },
                actions = {
                    TextButton(
                        onClick = { showCurrencyPicker = true },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("currency_button"),
                    ) {
                        Text(
                            text = "${state.currency.code} ${state.currency.symbol}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddExpense,
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                },
                text = { Text(stringResource(R.string.add_expense)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_expense_fab"),
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            SummaryCard(
                state = state,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp),
            )

            if (state.selectedCategory == null && !state.isLoading && state.totalMinor > 0 && state.expenses.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                SpendingBreakdownCard(
                    expenses = state.expenses,
                    totalMinor = state.totalMinor,
                    onCategoryClick = onCategorySelected,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(12.dp))
            } else {
                Spacer(Modifier.height(16.dp))
            }

            CategoryFilterRow(
                selectedCategory = state.selectedCategory,
                onCategorySelected = onCategorySelected,
            )

            Spacer(Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when {
                    state.isLoading -> {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .testTag("loading_indicator"),
                        )
                    }

                    state.hasLoadError -> {
                        EmptyState(
                            title = stringResource(R.string.load_error_title),
                            body = stringResource(R.string.load_error_body),
                        )
                    }

                    state.expenses.isEmpty() -> {
                        val category = state.selectedCategory
                        if (category == null) {
                            EmptyState(
                                title = stringResource(R.string.empty_title),
                                body = stringResource(R.string.empty_body),
                            )
                        } else {
                            val categoryLabel = stringResource(category.labelRes())
                            EmptyState(
                                title = stringResource(R.string.empty_filtered_title, categoryLabel),
                                body = stringResource(R.string.empty_filtered_body),
                            )
                        }
                    }

                    else -> {
                        ExpenseList(
                            expenses = state.expenses,
                            currency = state.currency,
                            onEditExpense = onEditExpense,
                            onDeleteRequested = onDeleteRequested,
                        )
                    }
                }
            }
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            currentCurrency = state.currency,
            onCurrencySelected = onCurrencySelected,
            onDismiss = { showCurrencyPicker = false },
        )
    }

    state.pendingDelete?.let { expense ->
        DeleteExpenseDialog(
            expense = expense,
            currency = state.currency,
            onConfirm = onDeleteConfirmed,
            onDismiss = onDeleteDismissed,
        )
    }

    if (showEasterEgg) {
        LedgerVaultEasterEggDialog(
            expenseCount = state.expenses.size,
            totalFormatted = state.currency.format(state.totalMinor),
            onDismiss = { showEasterEgg = false },
        )
    }
}

@Composable
private fun LedgerVaultEasterEggDialog(
    expenseCount: Int,
    totalFormatted: String,
    onDismiss: () -> Unit,
) {
    val fortunes = remember {
        listOf(
            "A penny tracked offline is a penny that stays yours.",
            "Zero trackers, zero ads, 100% local SQLite serenity.",
            "Future you already thanks present you for logging that receipt.",
            "Net balance is temporary; clean data hygiene is forever.",
        )
    }
    var fortuneIndex by remember { mutableStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.easter_egg_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.easter_egg_subtitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Visible entries: $expenseCount • Total: $totalFormatted",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "“${fortunes[fortuneIndex]}”",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        },
        dismissButton = {
            TextButton(onClick = { fortuneIndex = (fortuneIndex + 1) % fortunes.size }) {
                Text(stringResource(R.string.easter_egg_next_fortune))
            }
        },
    )
}

@Composable
private fun SummaryCard(
    state: HomeUiState,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val category = state.selectedCategory
    val scopeText = if (category == null) {
        stringResource(R.string.scope_all)
    } else {
        stringResource(R.string.scope_category, stringResource(category.labelRes()))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("summary_card"),
        shape = RoundedCornerShape(28.dp),
        color = colors.primary,
        contentColor = colors.onPrimary,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Icon(
                painter = painterResource(R.drawable.ic_wallet),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 24.dp, y = (-18).dp)
                    .size(132.dp)
                    .alpha(0.13f),
            )

            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = stringResource(R.string.total_spent_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onPrimary.copy(alpha = 0.82f),
                    letterSpacing = 1.4.sp,
                )

                Spacer(Modifier.height(8.dp))

                if (state.isLoading) {
                    Text(
                        text = "…",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onPrimary,
                    )
                } else {
                    Text(
                        text = state.currency.format(state.totalMinor),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("total_amount"),
                    )
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.onPrimary.copy(alpha = 0.16f),
                        contentColor = colors.onPrimary,
                    ) {
                        Text(
                            text = scopeText,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("scope_label"),
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    if (!state.isLoading) {
                        val count = state.expenses.size
                        Text(
                            text = stringResource(
                                if (count == 1) R.string.expense_count_one else R.string.expense_count_other,
                                count,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onPrimary.copy(alpha = 0.92f),
                            modifier = Modifier.testTag("transaction_count"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpendingBreakdownCard(
    expenses: List<Expense>,
    totalMinor: Long,
    onCategoryClick: (Category) -> Unit,
    modifier: Modifier = Modifier,
) {
    val slices = remember(expenses, totalMinor) {
        expenses
            .groupBy { it.category }
            .mapValues { (_, items) -> items.sumOf { it.amountMinor } }
            .entries
            .sortedByDescending { it.value }
            .map { (category, amountMinor) ->
                val sharePercent = ((amountMinor.toDouble() / totalMinor.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(1, 100)
                Triple(category, amountMinor, sharePercent)
            }
    }
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("spending_breakdown_card"),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.spending_breakdown_title),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                slices.forEach { (category, amountMinor, _) ->
                    Box(
                        modifier = Modifier
                            .weight(amountMinor.toFloat().coerceAtLeast(1f))
                            .fillMaxHeight()
                            .background(category.accentColor()),
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(slices, key = { it.first.name }) { (category, _, sharePercent) ->
                    Surface(
                        onClick = { onCategoryClick(category) },
                        shape = CircleShape,
                        color = colors.surfaceContainer,
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.testTag("breakdown_${category.name}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(category.accentColor()),
                            )
                            Text(
                                text = stringResource(
                                    R.string.spending_breakdown_share,
                                    stringResource(category.labelRes()),
                                    sharePercent,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    selectedCategory: Category?,
    onCategorySelected: (Category?) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_filters"),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "ALL") {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onCategorySelected(null) },
                label = { Text(stringResource(R.string.filter_all)) },
                colors = filterChipColors(),
                modifier = Modifier.testTag("filter_ALL"),
            )
        }

        items(Category.entries, key = { it.name }) { category ->
            FilterChip(
                selected = selectedCategory == category,
                onClick = { onCategorySelected(category) },
                label = { Text(stringResource(category.labelRes())) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(category.iconRes()),
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                },
                colors = filterChipColors(),
                modifier = Modifier.testTag("filter_${category.name}"),
            )
        }
    }
}

@Composable
private fun filterChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
)

@Composable
private fun ExpenseList(
    expenses: List<Expense>,
    currency: DisplayCurrency,
    onEditExpense: (Long) -> Unit,
    onDeleteRequested: (Expense) -> Unit,
) {
    val listState = rememberLazyListState()
    val newestExpenseId = expenses.firstOrNull()?.id
    // With stable item keys, prepending a newly added expense makes LazyColumn keep the
    // previous first row anchored, which would leave the new row above the viewport. Jump
    // to the top whenever the list's leading item changes (after adding or changing filters).
    LaunchedEffect(newestExpenseId) {
        listState.scrollToItem(0)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("expense_list"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(expenses, key = { it.id }) { expense ->
            ExpenseRow(
                expense = expense,
                currency = currency,
                onEditRequested = { onEditExpense(expense.id) },
                onDeleteRequested = { onDeleteRequested(expense) },
            )
        }
    }
}

@Composable
private fun ExpenseRow(
    expense: Expense,
    currency: DisplayCurrency,
    onEditRequested: () -> Unit,
    onDeleteRequested: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expense_item_${expense.id}"),
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerLowest,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryBadge(
                category = expense.category,
                size = 44.dp,
            )

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(expense.category.labelRes()),
                    style = MaterialTheme.typography.labelMedium,
                    color = expense.category.accentColor(),
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = expense.description,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = ExpenseDateFormatter.format(expense.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = currency.formatExpense(expense.amountMinor),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditRequested,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("edit_expense_${expense.id}"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_edit),
                            contentDescription = stringResource(
                                R.string.edit_expense_cd,
                                expense.description,
                            ),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onDeleteRequested,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("delete_expense_${expense.id}"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = stringResource(
                                R.string.delete_expense_cd,
                                expense.description,
                            ),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 36.dp, end = 36.dp, bottom = 64.dp)
            .testTag("empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_wallet),
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(40.dp),
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DeleteExpenseDialog(
    expense: Expense,
    currency: DisplayCurrency,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_dialog_title)) },
        text = {
            Text(
                stringResource(
                    R.string.delete_dialog_message,
                    expense.description,
                    currency.format(expense.amountMinor),
                ),
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
internal fun CurrencyPickerDialog(
    currentCurrency: DisplayCurrency,
    onCurrencySelected: (DisplayCurrency) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.currency_dialog_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.currency_dialog_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )

                Spacer(Modifier.height(12.dp))

                DisplayCurrency.entries.forEach { option ->
                    val selected = option == currentCurrency
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { onCurrencySelected(option) },
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("currency_${option.code}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurface,
                            )
                            Text(
                                text = stringResource(
                                    R.string.currency_option,
                                    option.code,
                                    option.symbol,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.done))
            }
        },
    )
}
