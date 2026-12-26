package com.example.expensetracker.ui.earnings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.expensetracker.R
import com.example.expensetracker.di.AppContainer
import com.example.expensetracker.model.DisplayCurrency
import com.example.expensetracker.model.Income
import com.example.expensetracker.model.IncomeSource
import com.example.expensetracker.ui.home.CurrencyPickerDialog
import com.example.expensetracker.util.ExpenseDateFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EarningsRoute(
    container: AppContainer,
    onAddIncome: () -> Unit,
    onEditIncome: (Long) -> Unit,
    bottomBar: @Composable () -> Unit = {},
) {
    val viewModel: EarningsViewModel = viewModel(
        factory = EarningsViewModel.factory(
            incomeRepository = container.incomeRepository,
            preferencesRepository = container.userPreferencesRepository,
        ),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel, resources) {
        viewModel.messages.collect { message ->
            val resId = when (message) {
                EarningsMessage.DELETE_FAILED -> R.string.delete_error
                EarningsMessage.CURRENCY_UPDATE_FAILED -> R.string.currency_update_failed
                EarningsMessage.SOURCE_BLANK -> R.string.source_error_blank
                EarningsMessage.SOURCE_DUPLICATE -> R.string.source_error_duplicate
                EarningsMessage.SOURCE_PROTECTED -> R.string.source_error_protected
                EarningsMessage.SOURCE_ERROR -> R.string.source_error_generic
            }
            snackbarHostState.showSnackbar(resources.getString(resId))
        }
    }

    EarningsScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onAddIncome = onAddIncome,
        onEditIncome = onEditIncome,
        onSourceSelected = viewModel::selectSource,
        onDateFilterSelected = viewModel::selectDateFilter,
        onCurrencySelected = viewModel::selectCurrency,
        onDeleteRequested = viewModel::requestDelete,
        onDeleteConfirmed = viewModel::confirmDelete,
        onDeleteDismissed = viewModel::dismissDelete,
        onAddSource = viewModel::addSource,
        onRenameSource = viewModel::renameSource,
        onDeleteSource = viewModel::deleteCustomSource,
        bottomBar = bottomBar,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EarningsScreen(
    state: EarningsUiState,
    snackbarHostState: SnackbarHostState,
    onAddIncome: () -> Unit,
    onEditIncome: (Long) -> Unit,
    onSourceSelected: (String?) -> Unit,
    onDateFilterSelected: (IncomeDateFilter) -> Unit,
    onCurrencySelected: (DisplayCurrency) -> Unit,
    onDeleteRequested: (Income) -> Unit,
    onDeleteConfirmed: () -> Unit,
    onDeleteDismissed: () -> Unit,
    onAddSource: (String) -> Unit,
    onRenameSource: (IncomeSource, String) -> Unit,
    onDeleteSource: (IncomeSource) -> Unit,
    bottomBar: @Composable () -> Unit = {},
) {
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }
    var showManageSources by rememberSaveable { mutableStateOf(false) }
    var detailIncome by remember { mutableStateOf<Income?>(null) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("earnings_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = bottomBar,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.earnings_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                actions = {
                    TextButton(
                        onClick = { showManageSources = true },
                        modifier = Modifier.testTag("manage_sources_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.manage_sources),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    TextButton(
                        onClick = { showCurrencyPicker = true },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("earnings_currency_button"),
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
                ),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddIncome,
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                },
                text = { Text(stringResource(R.string.add_income)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_income_fab"),
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            EarningsSummaryCard(
                state = state,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp),
            )

            if (state.selectedSource == null && !state.isLoading && state.filteredTotalMinor > 0 && state.incomes.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                IncomeSourceBreakdownCard(
                    incomes = state.incomes,
                    totalMinor = state.filteredTotalMinor,
                    onSourceClick = onSourceSelected,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }

            Spacer(Modifier.height(10.dp))

            DateFilterRow(
                selected = state.selectedDateFilter,
                onSelected = onDateFilterSelected,
            )

            SourceFilterRow(
                sources = state.sources,
                selectedSource = state.selectedSource,
                onSourceSelected = onSourceSelected,
            )

            Spacer(Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when {
                    state.isLoading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }

                    state.incomes.isEmpty() -> {
                        val isFiltered = state.selectedSource != null || state.selectedDateFilter != IncomeDateFilter.ALL_TIME
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    if (isFiltered) R.string.income_empty_filtered_title else R.string.income_empty_title,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    if (isFiltered) R.string.income_empty_filtered_body else R.string.income_empty_body,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("income_list"),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 6.dp,
                                bottom = 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.incomes, key = { it.id }) { income ->
                                IncomeRow(
                                    income = income,
                                    currency = state.currency,
                                    onClick = { detailIncome = income },
                                    onEdit = { onEditIncome(income.id) },
                                    onDelete = { onDeleteRequested(income) },
                                )
                            }
                        }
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

    if (showManageSources) {
        ManageSourcesDialog(
            sources = state.sources,
            onAddSource = onAddSource,
            onRenameSource = onRenameSource,
            onDeleteSource = onDeleteSource,
            onDismiss = { showManageSources = false },
        )
    }

    detailIncome?.let { income ->
        IncomeDetailDialog(
            income = income,
            currency = state.currency,
            onEdit = {
                detailIncome = null
                onEditIncome(income.id)
            },
            onDelete = {
                detailIncome = null
                onDeleteRequested(income)
            },
            onDismiss = { detailIncome = null },
        )
    }

    state.pendingDelete?.let { income ->
        AlertDialog(
            onDismissRequest = onDeleteDismissed,
            title = { Text(stringResource(R.string.delete_income_dialog_title)) },
            text = {
                val label = income.description.ifBlank { income.source }
                Text(
                    stringResource(
                        R.string.delete_dialog_message,
                        label,
                        state.currency.format(income.amountMinor),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onDeleteConfirmed,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = onDeleteDismissed) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun EarningsSummaryCard(
    state: EarningsUiState,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("earnings_summary_card"),
        shape = RoundedCornerShape(24.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.total_earned_month_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                    letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.weight(1f))
                val count = state.incomes.size
                Text(
                    text = stringResource(
                        if (count == 1) R.string.income_count_one else R.string.income_count_other,
                        count,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = state.currency.format(state.monthTotalMinor),
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("earnings_month_total"),
            )

            Spacer(Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.onPrimaryContainer.copy(alpha = 0.12f),
                ) {
                    Text(
                        text = stringResource(
                            R.string.earnings_today_pill,
                            state.currency.format(state.todayTotalMinor),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("earnings_today_total"),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = colors.onPrimaryContainer.copy(alpha = 0.12f),
                ) {
                    Text(
                        text = stringResource(
                            R.string.earnings_all_time_pill,
                            state.currency.format(state.allTimeTotalMinor),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("earnings_all_time_total"),
                    )
                }
            }
        }
    }
}

private val sourcePalette = listOf(
    Color(0xFF0F766E),
    Color(0xFF1D5FA7),
    Color(0xFF7A3FA0),
    Color(0xFFB45309),
    Color(0xFF2E7D32),
    Color(0xFF00796B),
)

private fun sourceAccentColor(source: String): Color =
    sourcePalette[abs(source.lowercase().hashCode()) % sourcePalette.size]

@Composable
private fun IncomeSourceBreakdownCard(
    incomes: List<Income>,
    totalMinor: Long,
    onSourceClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val slices = remember(incomes, totalMinor) {
        incomes
            .groupBy { it.source }
            .mapValues { (_, items) -> items.sumOf { it.amountMinor } }
            .entries
            .sortedByDescending { it.value }
            .map { (source, amountMinor) ->
                val sharePercent = ((amountMinor.toDouble() / totalMinor.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(1, 100)
                Triple(source, amountMinor, sharePercent)
            }
    }
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("income_breakdown_card"),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.source_breakdown_title),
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
                slices.forEach { (source, amountMinor, _) ->
                    Box(
                        modifier = Modifier
                            .weight(amountMinor.toFloat().coerceAtLeast(1f))
                            .fillMaxHeight()
                            .background(sourceAccentColor(source)),
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(slices, key = { it.first }) { (source, _, share) ->
                    Surface(
                        onClick = { onSourceClick(source) },
                        shape = CircleShape,
                        color = colors.surfaceContainer,
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(sourceAccentColor(source)),
                            )
                            Text(
                                text = stringResource(R.string.spending_breakdown_share, source, share),
                                style = MaterialTheme.typography.labelSmall,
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
private fun DateFilterRow(
    selected: IncomeDateFilter,
    onSelected: (IncomeDateFilter) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(IncomeDateFilter.entries, key = { it.name }) { filter ->
            val labelRes = when (filter) {
                IncomeDateFilter.ALL_TIME -> R.string.filter_date_all
                IncomeDateFilter.THIS_MONTH -> R.string.filter_date_month
                IncomeDateFilter.TODAY -> R.string.filter_date_today
            }
            FilterChip(
                selected = selected == filter,
                onClick = { onSelected(filter) },
                label = { Text(stringResource(labelRes)) },
                modifier = Modifier.testTag("income_date_${filter.name}"),
            )
        }
    }
}

@Composable
private fun SourceFilterRow(
    sources: List<IncomeSource>,
    selectedSource: String?,
    onSourceSelected: (String?) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("income_source_filters"),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "ALL") {
            FilterChip(
                selected = selectedSource == null,
                onClick = { onSourceSelected(null) },
                label = { Text(stringResource(R.string.filter_all)) },
                modifier = Modifier.testTag("income_filter_ALL"),
            )
        }
        items(sources, key = { it.id }) { source ->
            FilterChip(
                selected = selectedSource == source.name,
                onClick = { onSourceSelected(source.name) },
                label = { Text(source.name) },
                modifier = Modifier.testTag("income_filter_${source.name}"),
            )
        }
    }
}

@Composable
private fun IncomeRow(
    income: Income,
    currency: DisplayCurrency,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("income_row_${income.id}"),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(sourceAccentColor(income.source).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = income.source.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = sourceAccentColor(income.source),
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = income.description.ifBlank { income.source },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${income.source} · ${ExpenseDateFormatter.format(income.date)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = currency.formatIncome(income.amountMinor),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.primary,
            )

            IconButton(
                onClick = onEdit,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("edit_income_${income.id}"),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = stringResource(R.string.edit_income_cd, income.source),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("delete_income_${income.id}"),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.delete_income_cd, income.source),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun IncomeDetailDialog(
    income: Income,
    currency: DisplayCurrency,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.income_detail_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailLine(stringResource(R.string.detail_amount), currency.formatIncome(income.amountMinor))
                DetailLine(stringResource(R.string.detail_source), income.source)
                DetailLine(
                    stringResource(R.string.detail_description),
                    income.description.ifBlank { stringResource(R.string.detail_no_description) },
                )
                DetailLine(stringResource(R.string.detail_date), ExpenseDateFormatter.format(income.date))
                DetailLine(stringResource(R.string.detail_updated), ExpenseDateFormatter.format(income.updatedAt))
            }
        },
        confirmButton = {
            TextButton(onClick = onEdit) {
                Text(stringResource(R.string.edit_income_title))
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.delete))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.close))
                }
            }
        },
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ManageSourcesDialog(
    sources: List<IncomeSource>,
    onAddSource: (String) -> Unit,
    onRenameSource: (IncomeSource, String) -> Unit,
    onDeleteSource: (IncomeSource) -> Unit,
    onDismiss: () -> Unit,
) {
    var newSourceName by remember { mutableStateOf("") }
    var renamingSource by remember { mutableStateOf<IncomeSource?>(null) }
    var renameText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.manage_sources_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.manage_sources_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newSourceName,
                        onValueChange = { newSourceName = it.take(30) },
                        placeholder = { Text(stringResource(R.string.new_source_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_source_input"),
                    )
                    TextButton(
                        onClick = {
                            onAddSource(newSourceName)
                            newSourceName = ""
                        },
                        modifier = Modifier.testTag("add_source_confirm"),
                    ) {
                        Text(stringResource(R.string.add_source_button))
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sources.forEach { source ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = source.name,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    renamingSource = source
                                    renameText = source.name
                                },
                                modifier = Modifier.testTag("rename_source_${source.name}"),
                            ) {
                                Text(stringResource(R.string.rename))
                            }
                            if (!source.isDefault) {
                                IconButton(
                                    onClick = { onDeleteSource(source) },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("delete_source_${source.name}"),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_delete),
                                        contentDescription = stringResource(R.string.delete),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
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

    renamingSource?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingSource = null },
            title = { Text(stringResource(R.string.rename)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(30) },
                    singleLine = true,
                    modifier = Modifier.testTag("rename_source_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameSource(target, renameText)
                        renamingSource = null
                    },
                    modifier = Modifier.testTag("rename_source_confirm"),
                ) {
                    Text(stringResource(R.string.save_changes))
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingSource = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
