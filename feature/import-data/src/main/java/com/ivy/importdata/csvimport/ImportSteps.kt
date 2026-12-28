package com.ivy.importdata.csvimport

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.importdata.csv.ImportEvent
import com.ivy.importdata.csv.ImportState
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitOpens
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.model.TileUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The title of every step: "Balikin backup" keeps it also when the file cannot be read. */
@Composable
internal fun ImportBar(state: ImportState, onBack: () -> Unit, hasFailed: Boolean = false) {
    val title = when {
        state.isBackup -> R.string.k3_common_restore_backup
        hasFailed -> R.string.k3_import_failed_title
        else -> R.string.k3_common_import_data
    }
    KitBar(title = stringResource(title), onBack = onBack)
}

private val apps = ImportType.entries.filter { it != ImportType.IVY }

@OptIn(ExperimentalStdlibApi::class)
@Composable
internal fun SourcePage(
    state: ImportState,
    scroll: LazyListState,
    actions: ImportActions,
    onEvent: (ImportEvent) -> Unit,
) {
    KitPage(bar = { ImportBar(state, actions.onBack) }, scroll = scroll) {
        item {
            KitRow(
                title = stringResource(R.string.k3_common_csv_file),
                tile = { PlainTile(R.drawable.kit_import) },
                opens = KitOpens.Page,
                onClick = actions.onPickFile,
            )
        }
        item {
            KitRow(
                title = stringResource(R.string.k3_restore_source),
                tile = { PlainTile(R.drawable.kit_shield) },
                opens = KitOpens.Page,
                onClick = { onEvent(ImportEvent.PickBackupSource) },
            )
        }
        state.undo?.let { undo ->
            item {
                KitRow(
                    title = stringResource(
                        if (undo.isBackup) R.string.k3_restore_undo_short else R.string.k3_import_undo_row
                    ),
                    tile = { PlainTile(R.drawable.kit_undo) },
                    value = undo.count.toString(),
                    onClick = { onEvent(ImportEvent.AskUndo) },
                )
            }
        }
        item { DayHeader(stringResource(R.string.k3_import_other_apps)) }
        items(apps) { app ->
            val name = app.listName()
            KitRow(
                title = name,
                tile = { KitTile(TileUi.Letter(name.take(1), isPlain = true)) },
                opens = KitOpens.Page,
                onClick = { onEvent(ImportEvent.PickApp(app)) },
            )
        }
    }
}

/** A step of "how to get the file": the title and, below it, a detail. */
internal data class HowStep(val title: Int, val detail: Int?)

private data class Article(val label: Int, val url: String)

private fun step(title: Int, detail: Int? = null): HowStep = HowStep(title, detail)

private fun stepsOf(app: ImportType?): List<HowStep> {
    if (app == null) {
        return listOf(
            step(R.string.k3_restore_step_make, R.string.k3_restore_step_make_text),
            step(R.string.k3_restore_step_pick),
        )
    }
    val export = when (app) {
        ImportType.MONEY_MANAGER -> listOf(
            step(R.string.k3_import_step_export_excel),
            step(R.string.k3_import_step_convert, R.string.k3_import_step_convert_text),
        )

        ImportType.SPENDEE -> listOf(
            step(R.string.k3_import_step_export_csv),
            step(R.string.k3_import_step_email),
            step(R.string.k3_import_step_download, R.string.k3_import_step_download_text),
        )

        ImportType.MONEFY -> listOf(
            step(R.string.k3_import_step_export_file, R.string.k3_import_step_export_file_text)
        )

        ImportType.FINANCISTO -> listOf(
            step(R.string.k3_import_step_export_csv, R.string.k3_import_step_standard_text)
        )

        else -> listOf(step(R.string.k3_import_step_export_csv))
    }
    return export + step(R.string.k3_import_step_pick)
}

private fun articleOf(app: ImportType?): Article? = when (app) {
    ImportType.MONEY_MANAGER -> Article(
        R.string.k3_import_converter,
        "https://www.zamzar.com/converters/document/xls-to-csv/",
    )

    ImportType.WALLET_BY_BUDGET_BAKERS -> Article(
        R.string.k3_import_article,
        "https://support.budgetbakers.com/hc/en-us/articles/209753325-How-to-EXPORT-transactions-from-Wallet",
    )

    ImportType.SPENDEE -> Article(
        R.string.k3_import_article,
        "https://help.spendee.com/article/137-export-transactions",
    )

    ImportType.FORTUNE_CITY -> Article(
        R.string.k3_import_article,
        "https://fourdesire.helpshift.com/hc/en/5-fortune-city/faq/242-can-i-export-my-fortune-city-records/",
    )

    else -> null
}

private val HeadTile = 72.dp
private val HeadShape = RoundedCornerShape(21.dp)
private val HeadIcon = 40.dp
private val HeadTop = 14.dp
private val HeadBottom = 26.dp
private val HeadGap = 14.dp
private val RowHeight = 54.dp
private val PaperGap = 16.dp
private const val LetterSize = 31
private const val LetterSpacing = -.03f

@OptIn(ExperimentalStdlibApi::class)
@Composable
internal fun HowPage(state: ImportState, scroll: LazyListState, actions: ImportActions) {
    val app = state.app.takeUnless { state.isBackup }
    val article = articleOf(app)
    KitPage(
        bar = { ImportBar(state, actions.onBack) },
        scroll = scroll,
        bottom = { KitButton(stringResource(R.string.k3_import_pick), onClick = actions.onPickFile) },
    ) {
        item { Head(app) }
        item { StepsPaper(stepsOf(app).toImmutableList()) }
        item { Spacer(Modifier.height(PaperGap)) }
        article?.let {
            item {
                KitRow(
                    title = stringResource(it.label),
                    opens = KitOpens.Page,
                    minHeight = RowHeight,
                    onClick = { actions.onOpenUrl(it.url) },
                )
            }
        }
        app?.appId()?.let { id ->
            item {
                KitRow(
                    title = stringResource(R.string.k3_import_play),
                    opens = KitOpens.Page,
                    minHeight = RowHeight,
                    onClick = { actions.onOpenStore(id) },
                )
            }
        }
    }
}

/** The mark of the app, or the shield of a backup, above its name. */
@Composable
private fun Head(app: ImportType?) {
    val name = app?.listName() ?: stringResource(R.string.k3_restore_source)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = HeadTop, bottom = HeadBottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(HeadTile)
                .background(Kit.colors.sf, HeadShape),
            contentAlignment = Alignment.Center,
        ) {
            if (app == null) {
                Image(
                    painter = painterResource(R.drawable.kit_shield),
                    contentDescription = null,
                    modifier = Modifier.size(HeadIcon),
                    colorFilter = ColorFilter.tint(Kit.colors.on),
                )
            } else {
                BasicText(
                    name.take(1),
                    style = Kit.type.style(
                        LetterSize,
                        1f,
                        1f,
                        checkNotNull(Kit.type.headline.fontWeight),
                        LetterSpacing,
                    ).copy(color = Kit.colors.on),
                )
            }
        }
        Spacer(Modifier.height(HeadGap))
        BasicText(name, style = Kit.type.headline.copy(color = Kit.colors.on, textAlign = TextAlign.Center))
    }
}

private val NarrowWindow = 380.dp
private val StepGap = 15.dp
private val DetailGap = 4.dp
private const val NumberBase = 12
private const val NumberGrows = 16
private const val DetailSize = 14.5f
private const val TitleSize = 16
private const val TitleLine = 1.32f
private const val TitleSpacing = -.02f
private const val DetailLine = 1.3f
private const val DetailSpacing = -.016f

@Composable
private fun StepsPaper(steps: ImmutableList<HowStep>) {
    val isNarrow = Kit.window.size.width <= NarrowWindow
    val line = Kit.colors.ln
    val number = (NumberBase + NumberGrows * Kit.type.k).dp
    val title = Kit.type
        .style(TitleSize, Kit.type.k, TitleLine, checkNotNull(Kit.type.row.fontWeight), TitleSpacing)
        .copy(color = Kit.colors.on)
    val detail = Kit.type
        .style(DetailSize, Kit.type.k, DetailLine, checkNotNull(Kit.type.para.fontWeight), DetailSpacing)
        .copy(color = Kit.colors.on2)
    Column(
        Modifier
            .fillMaxWidth()
            .kitDrops(Kit.shadow.lift, KitRadius.Paper)
            .clip(KitRadius.Paper)
            .background(Kit.colors.paper)
            .padding(horizontal = if (isNarrow) 16.dp else 20.dp, vertical = if (isNarrow) 6.dp else 8.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        steps.forEachIndexed { index, step ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        if (index > 0) drawLine(line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
                    }
                    .padding(vertical = StepGap),
            ) {
                BasicText(
                    (index + 1).toString(),
                    modifier = Modifier.width(number),
                    style = Kit.type.row.copy(color = Kit.colors.on2),
                )
                Column {
                    BasicText(
                        stringResource(step.title),
                        style = title,
                    )
                    step.detail?.let {
                        BasicText(
                            stringResource(it),
                            modifier = Modifier.padding(top = DetailGap),
                            style = detail,
                        )
                    }
                }
            }
        }
    }
}

/** Plural labels of the big numbers. */
@Composable
internal fun countLabel(plural: Int, count: Int): String = pluralStringResource(plural, count, count)
