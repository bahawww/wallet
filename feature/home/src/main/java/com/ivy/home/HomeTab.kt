package com.ivy.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.ivy.legacy.ui.kit.rememberTxMenu
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.PaneDefault
import com.ivy.navigation.SearchScreen
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.rememberCardMetrics
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.input.periodName
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.TxUi

/** Where the content below the wallet comes in from when the period changes. */
private val SlideFrom = 22.dp
private const val SlideMillis = 320

@Composable
fun BoxWithConstraintsScope.HomeTab() {
    val viewModel: HomeViewModel = screenScopedViewModel()
    val state = viewModel.uiState()
    val first = state.history.firstOrNull()?.rows?.firstOrNull()
    PaneDefault(
        screen = first?.let { EditTransactionScreen(it.id, it.type) },
        emptyIcon = when {
            state.isLoading -> null
            first == null -> R.drawable.kit_bill
            else -> null
        },
    )

    // Also the popup of the menu of a transaction knows what the eye says
    CompositionLocalProvider(LocalAmountsHidden provides state.hideBalance) {
        HomeUi(state, viewModel::onEvent, txMenu = rememberTxMenu())
    }
}

/** Also the miniature of Setting. */
@Composable
fun HomeUi(
    state: HomeState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
    txMenu: (TxUi) -> List<HoldAction> = { emptyList() },
) {
    CompositionLocalProvider(LocalAmountsHidden provides state.hideBalance) {
        val today = kitNow().toLocalDate()
        val shown = remember(state, today) { HomeShown(state, today) }
        val sheets = remember { HomeSheetState() }
        val toasts = rememberHomeToasts()

        HomePage(state, shown, onEvent, sheets, toasts, txMenu, modifier)
        HomeSheets(state, onEvent, sheets, toasts)
    }
}

@Composable
private fun HomePage(
    state: HomeState,
    shown: HomeShown,
    onEvent: (HomeEvent) -> Unit,
    sheets: HomeSheetState,
    toasts: HomeToasts,
    txMenu: (TxUi) -> List<HoldAction>,
    modifier: Modifier = Modifier,
) {
    val window = Kit.window
    val m = rememberCardMetrics(window.size.width, window.size.height)
    val scroll = rememberKitScroll()
    val enter = rememberPeriodEnter(state, shown) { scroll.animateScrollToItem(0) }
    val below = Modifier.graphicsLayer {
        alpha = enter.fade.value
        translationX = (1f - enter.fade.value) * SlideFrom.toPx() * enter.direction
    }
    val list = HomeList(state, shown, onEvent, sheets, toasts, m.short, below)

    KitPage(
        bar = { HomeBar(state, shown, onEvent, onPeriod = { sheets.openPeriod(onEvent, state) }) },
        modifier = modifier,
        scroll = scroll,
    ) {
        item(key = "number", contentType = "number") {
            HomeNumber(state, shown, onEvent, Modifier.graphicsLayer { alpha = enter.fade.value })
        }
        item(key = "wallet", contentType = "wallet") {
            HomeWallet(state, shown, onEvent, m, fade = { enter.fade.value })
        }
        homeList(list, txMenu)
    }
}

@Composable
private fun HomeBar(
    state: HomeState,
    shown: HomeShown,
    onEvent: (HomeEvent) -> Unit,
    onPeriod: () -> Unit,
) {
    val isHidden = state.hideBalance
    KitBar(
        title = periodName(state.period, state.startDay, shown.today, kitLocale()),
        left = {
            BarIcon(
                icon = if (isHidden) R.drawable.kit_eye_off else R.drawable.kit_eye,
                description = stringResource(R.string.k3_common_hide_balance),
                onClick = { onEvent(HomeEvent.SetHideBalance(!isHidden)) },
                modifier = Modifier.semantics { toggleableState = ToggleableState(isHidden) },
            )
        },
        // Without Rp: the currency of the app
        mini = when {
            state.isLoading -> null
            state.hideBalance || (shown.big != BigKind.Spending && state.hideTotalBalance) -> HiddenDots
            else -> money(bigValue(state, shown))
        },
        onTitle = onPeriod,
        onSwipeTitle = { isNext ->
            onEvent(if (isNext) HomeEvent.SelectNextMonth else HomeEvent.SelectPreviousMonth)
        },
        right = {
            BarIcon(
                icon = R.drawable.kit_search,
                description = stringResource(R.string.k3_common_search),
                onClick = { onEvent(HomeEvent.Open(SearchScreen)) },
            )
        },
    )
}

/** [fade] goes from 0 to 1 when another period is shown, [direction] 1 = it comes from the right. */
private class PeriodEnter(val fade: State<Float>, val direction: Float)

private class LastPeriod(var state: HomeState, var shown: HomeShown)

@Composable
private fun rememberPeriodEnter(state: HomeState, shown: HomeShown, toTop: suspend () -> Unit): PeriodEnter {
    val last = remember { LastPeriod(state, shown) }
    var direction by remember { mutableFloatStateOf(1f) }
    val isNew = !last.state.isLoading && last.state.period != state.period
    if (isNew) direction = if (shown.days.from < last.shown.days.from) -1f else 1f
    // At rest at first, so a tab that comes back does not move
    val fade = remember(state.period) { Animatable(if (isNew) 0f else 1f, Float.VectorConverter) }
    last.state = state
    last.shown = shown
    val scrollToTop by rememberUpdatedState(toTop)
    LaunchedEffect(state.period) {
        if (fade.value < 1f) {
            scrollToTop()
            fade.animateTo(1f, kitTween(SlideMillis))
        }
    }
    return PeriodEnter(fade.asState(), direction)
}
