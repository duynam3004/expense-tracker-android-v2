package com.example.expensetracker.ui.form

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.expensetracker.R
import com.example.expensetracker.di.AppContainer
import com.example.expensetracker.model.AmountError
import com.example.expensetracker.model.Category
import com.example.expensetracker.ui.components.CategoryBadge
import com.example.expensetracker.ui.components.accentColor
import com.example.expensetracker.ui.components.containerColor
import com.example.expensetracker.ui.components.labelRes

/**
 * Hosts the shared add/edit form. A null [expenseId] adds a new expense; a non-null id loads
 * that expense into the same form and updates the existing row on save.
 */
@Composable
fun ExpenseFormRoute(
    container: AppContainer,
    expenseId: Long?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val factory = remember(container, expenseId) {
        ExpenseFormViewModel.factory(
            repository = container.expenseRepository,
            preferences = container.userPreferencesRepository,
            expenseId = expenseId,
        )
    }
    val viewModel: ExpenseFormViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnSaved by rememberUpdatedState(onSaved)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is ExpenseFormEvent.Saved) {
                currentOnSaved()
            }
        }
    }

    ExpenseFormScreen(
        state = state,
        onBack = onBack,
        onRetryLoad = viewModel::retryLoad,
        onAmountChange = viewModel::onAmountChange,
        onDescriptionChange = viewModel::onDescriptionChange,
        onCategorySelected = viewModel::onCategorySelected,
        onSave = viewModel::save,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseFormScreen(
    state: ExpenseFormUiState,
    onBack: () -> Unit,
    onRetryLoad: () -> Unit,
    onAmountChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onCategorySelected: (Category) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            if (state.isEditing) R.string.edit_expense_title else R.string.add_expense_title,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("back_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.background,
                    titleContentColor = colors.onBackground,
                    navigationIconContentColor = colors.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        when {
            state.isLoading -> {
                Box(
                    modifier = contentModifier,
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.testTag("form_loading"),
                    )
                }
            }

            state.notFound -> {
                FormMessage(
                    title = stringResource(R.string.expense_not_found_title),
                    body = stringResource(R.string.expense_not_found_body),
                    actionLabel = stringResource(R.string.go_back),
                    onAction = onBack,
                    modifier = contentModifier.testTag("expense_not_found"),
                )
            }

            state.loadFailed -> {
                FormMessage(
                    title = stringResource(R.string.expense_load_failed_title),
                    body = stringResource(R.string.expense_load_failed_body),
                    actionLabel = stringResource(R.string.retry),
                    onAction = onRetryLoad,
                    modifier = contentModifier.testTag("expense_load_failed"),
                )
            }

            else -> {
                ExpenseFormContent(
                    state = state,
                    onAmountChange = onAmountChange,
                    onDescriptionChange = onDescriptionChange,
                    onCategorySelected = onCategorySelected,
                    onSave = {
                        focusManager.clearFocus()
                        onSave()
                    },
                    modifier = contentModifier,
                )
            }
        }
    }
}

@Composable
private fun ExpenseFormContent(
    state: ExpenseFormUiState,
    onAmountChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onCategorySelected: (Category) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 28.dp)
            .testTag("expense_form_screen"),
    ) {
        OutlinedTextField(
            value = state.amountInput,
            onValueChange = onAmountChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("amount_field"),
            label = { Text(stringResource(R.string.amount_label)) },
            placeholder = { Text(stringResource(R.string.amount_placeholder)) },
            prefix = {
                Text(
                    text = state.currency.symbol,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            singleLine = true,
            isError = state.amountError != null,
            supportingText = state.amountError?.let { error ->
                {
                    Text(
                        text = stringResource(error.messageRes()),
                        modifier = Modifier.testTag("amount_error"),
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) },
            ),
            shape = RoundedCornerShape(18.dp),
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = state.descriptionInput,
            onValueChange = onDescriptionChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("description_field"),
            label = { Text(stringResource(R.string.description_label)) },
            placeholder = { Text(stringResource(R.string.description_placeholder)) },
            singleLine = true,
            isError = state.descriptionError != null,
            supportingText = {
                if (state.descriptionError != null) {
                    Text(
                        text = stringResource(state.descriptionError.messageRes()),
                        color = colors.error,
                        modifier = Modifier.testTag("description_error"),
                    )
                } else {
                    Text(
                        text = stringResource(
                            R.string.description_counter,
                            state.descriptionInput.length,
                            ExpenseFormViewModel.MAX_DESCRIPTION_LENGTH,
                        ),
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    onSave()
                },
            ),
            shape = RoundedCornerShape(18.dp),
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.category_label),
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
        )

        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Category.entries.chunked(2).forEach { rowCategories ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowCategories.forEach { category ->
                        CategoryTile(
                            category = category,
                            selected = state.selectedCategory == category,
                            onClick = { onCategorySelected(category) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowCategories.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (state.categoryError) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.category_error),
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .testTag("category_error"),
            )
        }

        Spacer(Modifier.height(24.dp))

        if (state.saveFailed) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_error"),
                shape = RoundedCornerShape(14.dp),
                color = colors.errorContainer,
                contentColor = colors.onErrorContainer,
            ) {
                Text(
                    text = stringResource(
                        if (state.isEditing) R.string.update_error else R.string.save_error,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
        }

        SaveButton(
            isSaving = state.isSaving,
            isEditing = state.isEditing,
            onClick = onSave,
        )
    }
}

@Composable
private fun FormMessage(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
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
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onAction,
            modifier = Modifier.testTag("form_message_action"),
        ) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun CategoryTile(
    category: Category,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier
            .height(62.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .testTag("category_${category.name}"),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) category.containerColor() else colors.surfaceContainerLowest,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) category.accentColor() else colors.outlineVariant.copy(alpha = 0.7f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryBadge(category = category, size = 36.dp)
            Spacer(Modifier.width(9.dp))
            Text(
                text = stringResource(category.labelRes()),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SaveButton(
    isSaving: Boolean,
    isEditing: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Button(
        onClick = onClick,
        enabled = !isSaving,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .testTag("save_expense_button"),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.primary.copy(alpha = 0.72f),
            disabledContentColor = colors.onPrimary,
        ),
    ) {
        if (isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = colors.onPrimary,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.saving_expense),
                style = MaterialTheme.typography.titleMedium,
            )
        } else {
            Text(
                text = stringResource(
                    if (isEditing) R.string.save_changes else R.string.save_expense,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@StringRes
private fun AmountError.messageRes(): Int = when (this) {
    AmountError.BLANK -> R.string.amount_error_blank
    AmountError.INVALID -> R.string.amount_error_invalid
    AmountError.TOO_MANY_DECIMALS -> R.string.amount_error_too_many_decimals
    AmountError.NOT_POSITIVE -> R.string.amount_error_not_positive
    AmountError.TOO_LARGE -> R.string.amount_error_too_large
}

@StringRes
private fun DescriptionError.messageRes(): Int = when (this) {
    DescriptionError.BLANK -> R.string.description_error_blank
}
