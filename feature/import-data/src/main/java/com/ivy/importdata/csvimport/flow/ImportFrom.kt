package com.ivy.importdata.csvimport.flow

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.navigation.CSVScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListItem

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@ExperimentalFoundationApi
@Composable
fun ImportFrom(
    hasSkip: Boolean,
    launchedFromOnboarding: Boolean,

    onSkip: () -> Unit = {},
    onImportFrom: (ImportType) -> Unit = {},
) {
    val nav = navigation()
    val otherApps = ImportType.entries - ImportType.IVY
    ImportFrame(
        title = stringResource(R.string.import_from),
        onBack = { nav.onBackPressed() },
        onSkip = if (hasSkip) onSkip else null,
        bottomAction = {
            FilledTonalButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                shapes = ButtonDefaults.shapes(),
                onClick = {
                    nav.navigateTo(CSVScreen(launchedFromOnboarding))
                }
            ) {
                Text(text = stringResource(R.string.manual_csv_import))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            item {
                ImportOption(
                    index = 0,
                    count = 1,
                    importType = ImportType.IVY,
                    title = stringResource(R.string.restore_wallet_backup),
                    description = stringResource(R.string.restore_wallet_backup_hint),
                    onClick = { onImportFrom(ImportType.IVY) }
                )
            }
            item {
                GroupTitle(stringResource(R.string.import_from_another_app))
            }
            itemsIndexed(otherApps) { index, importType ->
                ImportOption(
                    index = index,
                    count = otherApps.size,
                    importType = importType,
                    title = importType.listName(),
                    onClick = { onImportFrom(importType) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImportOption(
    index: Int,
    count: Int,
    importType: ImportType,
    title: String,
    onClick: () -> Unit,
    description: String? = null,
) {
    GroupedListItem(
        modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            Image(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.medium),
                painter = painterResource(importType.logo()),
                contentDescription = null
            )
        },
        supporting = description?.let { { Text(text = it) } },
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLargeEmphasized)
    }
}

/** For screenshot testing */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImportFromUiTest(isDark: Boolean) {
    IvyWalletPreview(if (isDark) Theme.DARK else Theme.LIGHT) {
        ImportFrom(hasSkip = false, launchedFromOnboarding = false)
    }
}
