package com.ivy.accounts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.data.model.AccountId
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.ui.R
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.BillRow
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.BillUi
import kotlinx.collections.immutable.ImmutableList
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** From the 13th month on the title and the sheet need the year. */
private const val MonthsWithoutYear = 12

private const val NewMonth = 280
private const val NewMonthDelay = 60
private const val RowsToTheBottom = 8

/** Without a balance filled in, the numbers are what has to be paid. */
internal fun ForecastMonth.shown(isNothingFilled: Boolean): Double =
    if (isNothingFilled) out else end

internal fun monthName(month: YearMonth, locale: Locale): String =
    month.format(DateTimeFormatter.ofPattern("MMMM", locale))

/** The one of the title and the sheet. [index] 0 = this month. */
internal fun monthTitle(month: YearMonth, index: Int, locale: Locale): String =
    if (index < MonthsWithoutYear) {
        monthName(month, locale)
    } else {
        month.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
    }

/** [start] null = this month. [opensMonths] is for pictures. */
@Composable
fun BalanceForecastUi(
    state: BalanceForecastState,
    start: YearMonth?,
    onEvent: (BalanceForecastEvent) -> Unit,
    onBack: () -> Unit,
    onBill: (BillUi) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    opensMonths: Boolean = false,
) {
    val now = YearMonth.from(kitNow())
    var selected by rememberSaveable { mutableStateOf(start ?: now) }
    var isPicking by rememberSaveable { mutableStateOf(opensMonths) }
    var isFilling by rememberSaveable { mutableStateOf(false) }
    val index = ChronoUnit.MONTHS.between(now, selected).toInt().coerceIn(0, ForecastMonths - 1)
    val pick = { to: Int ->
        selected = now.plusMonths(to.coerceIn(0, ForecastMonths - 1).toLong())
    }
    val number = state.months?.get(index)?.shown(state.isNothingFilled)

    KitPage(
        bar = {
            KitBar(
                title = monthTitle(now.plusMonths(index.toLong()), index, kitLocale()),
                onBack = onBack,
                mini = number?.let { money(it, state.baseCurrency) },
                onTitle = { isPicking = true },
                onSwipeTitle = { isNext -> pick(if (isNext) index + 1 else index - 1) },
            )
        },
        modifier = modifier,
    ) {
        item(key = "month") {
            AnimatedContent(
                targetState = index,
                transitionSpec = { monthChange() },
                label = "month",
            ) { shown ->
                Column {
                    Month(
                        state = state,
                        month = now.plusMonths(shown.toLong()),
                        forecast = state.months?.get(shown),
                        isFirst = shown == 0,
                        onFill = { isFilling = true },
                        onBill = onBill,
                        onAdd = onAdd,
                    )
                }
            }
        }
    }

    val months = state.months
    if (isPicking && months != null) {
        MonthSheet(
            months = months,
            isNothingFilled = state.isNothingFilled,
            baseCurrency = state.baseCurrency,
            selected = index,
            onPick = {
                pick(it)
                isPicking = false
            },
            onDismiss = { isPicking = false },
        )
    }
    val account = state.toFill
    if (isFilling && account != null) {
        FillSheet(
            account = account,
            onSave = {
                onEvent(BalanceForecastEvent.FillBalance(AccountId(account.id), it))
                isFilling = false
            },
            onDismiss = { isFilling = false },
        )
    }
    FailureToast(
        failed = state.failed,
        onShown = { onEvent(BalanceForecastEvent.FailureShown) },
        onRetry = onEvent,
    )
}

/** The old month fades out where it is, the new one fades in at the same place. */
private fun monthChange(): ContentTransform = ContentTransform(
    targetContentEnter = fadeIn(tween(NewMonth, NewMonthDelay, KitCurve.Out)), // kit-ok: saldo.md
    initialContentExit = fadeOut(tween(KitTime.Fade, easing = KitCurve.Out)), // kit-ok: saldo.md
    sizeTransform = SizeTransform(clip = false) { _, _ -> snap() },
)

@Composable
private fun Month(
    state: BalanceForecastState,
    month: YearMonth,
    forecast: ForecastMonth?,
    isFirst: Boolean,
    onFill: () -> Unit,
    onBill: (BillUi) -> Unit,
    onAdd: () -> Unit,
) {
    val name = monthName(month, kitLocale())
    val label = if (state.isNothingFilled) {
        stringResource(R.string.k3_common_to_pay)
    } else {
        stringResource(R.string.k3_common_balance_end_of, name)
    }
    BigNumber(
        value = forecast?.shown(state.isNothingFilled),
        label = if (forecast == null) "" else label,
        currency = state.baseCurrency,
        isLabelLoading = forecast == null,
    )
    ForecastPaper(
        forecast = forecast,
        monthBefore = if (isFirst) null else monthName(month.minusMonths(1), kitLocale()),
        baseCurrency = state.baseCurrency,
        toFill = state.toFill?.takeIf { state.isNothingFilled },
        onFill = onFill,
    )
    when {
        forecast == null -> LoadingBills()
        forecast.late.isEmpty() && forecast.bills.isEmpty() -> KitRow(
            title = stringResource(R.string.k3_common_add_subscription),
            modifier = Modifier.padding(top = 24.dp),
            tile = { PlainTile(R.drawable.kit_plus) },
            onClick = onAdd,
        )

        else -> {
            Bills(stringResource(R.string.k3_common_overdue), forecast.late, onBill)
            Bills(name, forecast.bills, onBill)
        }
    }
}

@Composable
private fun Bills(title: String, bills: ImmutableList<BillUi>, onBill: (BillUi) -> Unit) {
    if (bills.isEmpty()) return
    DayHeader(title)
    bills.forEach { bill ->
        key(bill.id) {
            BillRow(bill = bill, onClick = { onBill(bill) })
        }
    }
}

@Composable
private fun LoadingBills() {
    Skeleton {
        SkeletonBox(41.dp, 25.dp, Modifier.padding(top = 33.dp, bottom = 10.dp), radius = 8.dp)
        SkeletonRows(1)
        SkeletonBox(88.dp, 25.dp, Modifier.padding(top = 33.dp, bottom = 10.dp), radius = 8.dp)
        SkeletonRows(RowsToTheBottom)
    }
}

@Composable
private fun FillSheet(account: AccountUi, onSave: (Double) -> Unit, onDismiss: () -> Unit) {
    AmountSheet(
        title = stringResource(R.string.k3_common_balance_of, account.name),
        entry = rememberKitEntry(
            account.id,
            value = 0.0,
            currency = account.currency,
            replaces = true,
            allowsMinus = true,
        ),
        onSave = onSave,
        onDismiss = onDismiss,
        allowsZero = true,
        allowsMinus = true,
    )
}
