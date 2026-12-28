package com.ivy.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.input.BillActions
import com.ivy.ui.kit.input.scheduleRows

private val TitleHeight = 25.dp
private val FoldTop = 30.dp
private val FoldHeight = 44.dp
private val FoldTitleWidth = 91.dp
private val FoldMarkWidth = 31.dp
private val FoldMarkHeight = 18.dp
private val FoldRadius = 8.dp
private val TitleTop = 33.dp
private val TitleBottom = 9.5.dp
private val LateTitleWidth = 71.dp
private val DayTitleWidth = 126.dp
private val OlderTitleWidth = 114.dp
private val CategoryTitles = listOf(59.dp, DayTitleWidth, OlderTitleWidth, 136.dp, 116.dp)

/** "Telat" and "Berikutnya" with the sheet of a bill behind them. */
internal fun LazyListScope.schedule(
    state: TransactionsState,
    actions: PageActions,
    sheets: PageSheetState,
    toasts: PageToasts,
    hasAccount: Boolean,
) {
    scheduleRows(
        late = state.late,
        next = state.next,
        actions = BillActions(
            onOpen = { actions.onEvent(TransactionsEvent.OpenBill(it.id)) },
            onPay = { actions.onEvent(TransactionsEvent.PayBill(it.id, toasts.recorded)) },
            onSkip = { actions.onEvent(TransactionsEvent.SkipBill(it.id, toasts.skipped)) },
            onSkipAll = { sheets.open = PageSheet.SkipAll },
        ),
        isFolded = if (state.isNextFoldable) !state.isNextOpen else null,
        onFold = { actions.onEvent(TransactionsEvent.ToggleNext) },
        hasAccount = hasAccount,
    )
}

/** [hasNext] = the folded group of the due payments, a new app has none. */
internal fun LazyListScope.accountSkeleton(hasNext: Boolean) {
    item(key = "loading") {
        Skeleton {
            Column {
                if (hasNext) FoldedTitle()
                SkeletonTitle(LateTitleWidth)
                SkeletonRows(2)
                SkeletonTitle(DayTitleWidth)
                SkeletonRows(1)
                SkeletonTitle(OlderTitleWidth)
                SkeletonRows(1)
            }
        }
    }
}

/** The title of a folded group with its count at the end. */
@Composable
private fun FoldedTitle() {
    Row(
        Modifier.fillMaxWidth().padding(top = FoldTop).height(FoldHeight),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBox(FoldTitleWidth, TitleHeight, radius = FoldRadius)
        SkeletonBox(FoldMarkWidth, FoldMarkHeight, radius = FoldRadius)
    }
}

@Composable
private fun SkeletonTitle(width: Dp) {
    SkeletonBox(width, TitleHeight, Modifier.padding(top = TitleTop, bottom = TitleBottom))
}

internal fun LazyListScope.categorySkeleton() {
    item(key = "loading") {
        Skeleton {
            Column {
                CategoryTitles.forEach {
                    SkeletonTitle(it)
                    SkeletonRows(1)
                }
            }
        }
    }
}
