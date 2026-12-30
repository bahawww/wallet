package com.ivy.reports

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.isPaneSelected
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.LocalInsightEnter
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.PrinterReceipt
import com.ivy.ui.kit.benda.ReceiptDayTotal
import com.ivy.ui.kit.benda.ReceiptFoldHead
import com.ivy.ui.kit.benda.ReceiptRow
import com.ivy.ui.kit.benda.ReceiptText
import com.ivy.ui.kit.benda.ReceiptTotals
import com.ivy.ui.kit.benda.receiptDash
import com.ivy.ui.kit.benda.receiptDots
import com.ivy.ui.kit.benda.receiptPadding
import com.ivy.ui.kit.benda.receiptPaper
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.kitCurrencyName
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.kitScreenSize
import com.ivy.ui.kit.frame.paneMark
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitBillDay
import com.ivy.ui.kit.kitTween
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as MonthStyle
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// The new receipt comes out over the old one, 05b
private const val OutMillis = 560
private const val FadeMillis = 260
private const val FadeDelay = 60

// A slip that opens
private const val UnfoldMillis = 420
private const val ArrowMillis = 300
private const val Folded = -72f
private const val Middle = .5f
private const val FoldedAlpha = .2f
private const val Eye = 700f
private const val PointsPerInch = 72f
private const val HalfTurn = 180f

// The paper that waits for the first report
private const val LoadingWait = 250L
private const val LoadingInside = .12f
private const val LoadingLines = 5
private val TotalsAbove = (-2).dp
private val LoadingLine = 34.dp
private val LoadingBar = 8.dp

private val PaperTop = 20.dp
private val PaperBottom = 26.dp

/** What a tap on the paper does. */
@Immutable
internal class PaperActions(
    val onEvent: (ReportScreenEvent) -> Unit,
    val onRow: (ReportRow) -> Unit,
    val onSkipAll: () -> Unit,
)

/** The paper of one report while the next one comes out over it. */
@Stable
internal class PaperTurn(val old: ReportScreenState?) {
    val hidden = Animatable(if (old == null) 0f else 1f)
    val oldAlpha = Animatable(1f)
    var isDone by mutableStateOf(old == null)
}

private class LastShown(var state: ReportScreenState)

/** A turn for each new receipt. Coming back to the page is none. */
@Composable
internal fun rememberPaperTurn(state: ReportScreenState): PaperTurn {
    val calm = Kit.calm
    val last = remember { LastShown(state) }
    val turn = remember(state.receipt) {
        PaperTurn(last.state.takeIf { !calm && it.receipt != state.receipt })
    }
    SideEffect { last.state = state }
    LaunchedEffect(turn) {
        if (turn.isDone) return@LaunchedEffect
        launch { turn.oldAlpha.animateTo(0f, tween(FadeMillis, FadeDelay, KitCurve.Out)) } // kit-ok: 05b
        turn.hidden.animateTo(0f, kitTween(OutMillis))
        turn.isDone = true
    }
    return turn
}

@Composable
internal fun ReportPaper(
    state: ReportScreenState,
    turn: PaperTurn,
    screenWidth: Float,
    isFiltered: Boolean,
    actions: PaperActions,
    grows: Boolean = false,
) {
    val ink = PaperInk.of(Kit.colors.isDark)
    if (state.loading) {
        LoadingPaper(ink, screenWidth)
        return
    }
    val old = turn.old.takeIf { !turn.isDone }
    PrinterReceipt(
        ink = ink,
        screenWidth = screenWidth,
        hidden = { turn.hidden.value },
        old = old?.let { shown -> { Paper(shown, ink, screenWidth, isFiltered, actions) } },
        oldAlpha = { turn.oldAlpha.value },
    ) {
        Paper(state, ink, screenWidth, isFiltered, actions, grows && old == null)
    }
}

/** Of the window: what is above the first row, and the lowest row there is. */
private val AboveRows = 300.dp
private val LowestRow = 44.dp
private const val RowsPerFrame = 3

/** The blocks of paper of one report: the receipt or what it says instead, and the slips. */
@Composable
private fun ColumnScope.Paper(
    state: ReportScreenState,
    ink: PaperInk,
    screenWidth: Float,
    isFiltered: Boolean,
    actions: PaperActions,
    grows: Boolean = false,
) {
    val text = ReceiptText(Kit.type.paint, ink, LocalDensity.current)
    val side = receiptPadding(screenWidth).dp
    val hasSlips = state.upcomingLines.isNotEmpty() || state.overdueLines.isNotEmpty()
    when {
        state.failed -> Message(
            words = stringResource(R.string.k3_report_failed),
            ink = ink,
            side = side,
            action = stringResource(R.string.k3_common_retry),
            onAction = { actions.onEvent(ReportScreenEvent.OnRetry) },
        )

        state.lines.isNotEmpty() -> Receipt(state, ink, text, side, actions, grows)
        hasSlips -> Unit
        isFiltered && state.hasTransactions -> Message(
            words = stringResource(R.string.k3_common_not_found),
            ink = ink,
            side = side,
            action = stringResource(R.string.k3_common_clear_filter),
            onAction = { actions.onEvent(ReportScreenEvent.OnRemoveAllParts) },
        )

        else -> Message(stringResource(R.string.k3_common_no_transactions), ink, side)
    }
    if (hasSlips && !state.failed) Slips(state, ink, text, side, actions)
}

@Composable
private fun Message(
    words: String,
    ink: PaperInk,
    side: Dp,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxWidth()
            .receiptPaper(ink)
            .padding(start = side, end = side, top = 52.dp, bottom = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BasicText(words, style = Kit.type.row.copy(color = ink.on, textAlign = TextAlign.Center))
        if (action != null) KitPill(action, onAction, color = ink.sel)
    }
}

/** The rows of the first [rows] entries, with the sum of the last day when it is whole. */
private fun List<ReportLine>.first(rows: Int): ImmutableList<ReportLine> {
    var left = rows
    return takeWhile {
        if (it is ReportLine.Entry) left--
        left >= 0
    }.toImmutableList()
}

@Composable
private fun Receipt(
    state: ReportScreenState,
    ink: PaperInk,
    text: ReceiptText,
    side: Dp,
    actions: PaperActions,
    grows: Boolean,
) {
    val room = rememberRows(grows, state.shownRows)
    Column(
        Modifier
            .fillMaxWidth()
            .receiptPaper(ink)
            .padding(start = side, end = side, top = PaperTop, bottom = PaperBottom),
    ) {
        val shown = state.lines.first(minOf(state.shownRows, room))
        Lines(shown, ink, text) { actions.onRow(it) }
        if (shown.size < state.lines.size) {
            KitPill(
                text = stringResource(R.string.k3_common_show_more),
                onClick = { actions.onEvent(ReportScreenEvent.OnShowMore) },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp, bottom = 4.dp),
                color = ink.sel,
            )
        }
        ReceiptTotals(totals(state), ink, text)
    }
}

/**
 * How many rows there may be. A page that [grows] comes in with the rows that fit the window, and the
 * rest is added below it a few for each frame, after the page has stopped.
 */
@Composable
private fun rememberRows(grows: Boolean, all: Int): Int {
    val fitting = ((kitScreenSize().height - AboveRows) / LowestRow).toInt().coerceAtLeast(1)
    var rows by remember { mutableIntStateOf(if (grows) fitting else Int.MAX_VALUE) }
    val enter = LocalInsightEnter.current
    LaunchedEffect(Unit) {
        if (rows == Int.MAX_VALUE) return@LaunchedEffect
        if (enter != null) snapshotFlow { enter.progress.value }.first { it >= 1f }
        while (rows < all) {
            withFrameNanos { }
            rows += RowsPerFrame
        }
        rows = Int.MAX_VALUE
    }
    return rows
}

/** Always of all rows, not only of the ones shown. */
@Composable
private fun totals(state: ReportScreenState): List<Pair<String, String>> {
    val base = state.baseCurrency
    val last = stringResource(state.total.kind.sumLabel()) to
        money(state.total.amount, base, state.total.sign(), state.total.isIncome())
    if (state.total.kind != ReportTotal.Kind.Difference) return listOf(last)
    return listOf(
        stringResource(R.string.k3_common_income) to money(state.income, base, KitSign.Both, isIncome = true),
        stringResource(R.string.k3_common_expense) to money(-state.expenses, base, KitSign.Both),
        last,
    )
}

@Composable
private fun Lines(
    lines: ImmutableList<ReportLine>,
    ink: PaperInk,
    text: ReceiptText,
    onRow: (ReportRow) -> Unit,
) {
    lines.forEachIndexed { index, line ->
        when (line) {
            is ReportLine.MonthName -> BasicText(
                text = monthName(line.month),
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                style = text.small,
            )

            is ReportLine.Entry -> Entry(line, ink, text) { onRow(line.row) }
            is ReportLine.DayTotal -> DayTotal(line, ink, text, spaceBefore(lines.getOrNull(index + 1)))
        }
    }
}

/** What comes after the sum of a day brings its own space, except another row. */
private fun spaceBefore(next: ReportLine?): Dp = when (next) {
    is ReportLine.Entry -> 4.dp
    null -> TotalsAbove
    else -> 0.dp
}

/** "November", "Desember 2025". */
@Composable
private fun monthName(month: YearMonth): String {
    val name = month.month.getDisplayName(MonthStyle.FULL_STANDALONE, kitLocale())
    return if (month.year == kitNow().year) name else "$name ${month.year}"
}

@Composable
private fun dayName(day: LocalDate): String = kitBillDay(day, kitNow().toLocalDate(), kitLocale())

@Composable
private fun DayTotal(line: ReportLine.DayTotal, ink: PaperInk, text: ReceiptText, space: Dp) {
    val amount = money(line.amount, sign = line.sign)
    val spoken = stringResource(
        R.string.k3_report_day_total_a11y,
        dayName(line.day),
        spokenAmount(line.amount, LocalBaseCurrency.current, line.sign, amount),
    )
    Box(Modifier.clearAndSetSemantics { contentDescription = spoken }) {
        ReceiptDayTotal(amount, ink, text, space)
    }
}

/** "minus 24.000 rupiah" or "disembunyikan". */
@Composable
private fun spokenAmount(value: Double, currency: String, sign: KitSign, shown: String): String {
    if (shown == HiddenDots) return spokenMoney(shown)
    val digits = kitAmount(abs(value), currency, kitLocale(), KitSign.None)
    val unit = if (currency == "IDR") {
        stringResource(R.string.k3_common_rupiah)
    } else {
        kitCurrencyName(currency)
    }
    val number = "$digits $unit"
    return when {
        sign == KitSign.None || value == 0.0 -> number
        value < 0 -> stringResource(R.string.k3_common_a11y_minus, number)
        else -> "+$number"
    }
}

@Composable
private fun Entry(line: ReportLine.Entry, ink: PaperInk, text: ReceiptText, onClick: () -> Unit) {
    val row = line.row
    val transfer = stringResource(R.string.k3_common_transfer)
    val noCategory = stringResource(R.string.k3_common_no_category)
    val name = row.title ?: if (row.isTransfer) transfer else row.category ?: noCategory
    val amount = money(row.amount, row.currency, row.sign, row.isIncome)
    val other = row.other?.let { money(it, row.otherCurrency, row.otherSign, row.isIncome) }.orEmpty()
    val tags = row.tags.map { stringResource(R.string.k3_filter_tag, it) }
    val note = (listOfNotNull(row.note) + tags).joinToString(", ")
    val spoken = listOf(
        dayName(row.day),
        name,
        spokenAmount(row.amount, row.currency, row.sign, amount),
        note,
    ).filter { it.isNotEmpty() }.joinToString(", ")

    ReceiptRow(
        day = if (line.showsDay) row.day.dayOfMonth.toString() else "",
        name = name,
        amount = amount,
        ink = ink,
        t = text,
        // The click stays, the texts of the row are read as one sentence
        modifier = Modifier
            .paneMark(
                selected = isPaneSelected {
                    it is EditTransactionScreen && it.initialTransactionId == row.id
                },
                radius = 12.dp,
                top = 0.dp,
                side = 8.dp,
                bottom = 0.dp,
            )
            .then(paperPress(ink, onClick))
            .clearAndSetSemantics { contentDescription = spoken },
        note = note,
        other = other,
    )
}

/** A row of paper under the finger: sel, 10 wider at both sides. */
@Composable
private fun paperPress(ink: PaperInk, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    return Modifier.drawBehind {
        if (isPressed) {
            val wider = 10.dp.toPx()
            drawRoundRect(
                color = ink.sel,
                topLeft = Offset(-wider, 0f),
                size = Size(size.width + 2 * wider, size.height),
                cornerRadius = CornerRadius(10.dp.toPx()),
            )
        }
    }.clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
}

/** Telat and Berikutnya, folded below the receipt. */
@Composable
private fun Slips(
    state: ReportScreenState,
    ink: PaperInk,
    text: ReceiptText,
    side: Dp,
    actions: PaperActions,
) {
    val isAlone = state.lines.isEmpty()
    val hasLate = state.overdueLines.isNotEmpty()
    val hasUpcoming = state.upcomingLines.isNotEmpty()
    Column(
        Modifier
            .fillMaxWidth()
            .receiptPaper(ink, teethTop = !isAlone, teethBottom = false, bottomRadius = 3f)
            .padding(top = if (isAlone) PaperTop else 7.dp, bottom = 6.dp),
    ) {
        if (hasLate) {
            Slip(
                name = stringResource(R.string.k3_common_overdue),
                lines = state.overdueLines,
                income = state.overdueIncome,
                expenses = state.overdueExpenses,
                isOpen = state.overdueExpanded,
                onOpen = { actions.onEvent(ReportScreenEvent.OnOverdueExpanded(it)) },
                onRow = { actions.onEvent(ReportScreenEvent.OnOpenBill(it.id)) },
                onSkipAll = actions.onSkipAll.takeIf { state.overdueBills.size > 1 },
                ink = ink,
                text = text,
                modifier = Modifier.padding(horizontal = side),
            )
        }
        if (hasLate && hasUpcoming) {
            // The line between them, across the paper, 2 below the first and 2 above the second
            Spacer(
                Modifier
                    .padding(vertical = 2.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(ink.ln)
            )
        }
        if (hasUpcoming) {
            Slip(
                name = stringResource(R.string.k3_common_upcoming),
                lines = state.upcomingLines,
                income = state.upcomingIncome,
                expenses = state.upcomingExpenses,
                isOpen = state.upcomingExpanded,
                onOpen = { actions.onEvent(ReportScreenEvent.OnUpcomingExpanded(it)) },
                onRow = { actions.onEvent(ReportScreenEvent.OnOpenBill(it.id)) },
                onSkipAll = null,
                ink = ink,
                text = text,
                modifier = Modifier.padding(horizontal = side),
            )
        }
    }
}

@Composable
private fun Slip(
    name: String,
    lines: ImmutableList<ReportLine>,
    income: Double,
    expenses: Double,
    isOpen: Boolean,
    onOpen: (Boolean) -> Unit,
    onRow: (ReportRow) -> Unit,
    onSkipAll: (() -> Unit)?,
    ink: PaperInk,
    text: ReceiptText,
    modifier: Modifier = Modifier,
) {
    val calm = Kit.calm
    // Only what the finger opens unfolds, what is open already is just there
    var isTouched by remember { mutableStateOf(false) }
    val fold = remember(isOpen) { Animatable(if (isOpen && isTouched && !calm) 0f else 1f) }
    LaunchedEffect(fold) { fold.animateTo(1f, kitTween(UnfoldMillis)) }
    val arrow by animateFloatAsState(
        if (isOpen) HalfTurn else 0f,
        kitTween(ArrowMillis),
        label = "arrow",
    )
    val state = stringResource(
        if (isOpen) R.string.k3_common_a11y_expanded else R.string.k3_common_a11y_collapsed
    )
    val hasBoth = income > 0 && expenses > 0
    val total = when {
        hasBoth -> money(income - expenses, sign = KitSign.Both)
        income > 0 -> money(income, sign = KitSign.Both, isIncome = true)
        else -> money(expenses, sign = KitSign.None)
    }

    Column(modifier.animateContentSize(kitTween(UnfoldMillis))) {
        ReceiptFoldHead(
            name = name,
            amount = total,
            ink = ink,
            t = text,
            modifier = Modifier
                .then(
                    paperPress(ink) {
                        isTouched = true
                        onOpen(!isOpen)
                    }
                )
                .semantics(mergeDescendants = true) { stateDescription = state },
        ) {
            Image(
                painter = painterResource(R.drawable.kit_down),
                contentDescription = null,
                modifier = Modifier.graphicsLayer { rotationZ = arrow },
                colorFilter = ColorFilter.tint(ink.on2),
            )
        }
        if (isOpen) {
            Column(
                Modifier
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(Middle, 0f)
                        cameraDistance = Eye * density / PointsPerInch
                        rotationX = Folded * (1f - fold.value)
                        alpha = FoldedAlpha + (1f - FoldedAlpha) * fold.value
                    }
                    .padding(bottom = 10.dp),
            ) {
                Lines(lines, ink, text, onRow)
                if (onSkipAll != null) {
                    KitPill(
                        text = stringResource(R.string.k3_input_bill_skip_all),
                        onClick = onSkipAll,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 8.dp, bottom = 4.dp),
                        color = ink.sel,
                    )
                }
                if (hasBoth) SlipTotals(income, expenses, ink, text)
            }
        }
    }
}

/** Pemasukan and Pengeluaran of a slip, the difference is in its head. */
@Composable
private fun SlipTotals(income: Double, expenses: Double, ink: PaperInk, text: ReceiptText) {
    Column(
        Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .receiptDash(ink)
            .padding(top = 6.dp),
    ) {
        DottedLine(
            name = stringResource(R.string.k3_common_income),
            amount = money(income, sign = KitSign.Both, isIncome = true),
            ink = ink,
            text = text,
        )
        DottedLine(
            name = stringResource(R.string.k3_common_expense),
            amount = money(-expenses, sign = KitSign.Both),
            ink = ink,
            text = text,
        )
    }
}

/** The quiet lines of ReceiptTotals, without its big last one. */
@Composable
private fun DottedLine(name: String, amount: String, ink: PaperInk, text: ReceiptText) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp)
            .padding(vertical = 6.dp),
    ) {
        BasicText(name, Modifier.alignByBaseline(), text.sub)
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .weight(1f)
                .height(2.dp)
                .alignBy { it.measuredHeight }
                .receiptDots(ink)
        )
        Spacer(Modifier.width(6.dp))
        BasicText(amount, Modifier.alignByBaseline(), text.sub, maxLines = 1)
    }
}

/** Blank paper with five gray lines, still partly in the printer. */
@Composable
private fun LoadingPaper(ink: PaperInk, screenWidth: Float) {
    val calm = Kit.calm
    // A tab change already moves this paper. Waiting 250 ms would show it after that move.
    val withTab = LocalInsightEnter.current != null
    var isShown by remember { mutableStateOf(calm || withTab) }
    LaunchedEffect(Unit) {
        if (isShown) return@LaunchedEffect
        delay(LoadingWait)
        isShown = true
    }
    if (!isShown) return
    val side = receiptPadding(screenWidth).dp
    val line = if (ink.dark) ink.sel else Kit.colors.sf
    val loading = stringResource(R.string.k3_report_loading)
    PrinterReceipt(
        ink = ink,
        screenWidth = screenWidth,
        modifier = Modifier.clearAndSetSemantics { contentDescription = loading },
        hidden = { LoadingInside },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .receiptPaper(ink)
                .padding(start = side, end = side, top = PaperTop, bottom = PaperBottom),
        ) {
            repeat(LoadingLines) {
                Box(Modifier.fillMaxWidth().height(LoadingLine).padding(top = 6.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(LoadingBar)
                            .background(line, RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}
