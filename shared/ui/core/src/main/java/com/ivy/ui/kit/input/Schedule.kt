package com.ivy.ui.kit.input

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitButtonPair
import com.ivy.ui.kit.component.KitOpens
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.IconReach
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.SheetLink
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.kitTime
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.kitBillDay
import com.ivy.ui.kit.kitDay
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitUnit
import java.time.LocalDateTime

private val TitleBottom = 6.dp
private val TitleHeight = 32.dp
private val FoldHeight = 44.dp
private val CountGap = 4.dp
private val PillGap = 8.dp
private val PillsBelow = 8.dp
private val LinkOut = 12.dp
private val PopupTile = 60.dp
private const val Tilt = -5f
private const val PopupTiles = 3
private const val TurnTime = 300
private const val RowsIn = 260
private const val Half = 180f

@Immutable
class BillActions(
    val onOpen: (BillUi) -> Unit,
    val onPay: (BillUi) -> Unit,
    val onSkip: (BillUi) -> Unit,
    /** Opens [SkipAllPopup]. */
    val onSkipAll: () -> Unit,
)

/**
 * "Telat" and "Berikutnya". [isFolded] null = never folded, else [onFold]. [hasAccount] false on the page of an account.
 * [nextTitle] = other title for the second group: name of the month in Saldo.
 */
fun LazyListScope.scheduleRows(
    late: List<BillUi>,
    next: List<BillUi>,
    actions: BillActions,
    isFolded: Boolean? = null,
    onFold: () -> Unit = {},
    hasAccount: Boolean = true,
    firstTop: Dp = 30.dp,
    nextTitle: String? = null,
) {
    if (late.isNotEmpty()) {
        item(key = "late", contentType = "day") {
            DayHeader(
                title = stringResource(R.string.k3_common_overdue),
                top = firstTop,
                end = if (late.size > 1) {
                    { SkipAllLink(actions.onSkipAll) }
                } else {
                    null
                },
            )
        }
        items(late, key = { "late-${it.id}" }, contentType = { "late" }) { bill ->
            Column {
                BillRow(bill, { actions.onOpen(bill) }, hasAccount = hasAccount)
                BillPills(bill, { actions.onPay(bill) }, { actions.onSkip(bill) })
            }
        }
    }
    if (next.isEmpty()) return
    item(key = "next", contentType = "day") {
        val title = nextTitle ?: stringResource(R.string.k3_common_upcoming)
        val top = if (late.isEmpty()) firstTop else 30.dp
        if (isFolded == null) {
            DayHeader(title = title, value = total(next), top = top)
        } else {
            DayHeader(
                title = title,
                top = top,
                bottom = TitleBottom,
                minHeight = FoldHeight,
                end = { FoldMark(next.size, isFolded) },
                onClick = onFold,
            )
        }
    }
    if (isFolded != true) {
        items(next, key = { "next-${it.id}" }, contentType = { "next" }) { bill ->
            BillRow(
                bill = bill,
                onClick = { actions.onOpen(bill) },
                modifier = if (isFolded == null) Modifier else unfolding(),
                hasAccount = hasAccount,
            )
        }
    }
}

@Composable
private fun LazyItemScope.unfolding(): Modifier =
    Modifier.animateItem(fadeInSpec = if (Kit.calm) null else kitFade(RowsIn))

/** The sum of the group: only if there are more than one and all go the same way. */
@Composable
private fun total(bills: List<BillUi>): String? {
    val base = LocalBaseCurrency.current
    val amounts = bills.map { if (it.currency == base) it.amount else it.converted }
    if (bills.size < 2 || amounts.any { it == null } || bills.map { it.isIncome }.distinct().size > 1) return null
    val isIncome = bills.first().isIncome
    return money(
        value = amounts.filterNotNull().sum(),
        currency = base,
        sign = if (isIncome) KitSign.Both else KitSign.None,
        isIncome = isIncome,
    )
}

/** As high as the title, the link reaches past it. */
@Composable
private fun SkipAllLink(onClick: () -> Unit) {
    Box(
        Modifier
            .requiredHeight(TitleHeight)
            .offset(x = LinkOut)
            .wrapContentHeight(unbounded = true)
    ) {
        SheetLink(stringResource(R.string.k3_input_bill_skip_all), onClick, isSmall = true)
    }
}

@Composable
private fun FoldMark(count: Int, isFolded: Boolean) {
    val turn by animateFloatAsState(
        targetValue = if (isFolded) 0f else Half,
        animationSpec = if (Kit.calm) snap() else kitTween(TurnTime),
        label = "fold",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CountGap),
    ) {
        BasicText(count.toString(), style = Kit.type.meta.copy(color = Kit.colors.on2), maxLines = 1)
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

/** Flies with `sub-<ruleId>`, without a rule with `tx-<id>`. [actions] = HoldMenu. [subtitle] null = date, and the interval if it is not a month. */
@Composable
fun BillRow(
    bill: BillUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hasAccount: Boolean = true,
    minHeight: Dp = KitSize.Row,
    subtitle: String? = null,
    selected: Boolean = false,
    actions: List<HoldAction> = emptyList(),
) {
    val base = LocalBaseCurrency.current
    val name = bill.name.ifBlank { stringResource(R.string.k3_common_no_category) }
    val below = if (bill.currency != base) {
        bill.converted?.let {
            money(it, base, if (bill.isIncome) KitSign.Both else KitSign.None, bill.isIncome)
        }
    } else {
        bill.account.takeIf { hasAccount }
    }
    KitRow(
        title = name,
        modifier = modifier,
        tile = { KitTile(bill.tile) },
        subtitle = subtitle ?: billDate(bill),
        value = money(
            value = bill.amount,
            currency = bill.currency,
            sign = if (bill.isIncome) KitSign.Both else KitSign.None,
            isIncome = bill.isIncome,
        ),
        subvalue = below,
        minHeight = minHeight,
        selected = selected,
        flyKey = bill.ruleId?.let { "sub-$it" } ?: "tx-${bill.id}",
        actions = actions,
        onClick = onClick,
    )
}

/** "Senin, 28 Des"; another cycle than a month: "28 Des, tiap tahun". */
@Composable
private fun billDate(bill: BillUi): String {
    val today = kitNow().toLocalDate()
    val locale = kitLocale()
    val every = bill.every
    return if (every == null || every == KitInterval(1, KitUnit.Month)) {
        kitBillDay(bill.due, today, locale)
    } else {
        val interval = intervalName(every).replaceFirstChar { it.lowercase(locale) }
        "${kitBillDay(bill.due, today, locale, weekday = false)}, $interval"
    }
}

/** "Catat bayar" and "Skip" below a late one. */
@Composable
fun BillPills(bill: BillUi, onPay: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(start = KitSize.Tile + KitSize.RowGap, bottom = PillsBelow),
        horizontalArrangement = Arrangement.spacedBy(PillGap),
    ) {
        KitPill(payName(bill), onPay)
        KitPill(stringResource(R.string.k3_common_skip), onSkip)
    }
}

@Composable
private fun payName(bill: BillUi): String =
    stringResource(if (bill.isIncome) R.string.k3_input_bill_get else R.string.k3_input_bill_pay)

/** [bills] = all that are skipped; the first 3 tiles stand side by side in the popup. */
@Composable
fun SkipAllPopup(bills: List<BillUi>, onSkip: () -> Unit, onDismiss: () -> Unit) {
    ConfirmPopup(
        title = stringResource(R.string.k3_input_bill_skip_all_title),
        confirm = stringResource(R.string.k3_common_skip),
        onConfirm = onSkip,
        onDismiss = onDismiss,
        text = pluralStringResource(R.plurals.k3_input_bill_skip_all_text, bills.size, bills.size),
        // Each tile is askew, not the row
        itemTilts = false,
        item = {
            Row {
                bills.take(PopupTiles).forEach {
                    KitTile(
                        tile = it.tile,
                        modifier = Modifier.rotate(Tilt).kitDrops(Kit.shadow.lift, KitRadius.Row),
                        size = PopupTile,
                    )
                }
            }
        },
    )
}

/**
 * Pays one due payment. [bill] with the changes for this payment only: the caller keeps them (amount, account, [date], [note]).
 * [onAmount] and the others open their sheet in the place of this one: the page stops composing this sheet and composes that
 * one, afterwards the other way round. [onOpen] null = already in Langganan.
 */
@Composable
fun BillSheet(
    bill: BillUi,
    date: LocalDateTime,
    note: String?,
    onAmount: () -> Unit,
    onDate: () -> Unit,
    onAccount: () -> Unit,
    onNote: () -> Unit,
    onPay: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: (() -> Unit)?,
) {
    val today = kitNow().toLocalDate()
    val locale = kitLocale()
    val open = stringResource(R.string.k3_input_bill_open)
    val pay = payName(bill)
    val skip = stringResource(R.string.k3_common_skip)
    KitSheet(
        title = bill.name.ifBlank { stringResource(R.string.k3_common_no_category) },
        onDismiss = onDismiss,
        action = {
            // The arrow ends at the edge of the content, not past it like the buttons of a bar
            if (onOpen != null) BarIcon(R.drawable.kit_right, open, onOpen, Modifier.padding(end = IconReach))
        },
        button = { KitButtonPair(skip, onSkip, pay, onPay) },
    ) {
        BigNumber(
            value = bill.amount,
            label = kitBillDay(bill.due, today, locale),
            currency = bill.currency,
            onClick = onAmount,
            opens = KitOpens.Page,
            place = BigPlace.Sheet,
        )
        val day = kitDay(
            date = date.toLocalDate(),
            now = today,
            locale = locale,
            today = stringResource(R.string.k3_common_today),
            yesterday = stringResource(R.string.k3_common_yesterday),
        )
        DetailRow(stringResource(R.string.k3_common_date), "$day, ${kitTime(date.toLocalTime())}", onClick = onDate)
        DetailRow(stringResource(R.string.k3_common_account), bill.account, onClick = onAccount)
        DetailRow(stringResource(R.string.k3_common_note), note?.takeIf { it.isNotBlank() }, onClick = onNote)
    }
}
