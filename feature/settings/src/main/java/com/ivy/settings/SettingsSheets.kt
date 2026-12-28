package com.ivy.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.unit.dp
import com.ivy.domain.RootScreen
import com.ivy.legacy.ui.kit.kitCurrencies
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitPillSize
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.filter.FilePopup
import com.ivy.ui.kit.frame.HoldConfirm
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.input.CurrencySheet
import com.ivy.ui.kit.input.ListSheet
import com.ivy.ui.kit.input.TextSheet
import com.ivy.ui.kit.model.FileJob
import com.ivy.ui.kit.model.OptionUi
import com.ivy.ui.kit.model.TileUi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class SettingsSheet { None, Name, Language, Currency, StartDay }

private const val NameMaxLength = 20
private const val SheetCloseMillis = 280L
private const val Payday = 25
private const val Weekdays = 7
private const val LastDay = 31
private const val DaySize = 16
private const val DayLineHeight = 1.3f
private const val DaySpacing = -.016f
private val PillGap = 8.dp
private val GridTop = 12.dp
private val GridBottom = 8.dp
private val DayCell = 50.dp
private val DayCircle = 42.dp
private val PopupTileSize = 60.dp

@Composable
internal fun SettingsSheets(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    root: () -> RootScreen,
    sheet: SettingsSheet,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    when (sheet) {
        SettingsSheet.None -> Unit
        SettingsSheet.Name -> TextSheet(
            title = stringResource(R.string.k3_common_name),
            value = state.name.orEmpty(),
            onSave = {
                onClose()
                onEvent(SettingsEvent.SetName(it.trim()))
            },
            onDismiss = onClose,
            placeholder = stringResource(R.string.k3_input_name_hint),
            max = NameMaxLength,
            isOptional = true,
        )

        SettingsSheet.Language -> LanguageSheet(onClose) { language ->
            onClose()
            // After the sheet is gone: the page is made again in the new language
            scope.launch {
                delay(SheetCloseMillis)
                language.apply()
            }
        }

        SettingsSheet.Currency -> CurrencySheet(
            currencies = kitCurrencies(state.currencyCode),
            selected = state.currencyCode,
            onPick = {
                onClose()
                onEvent(SettingsEvent.SetCurrency(it))
            },
            onDismiss = onClose,
        )

        SettingsSheet.StartDay -> StartDaySheet(
            startDay = state.startDay ?: 1,
            onDismiss = onClose,
            onPick = {
                onClose()
                onEvent(SettingsEvent.SetStartDateOfMonth(it))
            },
        )
    }
    state.deletion?.let { DeleteAllPopup(it, onEvent) }
    state.export?.let { ExportPopup(it, onEvent, root) }
}

@Composable
private fun ExportPopup(
    job: FileJob,
    onEvent: (SettingsEvent) -> Unit,
    root: () -> RootScreen,
) {
    FilePopup(
        job = job,
        onCancel = { onEvent(SettingsEvent.CloseExport) },
        onShare = { onEvent(SettingsEvent.ShareExport(root())) },
        onRetry = { onEvent(SettingsEvent.RetryExport(root())) },
    )
}

@Composable
private fun LanguageSheet(
    onDismiss: () -> Unit,
    onPick: (AppLanguage) -> Unit,
) {
    val current = AppLanguage.of(kitLocale())
    ListSheet(
        title = stringResource(R.string.k3_settings_language),
        options = AppLanguage.entries.map {
            OptionUi(title = stringResource(it.label), subtitle = it.ownName)
        },
        selected = current?.ordinal ?: -1,
        onPick = { onPick(AppLanguage.entries[it]) },
        onDismiss = onDismiss,
    )
}

@Composable
private fun StartDaySheet(
    startDay: Int,
    onDismiss: () -> Unit,
    onPick: (day: Int) -> Unit,
) {
    var picked by remember { mutableStateOf(false) }
    val pick: (Int) -> Unit = {
        if (!picked) {
            picked = true
            onPick(it)
        }
    }
    KitSheet(title = stringResource(R.string.k3_settings_month_start), onDismiss = onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(PillGap)) {
            KitPill(
                text = stringResource(R.string.k3_settings_month_first),
                onClick = { pick(1) },
                size = KitPillSize.Choice,
                selected = startDay == 1,
            )
            KitPill(
                text = stringResource(R.string.k3_common_payday),
                onClick = { pick(Payday) },
                size = KitPillSize.Choice,
                selected = startDay > 1,
            )
        }
        Spacer(Modifier.height(GridTop))
        DayGrid(startDay, pick)
        Spacer(Modifier.height(GridBottom))
    }
}

@Composable
private fun DayGrid(selected: Int, onPick: (day: Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        for (week in (1..LastDay).chunked(Weekdays)) {
            Row {
                week.forEach { day ->
                    DayNumber(day, isSelected = day == selected, onPick, Modifier.weight(1f))
                }
                repeat(Weekdays - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayNumber(
    day: Int,
    isSelected: Boolean,
    onPick: (day: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Kit.colors
    val description = stringResource(R.string.k3_settings_month_day_a11y, day)
    Box(
        modifier
            .height(DayCell)
            .selectable(
                selected = isSelected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = { onPick(day) },
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(DayCircle)
                .background(if (isSelected) colors.pri else colors.pri.copy(alpha = 0f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = day.toString(),
                style = Kit.type.style(
                    size = DaySize,
                    scale = Kit.type.kb,
                    lineHeight = DayLineHeight, // kit-ok: size of the mockup
                    weight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium, // kit-ok: size of the mockup
                    spacing = DaySpacing,
                    tabular = true,
                ).copy(color = if (isSelected) colors.onpri else colors.on),
            )
        }
    }
}

@Composable
private fun DeleteAllPopup(prompt: DeletePrompt, onEvent: (SettingsEvent) -> Unit) {
    val overlay = LocalKitOverlay.current
    val done = stringResource(R.string.k3_settings_delete_done)
    val what = prompt.thing?.let { pluralStringResource(it.count, prompt.count, prompt.count) }
    val text = when {
        what != null && prompt.hasBackup -> stringResource(R.string.k3_settings_delete_has_backup, what)
        what != null -> stringResource(R.string.k3_settings_delete_no_backup, what)
        prompt.hasBackup -> stringResource(R.string.k3_settings_delete_has_backup_empty)
        else -> stringResource(R.string.k3_settings_delete_no_backup_empty)
    }
    HoldConfirm(
        title = stringResource(R.string.k3_settings_delete_title),
        text = text,
        spoken = stringResource(
            R.string.k3_frame_cant_undo,
            stringResource(R.string.k3_settings_delete_all)
        ),
        onConfirm = {
            onEvent(SettingsEvent.DeleteAllUserData { overlay.show(KitToast(done)) })
        },
        onDismiss = { onEvent(SettingsEvent.CancelDelete) },
        item = { KitTile(TileUi.Icon(R.drawable.kit_trash), size = PopupTileSize) },
    )
}
