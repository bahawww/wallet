package com.ivy.importdata.csvimport

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.importdata.csv.DetailKind
import com.ivy.importdata.csv.ImportError
import com.ivy.importdata.csv.ImportEvent
import com.ivy.importdata.csv.ImportState
import com.ivy.importdata.csv.ResultUi
import com.ivy.legacy.domain.deprecated.logic.csv.FailReason
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.frame.KitPage

private val UndoGap = 18.dp
private val ErrorTop = 120.dp
private val ErrorTile = 72.dp
private val ErrorShape = RoundedCornerShape(21.dp)
private val ErrorIcon = 40.dp
private val ErrorTitleGap = 14.dp
private val ErrorTextGap = 6.dp

@Composable
internal fun ResultPage(
    state: ImportState,
    scroll: LazyListState,
    actions: ImportActions,
    onEvent: (ImportEvent) -> Unit,
) {
    val result = state.result ?: return
    val hasFailed = result.error != null || result.isRejected
    KitPage(
        bar = { ImportBar(state, actions.onBack, hasFailed) },
        scroll = scroll,
        bottom = {
            KitButton(
                text = stringResource(if (hasFailed) R.string.k3_import_pick_other else R.string.k3_import_see),
                onClick = if (hasFailed) actions.onPickFile else actions.onSee,
            )
        },
    ) {
        if (result.error != null) {
            item { Unreadable(result.error) }
        } else {
            counted(state, result, onEvent)
        }
    }
}

private fun LazyListScope.counted(state: ImportState, result: ResultUi, onEvent: (ImportEvent) -> Unit) {
    item { BigCount(result.number, resultLabel(state.isBackup, result)) }
    result.details.forEach { detail ->
        item(key = detail.kind.name) {
            val count = detail.count
            DetailRow(
                label = detailName(detail.kind, state.isBackup),
                value = count?.toString() ?: stringResource(R.string.k3_import_set_manually),
            ) {
                onEvent(
                    if (detail.kind == DetailKind.Columns) {
                        ImportEvent.AdjustColumns
                    } else {
                        ImportEvent.OpenList(detail.kind)
                    }
                )
            }
        }
    }
    if (result.canUndo) {
        item { Spacer(Modifier.height(UndoGap)) }
        item {
            KitRow(
                title = stringResource(
                    if (state.isBackup) R.string.k3_restore_undo_row else R.string.k3_import_undo_row
                ),
                isQuiet = true,
                onClick = { onEvent(ImportEvent.AskUndo) },
            )
        }
    }
}

@Composable
private fun resultLabel(isBackup: Boolean, result: ResultUi): String {
    if (result.isRejected) {
        val plural = when (result.reason) {
            FailReason.Amount -> R.plurals.k3_import_failed_amount
            FailReason.Date -> R.plurals.k3_import_failed_date
            FailReason.Type -> R.plurals.k3_import_failed_type
            FailReason.Account -> R.plurals.k3_import_failed_account
            else -> R.plurals.k3_import_failed_of
        }
        return countLabel(plural, result.total)
    }
    return countLabel(if (isBackup) R.plurals.k3_restore_done else R.plurals.k3_import_done, result.number)
}

/** The file gave nothing at all. */
@Composable
private fun Unreadable(error: ImportError) {
    val text = when (error) {
        ImportError.NotCsv -> R.string.k3_import_not_csv
        ImportError.Photo -> R.string.k3_import_is_photo
        ImportError.Empty -> R.string.k3_import_empty_file
        ImportError.NotBackup -> R.string.k3_restore_not_backup
        ImportError.Failed -> null
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = ErrorTop),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(ErrorTile)
                .background(Kit.colors.sf, ErrorShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.kit_x),
                contentDescription = null,
                modifier = Modifier.size(ErrorIcon),
                colorFilter = ColorFilter.tint(Kit.colors.on),
            )
        }
        Spacer(Modifier.height(ErrorTitleGap))
        BasicText(
            stringResource(R.string.k3_import_unreadable),
            style = Kit.type.headline.copy(color = Kit.colors.on, textAlign = TextAlign.Center),
        )
        text?.let {
            Spacer(Modifier.height(ErrorTextGap))
            BasicText(
                stringResource(it),
                style = Kit.type.body.copy(color = Kit.colors.on2, textAlign = TextAlign.Center),
            )
        }
    }
}
