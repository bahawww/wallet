package com.ivy.importdata.csv

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Surface
import androidx.compose.material3.ToggleButton
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.importdata.csvimport.flow.ImportFrame
import com.ivy.importdata.csvimport.flow.ImportProcessing
import com.ivy.importdata.csvimport.flow.ImportResultUI
import com.ivy.legacy.ivyWalletCtx
import com.ivy.navigation.CSVScreen
import com.ivy.navigation.navigation
import com.ivy.onboarding.viewmodel.OnboardingViewModel
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import kotlin.math.abs

@Composable
fun CSVScreen(
    screen: CSVScreen,
) {
    val model: CSVViewModel = viewModel()
    val viewModel = remember { model.apply { open(screen) } }
    val state = viewModel.uiState()
    val onboardingViewModel: OnboardingViewModel = viewModel()

    when (val ui = state.uiState) {
        UIState.Idle -> ImportUI(
            state = state,
            launchedFromOnboarding = screen.launchedFromOnboarding,
            onEvent = viewModel::onEvent
        )

        is UIState.Processing -> ImportProcessing(progressPercent = ui.percent)
        is UIState.Result -> ImportResultUI(
            result = ui.importResult,
            isManualCsvImport = true,
            launchedFromOnboarding = screen.launchedFromOnboarding,
            onFinish = {
                viewModel.onEvent(
                    CSVEvent.FinishImport(
                        launchedFromOnboarding = screen.launchedFromOnboarding,
                        onboardingViewModel = onboardingViewModel,
                    )
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImportUI(
    state: CSVState,
    launchedFromOnboarding: Boolean,
    onEvent: (CSVEvent) -> Unit,
) {
    val nav = navigation()
    ImportFrame(
        title = stringResource(R.string.manual_csv_import),
        onBack = { nav.onBackPressed() },
        bottomAction = {
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                shapes = ButtonDefaults.shapes(),
                enabled = state.continueEnabled,
                onClick = {
                    onEvent(CSVEvent.Continue)
                }
            ) {
                Text(text = stringResource(R.string.import_csv_continue))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "import_btn") {
                ImportButton(
                    onFilePick = {
                        onEvent(CSVEvent.FilePicked(it))
                    }
                )
                Spacer(Modifier.size(12.dp))
                Text(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    text = stringResource(
                        if (launchedFromOnboarding) {
                            R.string.import_a_csv_file_to_continue
                        } else {
                            R.string.warning_import_csv_file
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.csv != null) {
                csvTable(state.csv)
            }
            if (state.columns != null && state.important != null) {
                importantFields(state.columns, importantFields = state.important, onEvent = onEvent)
            }
            if (state.columns != null && state.transfer != null) {
                transferFields(state.columns, state.transfer, onEvent = onEvent)
            }
            if (state.columns != null && state.optional != null) {
                optionalFields(state.columns, state.optional, onEvent = onEvent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImportButton(
    onFilePick: (Uri) -> Unit,
) {
    val ivyContext = ivyWalletCtx()
    FilledTonalButton(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shapes = ButtonDefaults.shapes(),
        onClick = {
            ivyContext.openFile {
                onFilePick(it)
            }
        }
    ) {
        Text(text = stringResource(R.string.import_csv_file))
    }
}

private fun LazyListScope.csvTable(
    csv: List<CSVRow>,
) {
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                val visibleRows = remember(csv) { csv.take(10) }
                visibleRows.forEachIndexed { index, row ->
                    CSVRow(row = row, header = index == 0)
                }
            }
        }
    }
}

@Composable
private fun CSVRow(
    row: CSVRow,
    header: Boolean,
) {
    Row {
        row.values.forEach { value ->
            CSVCell(text = value, header = header)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CSVCell(
    text: String,
    header: Boolean,
) {
    Text(
        modifier = Modifier
            .width(140.dp)
            .padding(all = 4.dp),
        text = text,
        style = if (header) {
            MaterialTheme.typography.labelLargeEmphasized
        } else {
            MaterialTheme.typography.bodyMedium
        },
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun <M> LazyListScope.mappingRow(
    columns: CSVRow,
    mapping: ColumnMapping<M>,
    status: MappingStatus,
    onMapTo: (Int, String) -> Unit,
    metadataContent: (@Composable (M) -> Unit)? = null,
) {
    item {
        val failed = mapping.required && !status.success
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(mapping.ivyColumn),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    if (status.success) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = stringResource(R.string.csv_status_matched),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    } else if (failed) {
                        Icon(
                            imageVector = Icons.Filled.Error,
                            contentDescription = stringResource(R.string.csv_status_required_missing),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                Text(
                    text = stringResource(mapping.helpInfo),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = stringResource(R.string.csv_choose_matching_column),
                    style = MaterialTheme.typography.labelLarge,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    columns.values.forEachIndexed { index, column ->
                        FilterChip(
                            selected = index == mapping.index,
                            onClick = { onMapTo(index, column) },
                            label = { Text(text = column) }
                        )
                    }
                }

                if (metadataContent != null) {
                    metadataContent(mapping.metadata)
                }

                if (status.sampleValues.isNotEmpty()) {
                    Text(
                        text = status.sampleValues.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun LazyListScope.sectionTitle(@StringRes title: Int) {
    item {
        GroupTitle(text = stringResource(title))
        Text(
            modifier = Modifier.padding(horizontal = 16.dp),
            text = stringResource(R.string.csv_section_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// region Important
fun LazyListScope.importantFields(
    columns: CSVRow,
    importantFields: ImportantFields,
    onEvent: (CSVEvent) -> Unit,
) {
    sectionTitle(R.string.csv_section_important)
    mappingRow(
        columns = columns,
        mapping = importantFields.amount,
        status = importantFields.amountStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapAmount(
                    index,
                    name
                )
            )
        },
        metadataContent = { multiplier ->
            AmountMetadata(multiplier = multiplier, onMetaChange = {
                onEvent(CSVEvent.AmountMultiplier(it))
            })
        }
    )
    mappingRow(
        columns = columns,
        mapping = importantFields.type,
        status = importantFields.typeStatus,
        onMapTo = { index, name -> onEvent(CSVEvent.MapType(index, name)) },
        metadataContent = {
            TypeMetadata(metadata = it, onEvent = onEvent)
        }
    )
    mappingRow(
        columns = columns,
        mapping = importantFields.date,
        status = importantFields.dateStatus,
        onMapTo = { index, name -> onEvent(CSVEvent.MapDate(index, name)) },
        metadataContent = {
            DateMetadataUI(metadata = it, onEvent = onEvent)
        }
    )
    mappingRow(
        columns = columns,
        mapping = importantFields.account,
        status = importantFields.accountStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapAccount(
                    index,
                    name
                )
            )
        },
    )
    mappingRow(
        columns = columns,
        mapping = importantFields.accountCurrency,
        status = importantFields.accountCurrencyStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapAccountCurrency(
                    index,
                    name
                )
            )
        },
    )
}

@Composable
private fun AmountMetadata(
    multiplier: Int,
    onMetaChange: (Int) -> Unit,
) {
    Text(
        text = stringResource(R.string.csv_multiplier),
        style = MaterialTheme.typography.bodyMedium,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = {
            onMetaChange(
                when {
                    multiplier < 0 -> multiplier * 10
                    multiplier == 1 -> -10
                    else -> multiplier / 10
                }
            )
        }) {
            Text(text = "/10")
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = when {
                multiplier < 0 -> "/${abs(multiplier)}"
                multiplier > 1 -> "*${abs(multiplier)}"
                else -> stringResource(R.string.csv_multiplier_none)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = {
            onMetaChange(
                when {
                    multiplier == -10 -> 1
                    multiplier == -1 -> 10
                    multiplier > 0 -> multiplier * 10
                    else -> multiplier / 10
                }
            )
        }) {
            Text(text = "*10")
        }
    }
}

// region Type Metadata
@Composable
private fun TypeMetadata(
    metadata: TrnTypeMetadata,
    onEvent: (CSVEvent) -> Unit,
) {
    val onTypeMetaEvent = { newMeta: TrnTypeMetadata ->
        onEvent(CSVEvent.TypeMetaChange(newMeta))
    }

    LabelContainsField(
        label = stringResource(R.string.income),
        value = metadata.income,
        onValueChange = {
            onTypeMetaEvent(metadata.copy(income = it))
        }
    )
    LabelContainsField(
        label = stringResource(R.string.expense),
        value = metadata.expense,
        onValueChange = {
            onTypeMetaEvent(metadata.copy(expense = it))
        }
    )
    Text(
        text = stringResource(R.string.csv_optional),
        style = MaterialTheme.typography.labelMedium,
    )
    LabelContainsField(
        label = stringResource(R.string.transfer),
        value = metadata.transfer ?: "",
        onValueChange = {
            onTypeMetaEvent(metadata.copy(transfer = it))
        }
    )
}

@Composable
fun LabelContainsField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    var textField by remember {
        // move the cursor at the end of the text
        mutableStateOf(TextFieldValue(value, TextRange(value.length)))
    }
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = textField,
        onValueChange = {
            textField = it
            onValueChange(it.text)
        },
        label = { Text(text = stringResource(R.string.csv_label_contains, label)) },
        singleLine = true
    )
}
// endregion

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DateMetadataUI(
    metadata: DateMetadata,
    onEvent: (CSVEvent) -> Unit,
) {
    Text(
        text = stringResource(R.string.csv_date_first_question),
        style = MaterialTheme.typography.bodyMedium,
    )
    val options = listOf(
        DateMetadata.DateFirst to R.string.csv_date_day,
        DateMetadata.MonthFirst to R.string.csv_date_month,
    )
    Row(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, (option, labelRes) ->
            ToggleButton(
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
                checked = metadata == option,
                onCheckedChange = { onEvent(CSVEvent.DataMetaChange(option)) },
                shapes = if (index == 0) {
                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                }
            ) {
                Text(text = stringResource(labelRes), textAlign = TextAlign.Center)
            }
        }
    }
}
// endregion

fun LazyListScope.transferFields(
    columns: CSVRow,
    transferFields: TransferFields,
    onEvent: (CSVEvent) -> Unit,
) {
    sectionTitle(R.string.csv_section_transfer)
    mappingRow(
        columns = columns,
        mapping = transferFields.toAccount,
        status = transferFields.toAccountStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapToAccount(
                    index,
                    name
                )
            )
        },
    )
    mappingRow(
        columns = columns,
        mapping = transferFields.toAccountCurrency,
        status = transferFields.toAccountCurrencyStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapToAccountCurrency(
                    index,
                    name
                )
            )
        },
    )
    mappingRow(
        columns = columns,
        mapping = transferFields.toAmount,
        status = transferFields.toAmountStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapToAmount(
                    index,
                    name
                )
            )
        },
        metadataContent = { multiplier ->
            AmountMetadata(
                multiplier = multiplier,
                onMetaChange = {
                    onEvent(CSVEvent.ToAmountMetaChange(it))
                }
            )
        }
    )
}

fun LazyListScope.optionalFields(
    columns: CSVRow,
    optionalFields: OptionalFields,
    onEvent: (CSVEvent) -> Unit,
) {
    sectionTitle(R.string.csv_section_optional)
    mappingRow(
        columns = columns,
        mapping = optionalFields.category,
        status = optionalFields.categoryStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapCategory(
                    index,
                    name
                )
            )
        },
    )
    mappingRow(
        columns = columns,
        mapping = optionalFields.title,
        status = optionalFields.titleStatus,
        onMapTo = { index, name -> onEvent(CSVEvent.MapTitle(index, name)) },
    )
    mappingRow(
        columns = columns,
        mapping = optionalFields.description,
        status = optionalFields.descriptionStatus,
        onMapTo = { index, name ->
            onEvent(
                CSVEvent.MapDescription(
                    index,
                    name
                )
            )
        },
    )
}
