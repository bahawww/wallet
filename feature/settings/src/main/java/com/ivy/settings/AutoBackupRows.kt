package com.ivy.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.data.backup.AutoBackupResult
import com.ivy.legacy.backup.AutoBackupFrequency
import com.ivy.legacy.backup.AutoBackupProgress
import com.ivy.ui.R
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.GroupedSwitchItem
import com.ivy.ui.component.ShapedIcon

@Immutable
data class AutoBackupState(
    val folderName: String,
    val frequency: AutoBackupFrequency,
    val lastBackup: String?,
    val lastResult: AutoBackupResult?,
    val progress: AutoBackupProgress?,
)

/** Opens the folder picker of the system. */
@Composable
internal fun rememberAutoBackupFolderPicker(onEvent: (SettingsEvent) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { onEvent(SettingsEvent.AutoBackupFolderPicked(it)) }
    return remember(launcher, onEvent) {
        {
            try {
                launcher.launch(null)
            } catch (_: ActivityNotFoundException) {
                onEvent(SettingsEvent.AutoBackupFolderPickerMissing)
            }
        }
    }
}

private const val RowsWhenOn = 4

internal fun autoBackupRowCount(state: AutoBackupState?): Int =
    if (state == null) 1 else RowsWhenOn

/** Rows of a connected group with [count] rows, from [firstIndex] on. [state] is null when it is off. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AutoBackupRows(
    state: AutoBackupState?,
    firstIndex: Int,
    count: Int,
    onPickFolder: () -> Unit,
    onEvent: (SettingsEvent) -> Unit,
) {
    GroupedSwitchItem(
        index = firstIndex,
        count = count,
        checked = state != null,
        onCheckedChange = { turnOn ->
            if (turnOn) onPickFolder() else onEvent(SettingsEvent.TurnOffAutoBackup)
        },
        leading = { ShapedIcon(R.drawable.ic_refresh) },
        supporting = { Text(text = stringResource(R.string.auto_backup_description)) },
    ) {
        RowTitle(stringResource(R.string.auto_backup))
    }
    if (state == null) return

    FrequencyRow(
        index = firstIndex + 1,
        count = count,
        frequency = state.frequency,
        onSelect = { onEvent(SettingsEvent.SetAutoBackupFrequency(it)) },
    )
    GroupedListItem(
        index = firstIndex + 2,
        count = count,
        onClick = onPickFolder,
        leading = { ShapedIcon(R.drawable.ic_vue_files_folder) },
        supporting = {
            Text(text = state.folderName, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
    ) {
        RowTitle(stringResource(R.string.auto_backup_folder))
    }
    GroupedListItem(
        index = firstIndex + 3,
        count = count,
        onClick = { onEvent(SettingsEvent.BackUpNow) },
        enabled = state.progress == null,
        leading = { ShapedIcon(R.drawable.ic_vue_security_shield) },
        supporting = { Status(state) },
    ) {
        RowTitle(stringResource(R.string.auto_backup_now))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FrequencyRow(
    index: Int,
    count: Int,
    frequency: AutoBackupFrequency,
    onSelect: (AutoBackupFrequency) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShapedIcon(R.drawable.ic_custom_calendar_s)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RowTitle(stringResource(R.string.auto_backup_frequency))
                ConnectedChoice(
                    options = AutoBackupFrequency.entries,
                    selected = frequency,
                    onSelect = onSelect,
                    label = {
                        stringResource(
                            when (it) {
                                AutoBackupFrequency.DAILY -> R.string.auto_backup_daily
                                AutoBackupFrequency.WEEKLY -> R.string.auto_backup_weekly
                            }
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun Status(state: AutoBackupState) {
    val failed = state.lastResult == AutoBackupResult.FOLDER_LOST ||
        state.lastResult == AutoBackupResult.FAILED
    Text(
        text = when (state.progress) {
            AutoBackupProgress.RUNNING -> stringResource(R.string.auto_backup_running)
            AutoBackupProgress.WAITING -> stringResource(R.string.auto_backup_waiting)
            null -> resultText(state)
        },
        color = if (failed && state.progress == null) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}

@Composable
private fun resultText(state: AutoBackupState): String = when (state.lastResult) {
    AutoBackupResult.FOLDER_LOST -> stringResource(R.string.auto_backup_folder_lost)
    AutoBackupResult.FAILED -> stringResource(R.string.auto_backup_error)
    AutoBackupResult.NOTHING_TO_BACK_UP -> stringResource(R.string.auto_backup_nothing)
    AutoBackupResult.SAVED, null ->
        state.lastBackup
            ?.let { stringResource(R.string.auto_backup_last, it) }
            ?: stringResource(R.string.auto_backup_never)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLargeEmphasized)
}
