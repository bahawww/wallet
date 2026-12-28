package com.ivy.planned.list

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.legacy.ui.kit.NotificationKind
import com.ivy.legacy.ui.kit.rememberNotificationAsk
import com.ivy.navigation.AllSchedulesScreen
import com.ivy.navigation.BalanceForecastScreen
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.KitOpens
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.input.SkipAllPopup
import com.ivy.ui.kit.kitFade
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import java.time.YearMonth

private const val Melt = 280
private const val MeltDelay = 120
private const val MeltOut = 120
private const val AskAfter = 700L

/** As wide as the number while it loads. */
private const val LoadingNumber = "550.000"
private const val LoadingRows = 5

private val TotalBottom = 28.dp
private val TotalBottomShort = 18.dp
private val ListGap = 10.dp
private val ListGapShort = 4.dp
private val FirstTop = 30.dp
private val FirstTopShort = 18.dp
private val FirstBottom = 6.dp
private val FirstBottomShort = 2.dp
private val HeaderHeight = 36.dp
private val TitleRadius = 8.dp

@Composable
fun PlannedPaymentsScreen(screen: PlannedPaymentsScreen) {
    val viewModel: PlannedPaymentsViewModel = screenScopedViewModel()
    LanggananUi(viewModel.uiState(), viewModel::onEvent)
}

@Composable
internal fun LanggananUi(
    state: PlannedPaymentsScreenState,
    onEvent: (PlannedPaymentsScreenEvent) -> Unit,
    modifier: Modifier = Modifier,
    isAskingToSkip: Boolean = false,
) {
    val scroll = rememberKitScroll()
    val spread = remember { BillSpread() }
    var isSkippingAll by remember { mutableStateOf(isAskingToSkip) }
    val shown = shownMonth(state)
    val date = state.day.takeIf { shown != null && shown.month == state.month }
    val picked = shown?.days?.firstOrNull { date == shown.month.atDay(it.day) }
    val next = sorted(shown?.next ?: persistentListOf(), state.isByAmount)
    val motion = listMotion(state)
    val unselect = rememberUpdatedState { onEvent(PlannedPaymentsScreenEvent.SelectDay(null)) }
    val actions = ListActions(
        onOpen = { onEvent(PlannedPaymentsScreenEvent.Open(it.screen())) },
        onSort = { onEvent(PlannedPaymentsScreenEvent.ToggleSort) },
        onDone = { onEvent(PlannedPaymentsScreenEvent.ToggleDone) },
        onSkipAll = { isSkippingAll = true },
        onAdd = {
            val add = EditPlannedScreen(plannedPaymentRuleId = null, type = TransactionType.EXPENSE)
            onEvent(PlannedPaymentsScreenEvent.Open(add))
        },
    )
    val skipped = writeToast(stringResource(R.string.k3_common_skipped))
    val gap = if (Kit.window.pendek) ListGapShort else ListGap

    val send by rememberUpdatedState(onEvent)
    LaunchedEffect(state.goesToTop) {
        if (state.goesToTop) {
            scroll.scrollToItem(0)
            send(PlannedPaymentsScreenEvent.ScrolledToTop)
        }
    }
    NotificationQuestion(state.asksNotification, onEvent)

    Box(modifier.onGloballyPositioned { spread.origin = it.positionInWindow() }) {
        KitPage(
            bar = { Bar(shown, onEvent) },
            modifier = Modifier.tapAway(picked != null, unselect),
            scroll = scroll,
        ) {
            item(key = "total") { Total(state.month, shown, onEvent) }
            item(key = "calendar") {
                BillCalendar(
                    months = state.months,
                    month = state.month,
                    today = state.today,
                    picked = picked?.day,
                    onMonth = { onEvent(PlannedPaymentsScreenEvent.ShowMonth(it)) },
                    onDay = { day, from ->
                        val tapped = state.month.atDay(day)
                        if (tapped == date) {
                            spread.land()
                            onEvent(PlannedPaymentsScreenEvent.SelectDay(null))
                        } else {
                            spread.fly(from)
                            onEvent(PlannedPaymentsScreenEvent.SelectDay(tapped))
                        }
                    },
                )
            }
            item(key = "gap") { Spacer(Modifier.height(gap)) }
            when {
                shown == null -> item(key = "loading") { LoadingBills(motion) }
                picked != null -> dayRows(shown.month.atDay(picked.day), picked.bills, spread, motion, actions)
                else -> monthRows(shown, next, state, motion, actions)
            }
        }
        // Without motion the tiles stand in their rows at once
        if (!Kit.calm) SpreadTiles(spread, picked?.bills ?: persistentListOf())
    }

    if (isSkippingAll && shown != null) {
        SkipAllPopup(
            bills = shown.late,
            onSkip = {
                isSkippingAll = false
                val ids = shown.late.map { it.id }.toImmutableList()
                onEvent(PlannedPaymentsScreenEvent.SkipAll(ids, skipped))
            },
            onDismiss = { isSkippingAll = false },
        )
    }
}

/** The month of the calendar, while it is calculated the one before stays. Null = loading. */
@Composable
private fun shownMonth(state: PlannedPaymentsScreenState): BillMonth? {
    val last = remember { arrayOfNulls<BillMonth>(1) }
    val current = state.months.firstOrNull { it.month == state.month }
    if (current != null) last[0] = current
    return if (state.isLoading) null else current ?: last[0]
}

@Composable
private fun listMotion(state: PlannedPaymentsScreenState): ListMotion {
    val before = remember { arrayOf(state.month) }
    val isNewMonth = remember(state.month, state.day, state.isDoneOpen) {
        val changed = before[0] != state.month
        before[0] = state.month
        changed
    }
    val isShort = Kit.window.pendek
    return ListMotion(
        isNewMonth = isNewMonth,
        firstTop = if (isShort) FirstTopShort else FirstTop,
        firstBottom = if (isShort) FirstBottomShort else FirstBottom,
    )
}

/** A tap on an empty place of the page: rows and buttons take their own taps. */
private fun Modifier.tapAway(isOn: Boolean, tap: State<() -> Unit>): Modifier =
    if (isOn) pointerInput(Unit) { detectTapGestures { tap.value() } } else this

@Composable
private fun Bar(shown: BillMonth?, onEvent: (PlannedPaymentsScreenEvent) -> Unit) {
    KitBar(
        title = stringResource(R.string.k3_common_subscriptions),
        onBack = { onEvent(PlannedPaymentsScreenEvent.Back) },
        mini = shown?.let { money(it.total, LocalBaseCurrency.current) },
    ) {
        BarIcon(R.drawable.kit_list, stringResource(R.string.k3_schedules_title), {
            onEvent(PlannedPaymentsScreenEvent.Open(AllSchedulesScreen))
        })
    }
}

/** "Harus dibayar" of the shown month, another month melts in at its place. */
@Composable
private fun Total(month: YearMonth, shown: BillMonth?, onEvent: (PlannedPaymentsScreenEvent) -> Unit) {
    AnimatedContent(
        targetState = shown,
        contentKey = { it?.month },
        transitionSpec = { fadeIn(kitFade(Melt, MeltDelay)) togetherWith fadeOut(kitFade(MeltOut)) },
        contentAlignment = Alignment.TopCenter,
        label = "total",
    ) { total ->
        BigNumber(
            value = total?.total,
            label = stringResource(R.string.k3_common_to_pay),
            onClick = { onEvent(PlannedPaymentsScreenEvent.Open(BalanceForecastScreen(month))) },
            opens = KitOpens.Page,
            bottom = if (Kit.window.pendek) TotalBottomShort else TotalBottom,
            loadingText = LoadingNumber,
            isLabelLoading = total == null,
        )
    }
}

/** Two titles and their rows, nothing moves when the content arrives. */
@Composable
private fun LoadingBills(motion: ListMotion) {
    Skeleton {
        LoadingTitle(stringResource(R.string.k3_common_overdue), motion.firstTop, motion.firstBottom)
        SkeletonRows(1)
        LoadingTitle(stringResource(R.string.k3_common_upcoming), FirstTop, FirstBottom)
        SkeletonRows(LoadingRows)
    }
}

/** As wide as the title that comes, as high as its group header. */
@Composable
private fun LoadingTitle(title: String, top: Dp, bottom: Dp) {
    val measurer = rememberTextMeasurer()
    val size = measurer.measure(title, Kit.type.section).size
    val block = with(LocalDensity.current) { DpSize(size.width.toDp(), size.height.toDp()) }
    Box(
        Modifier
            .padding(top = top, bottom = bottom)
            .height(HeaderHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        SkeletonBox(block.width, block.height, radius = TitleRadius)
    }
}

/** After a new subscription: 700 ms after the page is there and nothing covers it. */
@Composable
private fun NotificationQuestion(asks: Boolean, onEvent: (PlannedPaymentsScreenEvent) -> Unit) {
    // The popup of the question stays after [asks] is off again
    var isNeeded by remember { mutableStateOf(false) }
    LaunchedEffect(asks) { if (asks) isNeeded = true }
    if (!isNeeded) return
    val ask = rememberNotificationAsk()
    val send by rememberUpdatedState(onEvent)
    val isCovered = LocalKitOverlay.current.isCovered
    LaunchedEffect(asks, isCovered) {
        if (asks && !isCovered) {
            delay(AskAfter)
            send(PlannedPaymentsScreenEvent.AskedNotification)
            ask(NotificationKind.Bills) { send(PlannedPaymentsScreenEvent.AllowNotifications) }
        }
    }
}
