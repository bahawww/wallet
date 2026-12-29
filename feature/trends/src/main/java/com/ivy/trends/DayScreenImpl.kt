package com.ivy.trends

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.legacy.ui.kit.rememberTxMenu
import com.ivy.navigation.DayScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.TxRow
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.kitDate
import com.ivy.ui.kit.kitDay
import com.ivy.ui.kit.model.TxUi
import java.time.LocalDate
import java.time.YearMonth

private val FailedTop = 36.dp
private val RetryTop = 16.dp
private val HeaderTop = 22.dp

@Composable
fun DayScreenImpl(screen: DayScreen) {
    val model: DayViewModel = screenScopedViewModel()
    val viewModel = remember(model, screen) { model.apply { open(screen) } }
    val navigation = navigation()
    DayUi(
        state = viewModel.uiState(),
        onEvent = viewModel::onEvent,
        onOpen = { navigation.navigateTo(EditTransactionScreen(it.id, it.type)) },
        txMenu = rememberTxMenu(),
    )
}

/** The right pane of Tren: the spending of one day, or of the days of one point. */
@Composable
fun DayUi(
    state: DayState,
    onEvent: (DayEvent) -> Unit,
    onOpen: (TxUi) -> Unit,
    modifier: Modifier = Modifier,
    txMenu: (TxUi) -> List<HoldAction> = { emptyList() },
) {
    val shown = state.content as? DayContent.Shown
    KitPage(
        bar = { KitBar(title = dayTitle(state.from, state.to)) },
        modifier = modifier,
    ) {
        item(key = "number") {
            BigNumber(
                value = when (state.content) {
                    DayContent.Loading -> null
                    DayContent.Failed -> null
                    is DayContent.Shown -> state.content.expense
                },
                label = stringResource(R.string.k3_common_expense),
                currency = shown?.currency ?: LocalBaseCurrency.current,
            )
        }
        when (val content = state.content) {
            DayContent.Loading -> item(key = "load") {
                Skeleton { SkeletonRows(count = 4) }
            }
            DayContent.Failed -> item(key = "fail") { DayFailed { onEvent(DayEvent.Retry) } }
            is DayContent.Shown -> days(content, onOpen, txMenu)
        }
    }
}

@Composable
private fun dayTitle(from: LocalDate, to: LocalDate): String {
    val today = kitNow().toLocalDate()
    val locale = kitLocale()
    if (from == to) {
        return kitDay(
            date = from,
            now = today,
            locale = locale,
            today = stringResource(R.string.k3_common_today),
            yesterday = stringResource(R.string.k3_common_yesterday),
        )
    }
    val start = kitDate(from, today, locale)
    val day = from.dayOfMonth.toString()
    val isShort = YearMonth.from(from) == YearMonth.from(to) && start.startsWith(day)
    return stringResource(R.string.k3_input_period_range, if (isShort) day else start, kitDate(to, today, locale))
}

private fun LazyListScope.days(
    content: DayContent.Shown,
    onOpen: (TxUi) -> Unit,
    txMenu: (TxUi) -> List<HoldAction>,
) {
    val many = content.days.size > 1
    content.days.forEachIndexed { index, day ->
        if (many) {
            item(key = "day-${day.date}") {
                DayHeader(
                    title = kitDay(
                        date = day.date,
                        now = kitNow().toLocalDate(),
                        locale = kitLocale(),
                        today = stringResource(R.string.k3_common_today),
                        yesterday = stringResource(R.string.k3_common_yesterday),
                    ),
                    value = day.total?.let { money(it, content.currency) },
                    top = if (index == 0) HeaderTop else HeaderTop,
                )
            }
        }
        items(day.rows.size, key = { "tx-${day.rows[it].id}" }) { place ->
            val tx = day.rows[place]
            TxRow(tx = tx, onClick = { onOpen(tx) }, actions = txMenu(tx))
        }
    }
}

@Composable
private fun DayFailed(onRetry: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = FailedTop),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            text = stringResource(R.string.k3_trend_failed),
            style = Kit.type.row.copy(color = Kit.colors.on, textAlign = TextAlign.Center),
        )
        Spacer(Modifier.height(RetryTop))
        KitPill(
            text = stringResource(R.string.k3_common_retry),
            onClick = onRetry,
            color = Kit.colors.sel,
        )
    }
}
