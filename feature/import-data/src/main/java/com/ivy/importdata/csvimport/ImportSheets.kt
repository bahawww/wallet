package com.ivy.importdata.csvimport

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.importdata.csv.DateMetadata
import com.ivy.importdata.csv.DetailKind
import com.ivy.importdata.csv.FieldSheetUi
import com.ivy.importdata.csv.ImportEvent
import com.ivy.importdata.csv.ImportField
import com.ivy.importdata.csv.ImportPopup
import com.ivy.importdata.csv.ImportSheet
import com.ivy.importdata.csv.ImportState
import com.ivy.importdata.csv.ListsUi
import com.ivy.importdata.csv.NamedUi
import com.ivy.importdata.csv.UnreadUi
import com.ivy.importdata.csv.WordUi
import com.ivy.legacy.domain.deprecated.logic.csv.FailReason
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.component.TxRow
import com.ivy.ui.kit.component.kitPressRow
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.model.TileUi

private val OptionHeight = 52.dp
private val ButtonTrim = 4.dp
private val CheckBox = 24.dp
private val SampleGap = 12.dp
private val CheckGap = 14.dp
private val SettingGap = 14.dp
private val WordRowHeight = 50.dp
private val CountWidth = 24.dp
private val AccountHeight = 60.dp
private val PopupTile = 60.dp
private const val SampleWidth = .56f
private const val WordMax = 20
private const val Disabled = .35f
private const val MultiplierCap = 4.2f
private val Multipliers = listOf(-100, -10, 1, 10, 100)

@Composable
internal fun ImportSheets(state: ImportState, onEvent: (ImportEvent) -> Unit) {
    when (val sheet = state.sheet) {
        is ImportSheet.Field -> FieldSheet(sheet.value, onEvent)
        is ImportSheet.Names -> NamesSheet(sheet.kind, state.lists, state.isBackup, onEvent)
        null -> Unit
    }
    state.popup?.let { Popup(it, onEvent) }
}

@Composable
private fun Popup(popup: ImportPopup, onEvent: (ImportEvent) -> Unit) {
    val dismiss = { onEvent(ImportEvent.DismissPopup) }
    val confirm = { onEvent(ImportEvent.ConfirmPopup) }
    when (popup) {
        ImportPopup.Restore -> ConfirmPopup(
            title = stringResource(R.string.k3_restore_confirm_title),
            text = stringResource(R.string.k3_restore_confirm_text),
            confirm = stringResource(R.string.k3_restore_action),
            onConfirm = confirm,
            onDismiss = dismiss,
            item = { KitTile(TileUi.Plain(R.drawable.kit_shield), size = PopupTile) },
        )

        is ImportPopup.Undo -> ConfirmPopup(
            title = stringResource(
                if (popup.isBackup) R.string.k3_restore_undo_title else R.string.k3_import_undo_title
            ),
            text = if (popup.count == 0) {
                null
            } else {
                pluralStringResource(R.plurals.k3_import_undo_text, popup.count, popup.count)
            },
            cancel = stringResource(R.string.k3_import_undo_keep),
            confirm = stringResource(R.string.k3_common_undo),
            onConfirm = confirm,
            onDismiss = dismiss,
            item = { KitTile(TileUi.Plain(R.drawable.kit_import), size = PopupTile) },
        )
    }
}

@Composable
private fun FieldSheet(sheet: FieldSheetUi, onEvent: (ImportEvent) -> Unit) {
    val name = fieldName(sheet.field)
    val group = stringResource(R.string.k3_import_a11y_column, name)
    // A row with settings stays open until "Oke"
    val hasSettings = sheet.multiplier != null || sheet.dateOrder != null || sheet.words.isNotEmpty()
    val ok = stringResource(R.string.k3_import_ok)
    KitSheet(
        title = name,
        onDismiss = { onEvent(ImportEvent.CloseSheet) },
        button = if (hasSettings) {
            { KitButton(ok, onClick = { onEvent(ImportEvent.CloseSheet) }, modifier = Modifier.closer(ButtonTrim)) }
        } else {
            null
        },
    ) {
        Column(Modifier.semantics { contentDescription = group }) {
            if (sheet.field == ImportField.Type) {
                Option(stringResource(R.string.k3_import_minus), null, sheet.isMinus) {
                    onEvent(ImportEvent.PickMinus)
                }
            } else if (!sheet.field.isRequired) {
                Option(stringResource(R.string.k3_common_none), null, sheet.selected == null) {
                    onEvent(ImportEvent.PickColumn(null))
                }
            }
            sheet.options.forEachIndexed { index, option ->
                Option(option.name, option.sample, sheet.selected == index) {
                    onEvent(ImportEvent.PickColumn(index))
                }
            }
        }
        Settings(sheet, onEvent)
    }
}

/** The settings stand 14 above the button, a little closer than the content of other sheets. */
private fun Modifier.closer(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height - by.roundToPx()) { placeable.place(0, -by.roundToPx()) }
}

@Composable
private fun Settings(sheet: FieldSheetUi, onEvent: (ImportEvent) -> Unit) {
    Column {
        sheet.multiplier?.let { multiplier ->
            Segmented(
                items = listOf("÷100", "÷10", stringResource(R.string.k3_import_as_is), "×10", "×100"),
                selected = Multipliers.indexOf(multiplier),
                onSelect = { onEvent(ImportEvent.Multiplier(Multipliers[it])) },
                modifier = Modifier.padding(top = SettingGap),
                description = stringResource(R.string.k3_import_multiplier),
                cap = MultiplierCap,
            )
        }
        sheet.dateOrder?.let { order ->
            Segmented(
                items = listOf(
                    stringResource(R.string.k3_import_day_first),
                    stringResource(R.string.k3_import_month_first),
                ),
                selected = if (order == DateMetadata.DateFirst) 0 else 1,
                onSelect = {
                    onEvent(ImportEvent.DateOrder(if (it == 0) DateMetadata.DateFirst else DateMetadata.MonthFirst))
                },
                modifier = Modifier.padding(top = SettingGap),
                description = stringResource(R.string.k3_import_date_order),
            )
        }
        if (sheet.words.isNotEmpty()) {
            Words(sheet, onEvent)
        }
        if (sheet.field == ImportField.Account && sheet.accounts.isNotEmpty()) {
            DayHeader(stringResource(R.string.k3_import_one_account))
            sheet.accounts.forEach { account ->
                val isChosen = account.id == sheet.accountId
                KitRow(
                    title = account.name,
                    tile = { KitTile(account.tile) },
                    minHeight = AccountHeight,
                    end = { Check(isChosen) },
                    onClick = { onEvent(ImportEvent.PickAccount(account.id)) },
                )
            }
        }
    }
}

@Composable
private fun Check(isShown: Boolean) {
    Box(Modifier.size(CheckBox)) {
        if (isShown) {
            Image(
                painter = painterResource(R.drawable.kit_check),
                contentDescription = null,
                modifier = Modifier.size(CheckBox),
                colorFilter = ColorFilter.tint(Kit.colors.on),
            )
        }
    }
}

@Composable
private fun Option(name: String, sample: String?, isChosen: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val maxSample = (LocalConfiguration.current.screenWidthDp * SampleWidth).dp
    Row(
        Modifier
            .fillMaxWidth()
            .kitPressRow(interaction)
            .clickable(interaction, indication = null, onClick = onClick)
            .semantics { selected = isChosen }
            .heightIn(min = OptionHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(name, Modifier.weight(1f), style = Kit.type.row.copy(color = Kit.colors.on))
        sample?.let {
            BasicText(
                text = it,
                modifier = Modifier
                    .padding(start = SampleGap)
                    .widthIn(max = maxSample),
                style = Kit.type.label.copy(
                    color = Kit.colors.on2,
                    textAlign = TextAlign.End,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(CheckGap))
        Check(isChosen)
    }
}

/** The word of each type, and how many rows it reads. It needs a column. */
@Composable
private fun Words(sheet: FieldSheetUi, onEvent: (ImportEvent) -> Unit) {
    val isEnabled = sheet.selected != null
    Column(
        Modifier
            .padding(top = SettingGap)
            .alpha(if (isEnabled) 1f else Disabled)
    ) {
        sheet.words.forEachIndexed { index, word ->
            WordRow(word, isEnabled, hasLine = index > 0) { onEvent(ImportEvent.Word(word.type, it)) }
        }
    }
}

@Composable
private fun WordRow(word: WordUi, isEnabled: Boolean, hasLine: Boolean, onChange: (String) -> Unit) {
    val name = stringResource(
        when (word.type) {
            TransactionType.INCOME -> R.string.k3_common_income
            TransactionType.EXPENSE -> R.string.k3_common_expense
            TransactionType.TRANSFER -> R.string.k3_common_transfer
        }
    )
    val spoken = stringResource(R.string.k3_import_word_a11y, name)
    var text by rememberSaveable(word.type) { mutableStateOf(word.word) }
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()
    val line = Kit.colors.ln
    val style = Kit.type.row.copy(color = Kit.colors.on, textAlign = TextAlign.End)
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind { if (hasLine) drawLine(line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .height(WordRowHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(name, style = Kit.type.body.copy(color = if (isFocused) Kit.colors.on else Kit.colors.on2))
        BasicTextField(
            value = text,
            onValueChange = {
                text = it.take(WordMax)
                onChange(text)
            },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = KitSize.Touch)
                .padding(start = SampleGap)
                .semantics { contentDescription = spoken },
            enabled = isEnabled,
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(Kit.colors.on),
            interactionSource = interaction,
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterEnd) {
                    if (text.isEmpty()) {
                        BasicText(
                            stringResource(R.string.k3_import_word_hint),
                            style = style.copy(color = Kit.colors.on2),
                        )
                    }
                    field()
                }
            },
        )
        BasicText(
            text = if (word.count == 0) "" else word.count.toString(),
            modifier = Modifier
                .padding(start = SampleGap)
                .widthIn(min = CountWidth),
            style = Kit.type.body.copy(color = Kit.colors.on2, textAlign = TextAlign.End),
        )
    }
}

@Composable
private fun NamesSheet(kind: DetailKind, lists: ListsUi, isBackup: Boolean, onEvent: (ImportEvent) -> Unit) {
    KitSheet(title = detailName(kind, isBackup), onDismiss = { onEvent(ImportEvent.CloseSheet) }) {
        when (kind) {
            DetailKind.Accounts -> lists.accounts.forEach { Named(it) }
            DetailKind.Categories -> lists.categories.forEach { Named(it) }
            DetailKind.Bills -> lists.bills.forEach { Named(it) }
            DetailKind.Skipped -> {
                val note = stringResource(R.string.k3_import_exists)
                lists.skipped.forEach { TxRow(it, onClick = null, note = note) }
            }

            DetailKind.Unread -> lists.unread.forEach { Unread(it) }
            DetailKind.Columns -> Unit
        }
    }
}

@Composable
private fun Named(row: NamedUi) {
    KitRow(
        title = row.name,
        tile = { KitTile(row.tile) },
        value = row.amount?.let { money(it, row.currency) },
    )
}

@Composable
private fun Unread(row: UnreadUi) {
    val reason = when (row.reason) {
        FailReason.Amount -> stringResource(R.string.k3_import_row_amount)
        FailReason.Date -> stringResource(R.string.k3_import_row_date, row.date)
        FailReason.Type -> stringResource(R.string.k3_import_row_type)
        else -> stringResource(R.string.k3_import_row_account)
    }
    KitRow(
        title = row.name,
        subtitle = reason,
        tile = {
            Box(Modifier.width(KitSize.Tile), contentAlignment = Alignment.Center) {
                BasicText(row.line.toString(), style = Kit.type.body.copy(color = Kit.colors.on2))
            }
        },
    )
}
