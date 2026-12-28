package com.ivy.settings.backup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.legacy.backup.AutoBackupFrequency
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.kitTime
import com.ivy.ui.kit.kitDay

/** What leaves the page: everything else is an [AutoBackupEvent]. */
@Immutable
data class AutoBackupActions(
    val onBack: () -> Unit,
    val onPickFolder: () -> Unit,
    val onAddAccount: () -> Unit,
)

private val SwitchHeight = 56.dp
private val FrequencyTop = 6.dp
private val FrequencyBottom = 8.dp

@Composable
fun AutoBackupUi(
    state: AutoBackupState,
    line: Float?,
    actions: AutoBackupActions,
    onEvent: (AutoBackupEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    KitPage(
        modifier = modifier,
        bar = { KitBar(title = stringResource(R.string.k3_common_auto_backup), onBack = actions.onBack) },
        bottom = { Bottom(state, line, actions, onEvent) },
    ) {
        item { Status(state) }
        item {
            SwitchRow(
                title = stringResource(R.string.k3_common_auto_backup),
                checked = state.isOn,
                // Turning it on asks for the folder; without one it stays off
                onChange = { if (it) actions.onPickFolder() else onEvent(AutoBackupEvent.TurnOff) },
                minHeight = SwitchHeight,
            )
        }
        item {
            Segmented(
                items = listOf(
                    stringResource(R.string.k3_autobackup_daily),
                    stringResource(R.string.k3_common_weekly),
                ),
                selected = if (state.isOn) state.frequency.ordinal else -1,
                onSelect = { onEvent(AutoBackupEvent.PickFrequency(AutoBackupFrequency.entries[it])) },
                modifier = Modifier.padding(top = FrequencyTop, bottom = FrequencyBottom),
                enabled = state.isOn,
                description = stringResource(R.string.k3_autobackup_frequency),
            )
        }
        item {
            KitRow(
                title = stringResource(R.string.k3_autobackup_folder),
                value = state.folderName ?: stringResource(R.string.k3_autobackup_no_folder),
                isValueQuiet = true,
                minHeight = SwitchHeight,
                enabled = state.isOn,
                onClick = actions.onPickFolder,
            )
        }
    }
}

private val StatusTop = 13.dp
private val StatusBottom = 32.dp
private val LabelGap = 8.dp
private const val TitleSize = 40
private const val TitleLine = 1.2f
private const val TitleSpacing = -.048f
private const val TitleCap = .11f

/** In the place of the big number. */
@Composable
private fun Status(state: AutoBackupState) {
    val (title, label) = statusTexts(state)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = StatusTop, bottom = StatusBottom)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            title,
            style = Kit.type.style(
                TitleSize,
                Kit.type.kb,
                TitleLine,
                checkNotNull(Kit.type.headline.fontWeight),
                TitleSpacing,
                cap = TitleCap,
            ).copy(color = Kit.colors.on, textAlign = TextAlign.Center),
        )
        BasicText(
            label,
            modifier = Modifier.padding(top = LabelGap),
            style = Kit.type.label.copy(color = Kit.colors.on2, textAlign = TextAlign.Center),
        )
    }
}

@Composable
private fun statusTexts(state: AutoBackupState): Pair<String, String> {
    val day = state.lastDay?.let {
        kitDay(
            it,
            kitNow().toLocalDate(),
            kitLocale(),
            stringResource(R.string.k3_common_today),
            stringResource(R.string.k3_common_yesterday),
        )
    } ?: stringResource(R.string.k3_settings_never)
    val last = state.lastTime?.let { stringResource(R.string.k3_autobackup_at, kitTime(it)) }
        ?: stringResource(R.string.k3_autobackup_last)
    return when (state.status) {
        BackupStatus.Off, BackupStatus.NoAccount -> day to stringResource(R.string.k3_autobackup_last)
        BackupStatus.Saved -> day to last
        BackupStatus.Running -> day to stringResource(R.string.k3_autobackup_running)
        BackupStatus.Waiting -> day to stringResource(R.string.k3_autobackup_waiting)
        BackupStatus.FolderLost -> stringResource(R.string.k3_autobackup_folder_lost) to
            stringResource(R.string.k3_autobackup_folder_lost_text)

        BackupStatus.StorageFull -> stringResource(R.string.k3_autobackup_failed) to
            stringResource(R.string.k3_autobackup_storage_full)

        BackupStatus.NotSaved -> stringResource(R.string.k3_autobackup_failed) to
            stringResource(R.string.k3_autobackup_not_saved)
    }
}

private val LineWidth = 180.dp
private val LineHeight = 3.dp
private val LineShape = RoundedCornerShape(2.dp)

@Composable
private fun Bottom(
    state: AutoBackupState,
    line: Float?,
    actions: AutoBackupActions,
    onEvent: (AutoBackupEvent) -> Unit,
) {
    if (line != null) {
        Line(line)
        return
    }
    val text = when (state.status) {
        BackupStatus.FolderLost -> R.string.k3_autobackup_pick_folder
        BackupStatus.StorageFull, BackupStatus.NotSaved -> R.string.k3_common_retry
        BackupStatus.NoAccount -> R.string.k3_autobackup_need_account
        else -> R.string.k3_autobackup_now
    }
    KitButton(
        text = stringResource(text),
        onClick = {
            when (state.status) {
                BackupStatus.FolderLost -> actions.onPickFolder()
                BackupStatus.NoAccount -> actions.onAddAccount()
                else -> onEvent(AutoBackupEvent.BackUpNow)
            }
        },
        enabled = state.status != BackupStatus.Off && state.status != BackupStatus.Waiting,
    )
}

/** In the place of the button while the backup runs. */
@Composable
private fun Line(progress: Float) {
    val description = stringResource(R.string.k3_autobackup_running)
    val fill = Kit.colors.on
    Box(
        Modifier
            .fillMaxWidth()
            .height(KitSize.Button)
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(LineWidth)
                .height(LineHeight)
                .clip(LineShape)
                .background(Kit.colors.sel)
                .drawBehind { drawRect(fill, size = Size(size.width * progress, size.height)) }
        )
    }
}
