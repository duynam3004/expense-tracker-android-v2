package com.example.expensetracker.ui.overview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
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
import com.example.expensetracker.model.PeriodSummary
import com.example.expensetracker.model.SummaryPeriod
import com.example.expensetracker.ui.home.CurrencyPickerDialog

@Composable
fun OverviewRoute(
    container: AppContainer,
    bottomBar: @Composable () -> Unit = {},
) {
    val viewModel: OverviewViewModel = viewModel(
        factory = OverviewViewModel.factory(
            incomeRepository = container.incomeRepository,
            expenseRepository = container.expenseRepository,
            preferencesRepository = container.userPreferencesRepository,
        ),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    OverviewScreen(
        state = state,
        onPeriodSelected = viewModel::selectPeriod,
        onCurrencySelected = viewModel::selectCurrency,
        bottomBar = bottomBar,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    state: OverviewUiState,
    onPeriodSelected: (SummaryPeriod) -> Unit,
    onCurrencySelected: (DisplayCurrency) -> Unit,
    bottomBar: @Composable () -> Unit = {},
) {
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("overview_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = bottomBar,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.overview_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                actions = {
                    TextButton(
                        onClick = { showCurrencyPicker = true },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("overview_currency_button"),
                    ) {
                        Text(
                            text = "${state.currency.code} ${state.currency.symbol}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            val activeSummary = state.overview.forPeriod(state.selectedPeriod)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SummaryPeriod.entries.forEach { period ->
                        val labelRes = when (period) {
                            SummaryPeriod.TODAY -> R.string.period_today
                            SummaryPeriod.THIS_MONTH -> R.string.period_this_month
                            SummaryPeriod.ALL_TIME -> R.string.period_all_time
                        }
                        FilterChip(
                            selected = state.selectedPeriod == period,
                            onClick = { onPeriodSelected(period) },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("overview_period_${period.name}"),
                        )
                    }
                }

                NetBalanceCard(
                    summary = activeSummary,
                    currency = state.currency,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MetricCard(
                        label = stringResource(R.string.total_income_label),
                        amount = state.currency.formatIncome(activeSummary.totalIncomeMinor),
                        isPositive = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("overview_income_total"),
                    )
                    MetricCard(
                        label = stringResource(R.string.total_expenses_label),
                        amount = state.currency.formatExpense(activeSummary.totalExpenseMinor),
                        isPositive = false,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("overview_expense_total"),
                    )
                }

                IncomeVsExpenseBar(summary = activeSummary)

                Text(
                    text = stringResource(R.string.period_comparison_title),
                    style = MaterialTheme.typography.titleMedium,
                )

                PeriodRowCard(
                    title = stringResource(R.string.period_today),
                    summary = state.overview.today,
                    currency = state.currency,
                )
                PeriodRowCard(
                    title = stringResource(R.string.period_this_month),
                    summary = state.overview.thisMonth,
                    currency = state.currency,
                )
                PeriodRowCard(
                    title = stringResource(R.string.period_all_time),
                    summary = state.overview.allTime,
                    currency = state.currency,
                )

                Spacer(Modifier.height(16.dp))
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
}

@Composable
private fun NetBalanceCard(
    summary: PeriodSummary,
    currency: DisplayCurrency,
) {
    val colors = MaterialTheme.colorScheme
    val isNegative = summary.netBalanceMinor < 0L
    val containerColor = if (isNegative) colors.errorContainer else colors.primary
    val contentColor = if (isNegative) colors.onErrorContainer else colors.onPrimary

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("net_balance_card"),
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Text(
                text = stringResource(R.string.net_balance_label),
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.82f),
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = currency.formatSigned(summary.netBalanceMinor),
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("net_balance_amount"),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.net_balance_formula),
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun MetricCard(
    label: String,
    amount: String,
    isPositive: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isPositive) colors.primary else colors.error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IncomeVsExpenseBar(summary: PeriodSummary) {
    val total = summary.totalIncomeMinor + summary.totalExpenseMinor
    if (total <= 0L) return
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (summary.totalIncomeMinor > 0L) {
            Box(
                modifier = Modifier
                    .weight(summary.totalIncomeMinor.toFloat())
                    .fillMaxHeight()
                    .background(colors.primary),
            )
        }
        if (summary.totalExpenseMinor > 0L) {
            Box(
                modifier = Modifier
                    .weight(summary.totalExpenseMinor.toFloat())
                    .fillMaxHeight()
                    .background(colors.error),
            )
        }
    }
}

@Composable
private fun PeriodRowCard(
    title: String,
    summary: PeriodSummary,
    currency: DisplayCurrency,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${currency.formatIncome(summary.totalIncomeMinor)} / ${currency.formatExpense(summary.totalExpenseMinor)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.net_short),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = currency.formatSigned(summary.netBalanceMinor),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (summary.netBalanceMinor < 0L) colors.error else colors.primary,
                )
            }
        }
    }
}
