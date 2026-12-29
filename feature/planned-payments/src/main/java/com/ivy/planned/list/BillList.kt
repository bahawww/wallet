package com.ivy.planned.list

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.input.intervalName
import com.ivy.ui.kit.kitBillDay
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.BillUi
import kotlinx.collections.immutable.ImmutableList
import java.time.LocalDate

private const val Melt = 280
private const val MeltDelay = 120
private const val MeltOut = 120
private const val RowsIn = 260
private const val RowsInDelay = 80
private const val Reorder = 380
private const val Turn = 300
private const val HalfTurn = 180f

private val HeaderHeight = 36.dp
private val DoneHeight = 44.dp
private val HeaderTop = 30.dp
private val HeaderBottom = 6.dp
private val CountGap = 4.dp
private val EmptyTop = 24.dp
private val SkipAllSide = 12.dp

/** How the rows of the list come: [isNewMonth] = the month changed, else a date, the sort or "Selesai". */
internal class ListMotion(val isNewMonth: Boolean, val firstTop: Dp, val firstBottom: Dp)

/** What a touch on the list does. */
internal class ListActions(
    val onOpen: (BillUi) -> Unit,
    val onSort: () -> Unit,
    val onDone: () -> Unit,
    val onSkipAll: () -> Unit,
    val onAdd: () -> Unit,
)

/** "Telat", "Berikutnya" and "Selesai" of [month]; without any payment the row that adds one. [next] = as sorted. */
internal fun LazyListScope.monthRows(
    month: BillMonth,
    next: List<BillUi>,
    state: PlannedPaymentsScreenState,
    motion: ListMotion,
    actions: ListActions,
) {
    if (month.late.isEmpty() && month.next.isEmpty() && month.done.isEmpty()) {
        item(key = "${month.month}-empty") { AddRow(actions.onAdd, melting(motion)) }
        return
    }
    if (month.late.isNotEmpty()) lateRows(month, motion, actions)
    if (next.isNotEmpty()) nextRows(month, next, state.isByAmount, motion, actions)
    if (month.done.isNotEmpty()) doneRows(month, state.isDoneOpen, motion, actions)
}

private fun LazyListScope.lateRows(month: BillMonth, motion: ListMotion, actions: ListActions) {
    item(key = "${month.month}-late", contentType = "header") {
        DayHeader(
            title = stringResource(R.string.k3_common_overdue),
            modifier = melting(motion),
            top = motion.firstTop,
            bottom = motion.firstBottom,
            minHeight = HeaderHeight,
            end = if (month.late.size > 1) {
                { KitPill(stringResource(R.string.k3_input_bill_skip_all), actions.onSkipAll, side = SkipAllSide) }
            } else {
                null
            },
        )
    }
    items(month.late, key = { "${month.month}-late-${it.id}" }, contentType = { "bill" }) { bill ->
        ScheduleRow(bill, billDate(bill), { actions.onOpen(bill) }, melting(motion))
    }
}

private fun LazyListScope.nextRows(
    month: BillMonth,
    next: List<BillUi>,
    isByAmount: Boolean,
    motion: ListMotion,
    actions: ListActions,
) {
    val isFirst = month.late.isEmpty()
    item(key = "${month.month}-next", contentType = "header") {
        DayHeader(
            title = stringResource(R.string.k3_common_upcoming),
            modifier = melting(motion),
            top = if (isFirst) motion.firstTop else HeaderTop,
            bottom = if (isFirst) motion.firstBottom else HeaderBottom,
            minHeight = HeaderHeight,
            end = { SortPill(isByAmount, actions.onSort) },
        )
    }
    items(next, key = { "${month.month}-next-${it.id}" }, contentType = { "bill" }) { bill ->
        ScheduleRow(bill, billDate(bill), { actions.onOpen(bill) }, melting(motion))
    }
}

/** Closed at first; the rows fade in, closing is at once. */
private fun LazyListScope.doneRows(month: BillMonth, isOpen: Boolean, motion: ListMotion, actions: ListActions) {
    val isFirst = month.late.isEmpty() && month.next.isEmpty()
    item(key = "${month.month}-done", contentType = "header") {
        val words = stringResource(
            if (isOpen) R.string.k3_common_a11y_expanded else R.string.k3_common_a11y_collapsed
        )
        DayHeader(
            title = stringResource(R.string.k3_common_done),
            modifier = melting(motion).semantics { stateDescription = words },
            top = if (isFirst) motion.firstTop else HeaderTop,
            bottom = if (isFirst) motion.firstBottom else HeaderBottom,
            minHeight = DoneHeight,
            end = { FoldMark(month.done.size, isOpen) },
            onClick = actions.onDone,
        )
    }
    if (!isOpen) return
    items(month.done, key = { "${month.month}-done-${it.id}" }, contentType = { "bill" }) { bill ->
        ScheduleRow(
            bill = bill,
            subtitle = billDate(bill),
            onClick = { actions.onOpen(bill) },
            modifier = Modifier.animateItem(
                fadeInSpec = kitFade(RowsIn),
                placementSpec = kitTween(Reorder),
                fadeOutSpec = null,
            ),
        )
    }
}

/** One group for the picked date, the subtitle of its rows is the cycle. */
internal fun LazyListScope.dayRows(
    date: LocalDate,
    bills: ImmutableList<BillUi>,
    spread: BillSpread,
    motion: ListMotion,
    actions: ListActions,
) {
    item(key = "$date", contentType = "header") {
        DayHeader(
            title = kitBillDay(date, kitNow().toLocalDate(), kitLocale()),
            value = if (bills.size > 1) dayTotal(bills) else null,
            modifier = melting(motion),
            top = motion.firstTop,
            bottom = motion.firstBottom,
            minHeight = HeaderHeight,
        )
    }
    items(bills, key = { "$date-${it.id}" }, contentType = { "bill" }) { bill ->
        val alpha = remember { Animatable(if (spread.start == null) 1f else 0f) }
        LaunchedEffect(Unit) { alpha.animateTo(1f, kitFade(RowsIn, RowsInDelay)) }
        ScheduleRow(
            bill = bill,
            subtitle = intervalName(bill.every),
            onClick = { actions.onOpen(bill) },
            modifier = Modifier
                .animateItem(fadeInSpec = null, placementSpec = kitTween(Reorder), fadeOutSpec = kitFade(MeltOut))
                .graphicsLayer { this.alpha = alpha.value },
            tile = { content ->
                // Hidden while the flying one is on the way
                Box(
                    Modifier
                        .onGloballyPositioned { spread.places[bill.id] = it.positionInWindow() }
                        .graphicsLayer { this.alpha = if (spread.start == null) 1f else 0f }
                ) { content() }
            },
        )
    }
}

/** New rows fade in, those that left fade out where they were, sorted ones move. */
private fun LazyItemScope.melting(motion: ListMotion): Modifier = Modifier.animateItem(
    fadeInSpec = if (motion.isNewMonth) kitFade(Melt, MeltDelay) else kitFade(RowsIn),
    placementSpec = kitTween(Reorder),
    fadeOutSpec = kitFade(MeltOut),
)

@Composable
private fun AddRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    KitRow(
        title = stringResource(R.string.k3_common_add_subscription),
        modifier = modifier.padding(top = EmptyTop),
        tile = { PlainTile(R.drawable.kit_repeat) },
        onClick = onClick,
    )
}

/** "Tanggal" or "Jumlah", as wide as the longer one. */
@Composable
private fun SortPill(isByAmount: Boolean, onClick: () -> Unit) {
    val date = stringResource(R.string.k3_common_date)
    val amount = stringResource(R.string.k3_common_amount)
    KitPill(
        text = if (isByAmount) amount else date,
        onClick = onClick,
        endIcon = R.drawable.kit_down,
        name = stringResource(if (isByAmount) R.string.k3_subs_sort_amount else R.string.k3_subs_sort_date),
        others = listOf(if (isByAmount) date else amount),
    )
}

@Composable
private fun FoldMark(count: Int, isOpen: Boolean) {
    val turn by animateFloatAsState(
        targetValue = if (isOpen) HalfTurn else 0f,
        animationSpec = if (Kit.calm) snap() else kitTween(Turn),
        label = "done",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CountGap),
    ) {
        BasicText(count.toString(), style = Kit.type.pill.copy(color = Kit.colors.on2), maxLines = 1)
        Image(
            painter = painterResource(R.drawable.kit_down),
            contentDescription = null,
            modifier = Modifier
                .size(KitSize.IconGo)
                .rotate(turn),
            colorFilter = ColorFilter.tint(Kit.colors.on2),
        )
    }
}

/** Money of a foreign account sorts by what it is in the currency of the app. */
@Composable
internal fun sorted(next: ImmutableList<BillUi>, isByAmount: Boolean): List<BillUi> {
    val base = LocalBaseCurrency.current
    if (!isByAmount) return next
    return next.sortedByDescending { if (it.currency == base) it.amount else it.converted ?: 0.0 }
}
