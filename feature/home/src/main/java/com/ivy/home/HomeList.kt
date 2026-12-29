package com.ivy.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.isPaneSelected
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.TxRow
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.BillRow
import com.ivy.ui.kit.kitDay
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.TxUi
import kotlinx.collections.immutable.ImmutableList

/** What the rows below the wallet need. [below] moves them when the period changes. */
internal class HomeList(
    val state: HomeState,
    val shown: HomeShown,
    val onEvent: (HomeEvent) -> Unit,
    val sheets: HomeSheetState,
    val toasts: HomeToasts,
    val isShort: Boolean,
    val below: Modifier,
)

private val DoorTop = 22.dp
private val DoorTopShort = 12.dp
private val TitleAfterDoor = 20.dp
private val TitleAlone = 26.dp
private val TitleShort = 4.dp
private val TitleTop = 30.dp
private val EmptyPadding = 44.dp
private val SkeletonTitleTop = 24.dp
private val SkeletonTitleBottom = 9.dp

internal fun LazyListScope.homeList(list: HomeList, txMenu: (TxUi) -> List<HoldAction>) {
    val state = list.state
    val doorTop = if (list.isShort) DoorTopShort else DoorTop
    if (state.isLoading) {
        item(key = "loading") { HomeSkeleton(Modifier.padding(top = doorTop)) }
        return
    }
    list.shown.doors.forEachIndexed { index, door ->
        item(key = "door-${door.javaClass.simpleName}", contentType = "door") {
            Box(list.below.padding(top = if (index == 0) doorTop else 0.dp)) {
                DoorRow(door, list)
            }
        }
    }
    val firstTop = when {
        list.isShort -> TitleShort
        list.shown.doors.isNotEmpty() -> TitleAfterDoor
        else -> TitleAlone
    }
    when {
        list.shown.isFirstRun -> Unit
        list.shown.isNotStarted && state.upcoming.isNotEmpty() -> upcoming(list, firstTop)
        state.history.isEmpty() -> item(key = "empty") { NoTransactions(list) }
        else -> history(list, firstTop, txMenu)
    }
}

/** "Berikutnya" of a period that has not started. */
private fun LazyListScope.upcoming(list: HomeList, firstTop: Dp) {
    item(key = "upcoming", contentType = "day") {
        DayHeader(
            title = stringResource(R.string.k3_common_upcoming),
            modifier = list.below,
            value = total(list.state.upcoming),
            top = firstTop,
        )
    }
    items(list.state.upcoming, key = { "bill-${it.id}" }, contentType = { "bill" }) { bill ->
        BillRow(
            bill,
            onClick = { list.onEvent(HomeEvent.OpenBill(bill.id)) },
            modifier = list.below,
            selected = isPaneSelected { it.opens(bill) },
        )
    }
}

/** Only for more than one bill that all go the same way, and none without a rate. */
@Composable
private fun total(bills: ImmutableList<BillUi>): String? {
    val base = LocalBaseCurrency.current
    val amounts = bills.mapNotNull { if (it.currency == base) it.amount else it.converted }
    val isComplete = bills.size > 1 && amounts.size == bills.size
    if (!isComplete || bills.map { it.isIncome }.distinct().size > 1) return null
    val isIncome = bills.first().isIncome
    return money(
        value = amounts.sum(),
        sign = if (isIncome) KitSign.Both else KitSign.None,
        isIncome = isIncome,
    )
}

private fun LazyListScope.history(
    list: HomeList,
    firstTop: Dp,
    txMenu: (TxUi) -> List<HoldAction>,
) {
    list.state.history.forEachIndexed { index, day ->
        item(key = "day-${day.date}", contentType = "day") {
            val total = day.total
            DayHeader(
                title = kitDay(
                    date = day.date,
                    now = kitNow().toLocalDate(),
                    locale = kitLocale(),
                    today = stringResource(R.string.k3_common_today),
                    yesterday = stringResource(R.string.k3_common_yesterday),
                ),
                modifier = list.below,
                value = total?.let { money(it, LocalBaseCurrency.current, KitSign.Both, isIncome = it > 0) },
                top = if (index == 0) firstTop else TitleTop,
            )
        }
        items(day.rows, key = { "tx-${it.id}" }, contentType = { "tx" }) { tx ->
            TxRow(
                tx = tx,
                onClick = { list.onEvent(HomeEvent.Open(EditTransactionScreen(tx.id, tx.type))) },
                modifier = list.below,
                selected = isPaneSelected { it is EditTransactionScreen && it.initialTransactionId == tx.id },
                actions = txMenu(tx),
            )
        }
    }
}

/** The subscription of [bill], or its transaction when the rule is gone. */
internal fun Screen.opens(bill: BillUi): Boolean {
    val type = if (bill.isIncome) TransactionType.INCOME else TransactionType.EXPENSE
    val rule = bill.ruleId
    return if (rule != null) {
        this is EditPlannedScreen && plannedPaymentRuleId == rule && this.type == type
    } else {
        this is EditTransactionScreen && initialTransactionId == bill.id
    }
}

/** "Belum ada transaksi", with the month when the shown period is one. */
@Composable
private fun NoTransactions(list: HomeList) {
    val period = list.state.period
    val isMonth = period is KitPeriod.Month && list.state.startDay == 1 && !list.shown.isRunning
    val text = if (isMonth) {
        val month = (period as KitPeriod.Month).name
        stringResource(R.string.k3_home_no_transactions_in, monthName(month, list.shown.today))
    } else {
        stringResource(R.string.k3_common_no_transactions)
    }
    BasicText(
        text = text,
        modifier = list.below.fillMaxWidth().padding(vertical = EmptyPadding),
        style = Kit.type.body.copy(color = Kit.colors.on2, textAlign = TextAlign.Center),
    )
}

@Composable
private fun HomeSkeleton(modifier: Modifier = Modifier) {
    Skeleton(modifier) {
        Column {
            SkeletonRows(1)
            SkeletonBox(59.dp, 25.dp, Modifier.padding(top = SkeletonTitleTop, bottom = SkeletonTitleBottom))
            SkeletonRows(2)
        }
    }
}
