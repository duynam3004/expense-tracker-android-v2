package com.example.expensetracker.ui.earnings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.expensetracker.R
import com.example.expensetracker.di.AppContainer
import com.example.expensetracker.model.AmountError
import com.example.expensetracker.util.ExpenseDateFormatter
import java.time.Instant
import java.time.ZoneOffset

@Composable
fun IncomeFormRoute(
    container: AppContainer,
    incomeId: Long?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val viewModel: IncomeFormViewModel = viewModel(
        factory = IncomeFormViewModel.factory(
            incomeRepository = container.incomeRepository,
            preferencesRepository = container.userPreferencesRepository,
            incomeId = incomeId,
        ),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                IncomeFormEvent.Saved -> onSaved()
            }
        }
    }

    IncomeFormScreen(
        state = state,
        onBack = onBack,
        onRetryLoad = viewModel::retryLoad,
        onAmountChanged = viewModel::onAmountChanged,
        onDescriptionChanged = viewModel::onDescriptionChanged,
        onSourceSelected = viewModel::onSourceSelected,
        onDateSelected = viewModel::onDateSelected,
        onSave = viewModel::save,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IncomeFormScreen(
    state: IncomeFormUiState,
    onBack: () -> Unit,
    onRetryLoad: () -> Unit,
    onAmountChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onSourceSelected: (String) -> Unit,
    onDateSelected: (Long) -> Unit,
    onSave: () -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }

    val titleRes = if (state.mode == IncomeFormMode.EDIT) {
        R.string.edit_income_title
    } else {
        R.string.add_income_title
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("income_form_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(titleRes)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("income_back_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            state.isNotFound -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(stringResource(R.string.income_not_found_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.income_not_found_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onBack) { Text(stringResource(R.string.go_back)) }
                }
            }

            state.loadError -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(stringResource(R.string.income_load_failed_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onRetryLoad) { Text(stringResource(R.string.retry)) }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    OutlinedTextField(
                        value = state.amountInput,
                        onValueChange = onAmountChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("income_amount_field"),
                        label = { Text(stringResource(R.string.amount_label)) },
                        placeholder = { Text(stringResource(R.string.amount_placeholder)) },
                        prefix = { Text("${state.currency.symbol} ") },
                        singleLine = true,
                        isError = state.amountError != null,
                        supportingText = state.amountError?.let { error ->
                            {
                                val msg = when (error) {
                                    AmountError.BLANK -> R.string.amount_error_blank
                                    AmountError.INVALID -> R.string.amount_error_invalid
                                    AmountError.TOO_MANY_DECIMALS -> R.string.amount_error_too_many_decimals
                                    AmountError.NOT_POSITIVE -> R.string.amount_error_not_positive
                                    AmountError.TOO_LARGE -> R.string.amount_error_too_large
                                }
                                Text(stringResource(msg))
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next,
                        ),
                        shape = RoundedCornerShape(16.dp),
                    )

                    Spacer(Modifier.height(14.dp))

                    OutlinedTextField(
                        value = state.descriptionInput,
                        onValueChange = onDescriptionChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("income_description_field"),
                        label = { Text(stringResource(R.string.income_description_optional_label)) },
                        placeholder = { Text(stringResource(R.string.description_placeholder)) },
                        singleLine = true,
                        supportingText = {
                            Text(
                                stringResource(
                                    R.string.description_counter,
                                    state.descriptionInput.length,
                                    IncomeFormViewModel.MAX_DESCRIPTION_LENGTH,
                                ),
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        shape = RoundedCornerShape(16.dp),
                    )

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.income_source_label),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.availableSources.forEach { source ->
                            FilterChip(
                                selected = state.selectedSource == source,
                                onClick = { onSourceSelected(source) },
                                label = { Text(source) },
                                modifier = Modifier.testTag("income_source_$source"),
                            )
                        }
                    }

                    if (state.sourceError) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.income_source_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = stringResource(R.string.income_date_label),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { onDateSelected(System.currentTimeMillis()) },
                        ) {
                            Text(stringResource(R.string.date_today))
                        }
                        OutlinedButton(
                            onClick = { onDateSelected(System.currentTimeMillis() - 86_400_000L) },
                        ) {
                            Text(stringResource(R.string.date_yesterday))
                        }
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.testTag("income_pick_date"),
                        ) {
                            Text(stringResource(R.string.date_pick))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = ExpenseDateFormatter.format(state.dateMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (state.saveError) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.save_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Spacer(Modifier.height(24.dp))

                    Button(
                        onClick = onSave,
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_income_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = stringResource(
                                when {
                                    state.isSaving -> R.string.saving_expense
                                    state.mode == IncomeFormMode.EDIT -> R.string.save_changes
                                    else -> R.string.save_income
                                },
                            ),
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = state.dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { selectedUtcMillis ->
                            val localDate = Instant.ofEpochMilli(selectedUtcMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            val localMillis = localDate.atTime(12, 0)
                                .atZone(java.time.ZoneId.systemDefault())
                                .toInstant()
                                .toEpochMilli()
                            onDateSelected(localMillis)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.done))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}
