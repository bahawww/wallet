package com.ivy.importdata.csvimport.flow

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.data.backup.ImportResult
import com.ivy.legacy.IvyWalletPreview
import com.ivy.navigation.CSVScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.ShapedIcon
import kotlinx.collections.immutable.persistentListOf

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@SuppressLint("ComposeModifierMissing")
@Composable
fun ImportResultUI(
    result: ImportResult,
    launchedFromOnboarding: Boolean,
    isManualCsvImport: Boolean = false,
    onFinish: () -> Unit,
) {
    val nav = navigation()

    // Nothing at all was found: not a backup or CSV that Wallet understands
    val unreadable = result.rowsFound == 0 &&
        result.accountsImported == 0 &&
        result.categoriesImported == 0
    val handled = result.transactionsImported + result.duplicateRows
    val failed = (result.rowsFound - handled).coerceAtLeast(0)
    val success = !unreadable && (result.rowsFound == 0 || handled > result.rowsFound / 2)

    ImportFrame(
        title = stringResource(if (success) R.string.success else R.string.failure),
        onBack = { nav.onBackPressed() },
        bottomAction = {
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                shapes = ButtonDefaults.shapes(),
                onClick = onFinish
            ) {
                Text(text = stringResource(R.string.finish))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding + PaddingValues(horizontal = 16.dp, vertical = 16.dp)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ShapedIcon(
                icon = if (success) R.drawable.ic_check else R.drawable.ic_delete,
                containerColor = if (success) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                },
                contentColor = if (success) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
                size = 96.dp
            )
            Spacer(Modifier.height(24.dp))
            if (unreadable) {
                Text(
                    text = stringResource(R.string.file_unreadable),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    textAlign = TextAlign.Center
                )
            } else {
                Summary(result, failed)
            }

            if (!isManualCsvImport && (failed > 0 || !success)) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.csv_import_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        nav.navigateTo(CSVScreen(launchedFromOnboarding = launchedFromOnboarding))
                    }
                ) {
                    Text(text = stringResource(R.string.manual_csv_import))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Summary(
    result: ImportResult,
    failed: Int,
) {
    Text(
        text = pluralStringResource(
            R.plurals.transactions_count,
            result.transactionsImported,
            result.transactionsImported
        ),
        style = MaterialTheme.typography.displaySmallEmphasized,
        textAlign = TextAlign.Center
    )
    Text(
        text = stringResource(R.string.imported),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(24.dp))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                text = pluralStringResource(
                    R.plurals.accounts_count,
                    result.accountsImported,
                    result.accountsImported
                ),
                style = MaterialTheme.typography.titleMediumEmphasized
            )
            Text(
                text = pluralStringResource(
                    R.plurals.categories_count,
                    result.categoriesImported,
                    result.categoriesImported
                ),
                style = MaterialTheme.typography.titleMediumEmphasized
            )
            if (result.duplicateRows > 0) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.duplicates_skipped, result.duplicateRows),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (failed > 0) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.rows_from_csv_not_recognized, failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Preview
@Composable
private fun Preview() {
    ImportResultUiTest(isDark = false)
}

/** For screenshot testing */
@Composable
fun ImportResultUiTest(isDark: Boolean) {
    IvyWalletPreview(if (isDark) Theme.DARK else Theme.LIGHT) {
        ImportResultUI(
            result = ImportResult(
                rowsFound = 356,
                transactionsImported = 320,
                accountsImported = 4,
                categoriesImported = 13,
                failedRows = persistentListOf(),
                duplicateRows = 24
            ),
            launchedFromOnboarding = false,
        ) {
        }
    }
}
