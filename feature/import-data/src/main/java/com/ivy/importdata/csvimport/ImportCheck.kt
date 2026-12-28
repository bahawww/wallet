package com.ivy.importdata.csvimport

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.importdata.csv.CheckUi
import com.ivy.importdata.csv.DetailKind
import com.ivy.importdata.csv.DetailUi
import com.ivy.importdata.csv.FieldUi
import com.ivy.importdata.csv.ImportEvent
import com.ivy.importdata.csv.ImportField
import com.ivy.importdata.csv.ImportState
import com.ivy.importdata.csv.ImportStep
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.kitTween
import kotlinx.collections.immutable.ImmutableList

private val PillGap = 20.dp
private val NumberBottom = 16.dp
private val PaperToRows = 26.dp
private val PaperToDetails = 20.dp
private val SkeletonPaper = 180.dp
private val ChipShape = RoundedCornerShape(14.dp)
private val RequiredHeight = 54.dp
private const val Faded = .45f
private const val BackFaded = .25f

@Composable
internal fun fieldName(field: ImportField): String = stringResource(
    when (field) {
        ImportField.Amount -> R.string.k3_common_amount
        ImportField.Type -> R.string.k3_common_type
        ImportField.Date -> R.string.k3_common_date
        ImportField.Account -> R.string.k3_common_account
        ImportField.ToAccount -> R.string.k3_import_field_to_account
        ImportField.Received -> R.string.k3_import_field_received
        ImportField.ToCurrency -> R.string.k3_import_field_to_currency
        ImportField.Title -> R.string.k3_common_name
        ImportField.Category -> R.string.k3_common_category
        ImportField.Note -> R.string.k3_common_note
        ImportField.Currency -> R.string.k3_import_field_currency
    }
)

/** A count in the place of the big number: never money, so Hide saldo leaves it. */
@Composable
internal fun BigCount(count: Int?, label: String, bottom: Dp? = null) {
    CompositionLocalProvider(LocalAmountsHidden provides false) {
        if (bottom == null) {
            BigNumber(count?.toDouble(), label, currency = "IDR", unit = BigUnit.None)
        } else {
            BigNumber(count?.toDouble(), label, currency = "IDR", unit = BigUnit.None, bottom = bottom)
        }
    }
}

@Composable
internal fun CheckPage(
    state: ImportState,
    scroll: LazyListState,
    actions: ImportActions,
    onEvent: (ImportEvent) -> Unit,
) {
    val isRunning = state.step == ImportStep.Running
    val check = state.check
    LaunchedEffect(isRunning) {
        if (isRunning) scroll.animateScrollToItem(0)
    }
    LaunchedEffect(state.missing) {
        val missing = state.missing
        if (missing != null) scroll.animateScrollToItem(FirstFieldItem + missing.ordinal - 1)
    }
    KitPage(
        bar = { CheckBar(state, actions.onBack) },
        scroll = scroll,
        bottom = check?.let {
            @Composable {
                CheckButton(state, onEvent)
            }
        },
    ) {
        if (check == null) {
            reading(state)
        } else {
            paper(state, check, actions.onPickFile)
            if (state.isBackup) {
                backupDetails(check.details, isRunning, onEvent)
            } else {
                fields(check.fields, isRunning, onEvent)
            }
        }
    }
}

/** While the import runs, Kembali is only drawn: nothing can stop it. */
@Composable
private fun CheckBar(state: ImportState, onBack: () -> Unit) {
    if (state.step != ImportStep.Running) {
        ImportBar(state, onBack)
        return
    }
    KitBar(
        title = stringResource(
            if (state.isBackup) R.string.k3_common_restore_backup else R.string.k3_common_import_data
        ),
        left = {
            Box(
                Modifier
                    .size(KitSize.Touch)
                    .alpha(BackFaded),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.Image(
                    painter = painterResource(R.drawable.kit_left),
                    contentDescription = null,
                    modifier = Modifier.size(KitSize.Icon),
                    colorFilter = ColorFilter.tint(Kit.colors.on),
                )
            }
        },
    )
}

@Composable
private fun CheckButton(state: ImportState, onEvent: (ImportEvent) -> Unit) {
    if (state.step == ImportStep.Running) {
        RunningLine(state.progress)
    } else {
        KitButton(
            text = stringResource(if (state.isBackup) R.string.k3_restore_action else R.string.k3_common_import),
            onClick = { onEvent(ImportEvent.Import) },
        )
    }
}

private val LineWidth = 200.dp
private val LineHeight = 3.dp
private val LineShape = RoundedCornerShape(2.dp)

/** In the place of the button. It only fills up, also between two reports of the importer. */
@Composable
private fun RunningLine(progress: Float) {
    val shown = remember { Animatable(progress) }
    val tween = kitTween<Float>(LineMillis)
    LaunchedEffect(progress) { shown.animateTo(progress, tween) }
    val description = stringResource(R.string.k3_import_running)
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
                .drawBehind { drawRect(fill, size = Size(size.width * shown.value, size.height)) }
        )
    }
}

private const val LineMillis = 260

/** A large file is still being read. */
private fun LazyListScope.reading(state: ImportState) {
    item {
        Skeleton {
            BigCount(null, stringResource(R.string.k3_common_loading))
            if (state.fileName.isNotEmpty()) SkeletonBox(LineWidth, SkeletonPaper)
        }
    }
}

private fun LazyListScope.paper(state: ImportState, check: CheckUi, onPickFile: () -> Unit) {
    val isRunning = state.step == ImportStep.Running
    item {
        val count = if (isRunning) (check.count * state.progress).toInt() else check.count
        val plural = if (state.isBackup) R.plurals.k3_restore_transactions else R.plurals.k3_import_rows
        BigCount(count, countLabel(plural, count), bottom = NumberBottom)
    }
    item {
        val spoken = stringResource(R.string.k3_import_a11y_file, state.fileName)
        Box(
            Modifier
                .fillMaxWidth()
                .hiddenWhile(isRunning)
                .padding(bottom = PillGap),
            contentAlignment = Alignment.Center,
        ) {
            KitPill(
                text = state.fileName,
                onClick = onPickFile,
                endIcon = R.drawable.kit_down,
                name = spoken,
                enabled = !isRunning,
            )
        }
    }
    if (check.count > 0) {
        item {
            PaperTable(
                header = if (state.isBackup) backupHeader() else check.header,
                rows = check.rows,
                rightAligned = check.rightAligned,
                marked = state.markedColumn,
                modifier = if (isRunning) Modifier.alpha(Faded) else Modifier,
            )
        }
    }
}

/** Keeps its place, but is neither seen nor read. */
private fun Modifier.hiddenWhile(isHidden: Boolean): Modifier =
    if (isHidden) alpha(0f).clearAndSetSemantics { } else this

@Composable
private fun backupHeader(): ImmutableList<String> {
    val names = listOf(
        R.string.k3_common_date,
        R.string.k3_common_name,
        R.string.k3_common_amount,
        R.string.k3_common_type,
        R.string.k3_common_account,
        R.string.k3_common_to,
        R.string.k3_common_category,
        R.string.k3_common_note,
    ).map { stringResource(it) }
    return kotlinx.collections.immutable.persistentListOf<String>().addAll(names)
}

// The number, the pill and the paper, then the title of the required rows
private const val FirstFieldItem = 4

private fun LazyListScope.fields(fields: ImmutableList<FieldUi>, isRunning: Boolean, onEvent: (ImportEvent) -> Unit) {
    fields.forEach { field ->
        val title = when (field.field) {
            ImportField.Amount -> R.string.k3_import_required
            ImportField.ToAccount -> R.string.k3_common_transfer
            ImportField.Title -> R.string.k3_import_optional
            else -> null
        }
        title?.let {
            item(key = "title-$it") {
                val modifier = Modifier.hiddenWhile(isRunning)
                if (it == R.string.k3_import_required) {
                    DayHeader(stringResource(it), modifier, top = PaperToRows)
                } else {
                    DayHeader(stringResource(it), modifier)
                }
            }
        }
        item(key = field.field.name) {
            Box(Modifier.hiddenWhile(isRunning)) {
                FieldRow(field) { onEvent(ImportEvent.OpenField(field.field)) }
            }
        }
    }
}

@Composable
private fun FieldRow(field: FieldUi, onClick: () -> Unit) {
    val name = fieldName(field.field)
    val value = if (field.isMinus) stringResource(R.string.k3_import_minus) else field.value
    if (field.field.isRequired && !field.isMatched) {
        KitRow(
            title = name,
            isQuiet = true,
            minHeight = RequiredHeight,
            end = { Chip(stringResource(R.string.k3_import_choose_column)) },
            onClick = onClick,
        )
    } else {
        DetailRow(name, value, empty = stringResource(R.string.k3_common_none), onClick = onClick)
    }
}

@Composable
private fun Chip(text: String) {
    BasicText(
        text = text,
        modifier = Modifier
            .background(Kit.colors.sf, ChipShape)
            .padding(horizontal = 11.dp, vertical = 4.dp),
        style = Kit.type.pill.copy(color = Kit.colors.on),
    )
}

private fun LazyListScope.backupDetails(
    details: ImmutableList<DetailUi>,
    isRunning: Boolean,
    onEvent: (ImportEvent) -> Unit,
) {
    item { Spacer(Modifier.height(PaperToDetails)) }
    details.forEach { detail ->
        item(key = detail.kind.name) {
            Box(Modifier.hiddenWhile(isRunning)) {
                DetailRow(detailName(detail.kind, isBackup = true), detail.count.toString()) {
                    onEvent(ImportEvent.OpenList(detail.kind))
                }
            }
        }
    }
}

@Composable
internal fun detailName(kind: DetailKind, isBackup: Boolean): String = stringResource(
    when (kind) {
        DetailKind.Accounts -> if (isBackup) R.string.k3_common_accounts else R.string.k3_common_new_account
        DetailKind.Categories -> if (isBackup) R.string.k3_common_categories else R.string.k3_common_new_category
        DetailKind.Bills -> R.string.k3_common_subscriptions
        DetailKind.Skipped -> R.string.k3_common_skipped
        DetailKind.Unread -> R.string.k3_import_unread
        DetailKind.Columns -> R.string.k3_import_columns
    }
)
