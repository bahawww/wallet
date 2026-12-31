package com.ivy.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.domain.RootScreen
import com.ivy.home.customerjourney.CustomerJourneyCardsProvider
import com.ivy.legacy.ui.kit.tile
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MonthSummaryScreen
import com.ivy.navigation.OnboardingScreen
import com.ivy.navigation.IntroStart
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.navigation.isPaneSelected
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.benda.DateTile
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.component.KitOpens
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.component.kitPressScale
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.frame.CalendarPaperSpec
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.rememberCalendarFly
import com.ivy.ui.kit.input.BillRow
import com.ivy.ui.kit.kitDate
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.widget.transaction.AddTransactionWidgetCompact
import java.time.format.DateTimeFormatter

private val CloseRoom = 48.dp
private val CloseOut = 13.dp
private val CloseIcon = 18.dp
private val ArrowGap = 8.dp
private val OverdueRowHeight = 56.dp

/** Short screens draw the invitation rows shorter than KitSize.Row, as the pictures show. */
private val InviteRowShort = 58.dp
private val PillsStart = KitSize.Tile + KitSize.RowGap
private val PillsTop = 2.dp
private val PillsBottom = 8.dp
private val PillGap = 8.dp
private val NarrowPillGap = 6.dp
private val NarrowPillSide = 11.dp
private val NarrowScreen = 380.dp
private val OverdueFrom = 10.dp
private const val OpenMillis = 360
private const val CloseMillis = 280
private const val ArrowMillis = 300
private const val HalfTurn = 180f

@Composable
internal fun DoorRow(door: Door, list: HomeList, modifier: Modifier = Modifier) {
    when (door) {
        Door.Summary -> SummaryRow(list, modifier)
        Door.Overdue -> OverdueBlock(list, modifier)
        is Door.Fill -> FillRow(door.account, list, modifier)
        Door.PickSetup -> PickSetupRow(list, modifier)
        Door.AddSubscription -> AddSubscriptionRow(list, modifier)
        is Door.Subscriptions -> SubscriptionsRow(door.next, list, modifier)
        Door.Widget -> WidgetRow(list, modifier)
        Door.FirstTransaction -> FirstTransactionRow(list, modifier)
    }
}

/** A tear-off day: the day of the month, or the short name of a month. */
@Composable
private fun DayTile(
    label: String,
    modifier: Modifier = Modifier,
    flyAsCalendar: Boolean = false,
) {
    val ink = PaperInk.of(Kit.colors.isDark)
    if (flyAsCalendar) {
        val calFly = rememberCalendarFly(
            spec = CalendarPaperSpec(radius = 12f, stack = false, ringCount = 2, isPins = true),
            ink = ink,
        )
        DateTile(
            label = label,
            ink = ink,
            text = Kit.type.paint,
            modifier = modifier.then(calFly.modifier),
            hideChrome = calFly.hideChrome,
            contentModifier = calFly.contentModifier,
        )
    } else {
        DateTile(label, ink, Kit.type.paint, modifier)
    }
}

@Composable
private fun SummaryRow(list: HomeList, modifier: Modifier = Modifier) {
    val month = (list.state.period as? KitPeriod.Month)?.name ?: return
    val difference = list.state.income - list.state.spent
    KitRow(
        title = stringResource(R.string.k3_home_summary),
        modifier = modifier,
        tile = { DayTile(month.format(DateTimeFormatter.ofPattern("MMM", kitLocale()))) },
        subtitle = stringResource(R.string.k3_common_difference),
        value = money(difference, sign = KitSign.Both, isIncome = difference > 0),
        opens = KitOpens.Page,
        selected = isPaneSelected { it is MonthSummaryScreen && it.month == month },
        onClick = { list.onEvent(HomeEvent.Open(MonthSummaryScreen(month))) },
    )
}

@Composable
private fun SubscriptionsRow(next: BillUi?, list: HomeList, modifier: Modifier = Modifier) {
    val day = next?.due ?: list.shown.today
    val below = next?.let {
        stringResource(R.string.k3_common_pair, it.name, kitDate(it.due, list.shown.today, kitLocale()))
    }
    KitRow(
        title = stringResource(R.string.k3_common_subscriptions),
        modifier = modifier,
        tile = { DayTile(day.dayOfMonth.toString(), flyAsCalendar = true) },
        subtitle = below,
        value = next?.let { money(it.amount, it.currency) },
        opens = KitOpens.Page,
        selected = isPaneSelected { it == PlannedPaymentsScreen },
        onClick = { list.onEvent(HomeEvent.Open(PlannedPaymentsScreen)) },
    )
}

@Composable
private fun FirstTransactionRow(list: HomeList, modifier: Modifier = Modifier) {
    KitRow(
        title = stringResource(R.string.k3_frame_first_transaction),
        modifier = modifier,
        tile = { PlainTile(R.drawable.kit_plus) },
        minHeight = if (list.isShort) InviteRowShort else KitSize.Row,
        onClick = {
            list.onEvent(HomeEvent.Open(EditTransactionScreen(null, TransactionType.EXPENSE)))
        },
    )
}

@Composable
private fun FillRow(account: AccountUi, list: HomeList, modifier: Modifier = Modifier) {
    val icon = (account.tile() as TileUi.Account).res
    KitRow(
        title = stringResource(R.string.k3_account_fill, account.name),
        modifier = modifier,
        tile = { PlainTile(icon) },
        minHeight = if (list.isShort) InviteRowShort else KitSize.Row,
        onClick = { list.sheets.fill = account },
    )
}

@Composable
private fun PickSetupRow(list: HomeList, modifier: Modifier = Modifier) {
    val title = stringResource(R.string.k3_home_tip_choose)
    Dismissible(title, onDismiss = { list.onEvent(HomeEvent.DismissPickSetup) }, modifier) {
        KitRow(
            title = title,
            modifier = it,
            tile = { PlainTile(R.drawable.kit_grid) },
            onClick = { list.onEvent(HomeEvent.Open(OnboardingScreen(IntroStart.Accounts))) },
        )
    }
}

@Composable
private fun AddSubscriptionRow(list: HomeList, modifier: Modifier = Modifier) {
    val title = stringResource(R.string.k3_common_add_subscription)
    Dismissible(
        title = title,
        onDismiss = {
            list.onEvent(
                HomeEvent.DismissCustomerJourneyCard(CustomerJourneyCardsProvider.PlannedPaymentCard)
            )
        },
        modifier = modifier,
    ) {
        KitRow(
            title = title,
            modifier = it,
            tile = { DayTile(list.shown.today.dayOfMonth.toString(), flyAsCalendar = true) },
            onClick = {
                list.onEvent(HomeEvent.Open(EditPlannedScreen(null, TransactionType.EXPENSE)))
            },
        )
    }
}

@Composable
private fun WidgetRow(list: HomeList, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val title = stringResource(R.string.k3_home_tip_widget)
    Dismissible(
        title = title,
        onDismiss = {
            list.onEvent(HomeEvent.DismissCustomerJourneyCard(CustomerJourneyCardsProvider.WidgetCard))
        },
        modifier = modifier,
    ) {
        KitRow(
            title = title,
            modifier = it,
            tile = { PlainTile(R.drawable.kit_widget) },
            onClick = { (context as? RootScreen)?.pinWidget(AddTransactionWidgetCompact::class.java) },
        )
    }
}

/** An invitation with a x that sends it away for good. */
@Composable
private fun Dismissible(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    row: @Composable (Modifier) -> Unit,
) {
    Box(modifier) {
        row(Modifier.padding(end = CloseRoom))
        val interaction = remember { MutableInteractionSource() }
        val close = stringResource(R.string.k3_home_tip_close, title)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = CloseOut)
                .size(KitSize.Touch)
                .kitPressScale(interaction)
                .clickable(interaction, indication = null, role = Role.Button, onClick = onDismiss)
                .semantics { contentDescription = close },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.kit_x),
                contentDescription = null,
                modifier = Modifier.size(CloseIcon),
                colorFilter = ColorFilter.tint(Kit.colors.on2),
            )
        }
    }
}

/** "Telat": one row, its bills and their pills open below it. */
@Composable
private fun OverdueBlock(list: HomeList, modifier: Modifier = Modifier) {
    val bills = list.state.overdue
    val oldest = bills.firstOrNull() ?: return
    val isOpen = list.state.isOverdueExpanded
    val single = bills.size == 1
    Column(modifier) {
        OverdueRow(list, oldest)
        val from = with(LocalDensity.current) { OverdueFrom.roundToPx() }
        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(kitTween(OpenMillis)) + expandVertically(kitTween(OpenMillis)) +
                slideInVertically(kitTween(OpenMillis)) { -from },
            exit = fadeOut(kitTween(CloseMillis)) + shrinkVertically(kitTween(CloseMillis)) +
                slideOutVertically(kitTween(CloseMillis)) { -from },
        ) {
            Column {
                if (single) {
                    BillActionPills(oldest, list)
                } else {
                    bills.forEach { bill ->
                        BillRow(
                            bill = bill,
                            onClick = { list.onEvent(HomeEvent.OpenBill(bill.id)) },
                            minHeight = OverdueRowHeight,
                            selected = isPaneSelected { it.opens(bill) },
                        )
                        BillActionPills(bill, list)
                    }
                    SkipAllPill(list)
                }
            }
        }
    }
}

@Composable
private fun OverdueRow(list: HomeList, oldest: BillUi) {
    val bills = list.state.overdue
    val isOpen = list.state.isOverdueExpanded
    val single = bills.size == 1
    val base = LocalBaseCurrency.current
    val subtitle = if (single) {
        stringResource(R.string.k3_common_pair, oldest.name, kitDate(oldest.due, list.shown.today, kitLocale()))
    } else {
        pluralStringResource(R.plurals.k3_common_count_bills, bills.size, bills.size)
    }
    val value = if (single) {
        money(
            value = oldest.amount,
            currency = oldest.currency,
            sign = if (oldest.isIncome) KitSign.Both else KitSign.None,
            isIncome = oldest.isIncome,
        )
    } else {
        // What comes in takes away from what goes out; without a rate a bill does not count
        val sum = bills.sumOf {
            val amount = it.converted ?: it.amount.takeIf { _ -> it.currency == base } ?: 0.0
            if (it.isIncome) amount else -amount
        }
        money(
            value = kotlin.math.abs(sum),
            sign = if (sum > 0) KitSign.Both else KitSign.None,
            isIncome = sum > 0,
        )
    }
    val state = stringResource(
        if (isOpen) R.string.k3_common_a11y_expanded else R.string.k3_common_a11y_collapsed
    )
    KitRow(
        title = stringResource(R.string.k3_common_overdue),
        modifier = Modifier.semantics { stateDescription = state },
        tile = { DayTile(oldest.due.dayOfMonth.toString()) },
        subtitle = subtitle,
        value = value,
        subvalue = oldest.account.takeIf { single },
        end = { FoldArrow(isOpen) },
        onClick = { list.onEvent(HomeEvent.SetOverdueExpanded(!isOpen)) },
    )
}

@Composable
private fun FoldArrow(isOpen: Boolean) {
    val turn by animateFloatAsState(
        targetValue = if (isOpen) HalfTurn else 0f,
        animationSpec = kitTween(ArrowMillis),
        label = "arrow",
    )
    // Closer to the amount than the other parts of a row are to each other
    Image(
        painter = painterResource(R.drawable.kit_down),
        contentDescription = null,
        // Narrower than the icon: it reaches into the gap, closer to the amount than the other parts of a row
        modifier = Modifier
            .width(KitSize.IconGo - (KitSize.RowGap - ArrowGap))
            .wrapContentWidth(Alignment.End, unbounded = true)
            .size(KitSize.IconGo)
            .rotate(turn),
        colorFilter = ColorFilter.tint(Kit.colors.on4),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pills(modifier: Modifier = Modifier, content: @Composable (side: Dp) -> Unit) {
    val isNarrow = Kit.window.size.width <= NarrowScreen
    val gap = if (isNarrow) NarrowPillGap else PillGap
    FlowRow(
        modifier = modifier.padding(start = PillsStart, top = PillsTop, bottom = PillsBottom),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        content(if (isNarrow) NarrowPillSide else Dp.Unspecified)
    }
}

/** "Catat bayar" and "Skip". */
@Composable
private fun BillActionPills(bill: BillUi, list: HomeList) {
    val pay = stringResource(
        if (bill.isIncome) R.string.k3_input_bill_get else R.string.k3_input_bill_pay
    )
    val skip = stringResource(R.string.k3_common_skip)
    Pills { side ->
        KitPill(
            text = pay,
            onClick = { list.onEvent(HomeEvent.PayOrGetPlanned(bill.id, list.toasts.recorded)) },
            name = "$pay ${bill.name}",
            side = side,
        )
        KitPill(
            text = skip,
            onClick = { list.onEvent(HomeEvent.SkipPlanned(bill.id, list.toasts.skipped)) },
            name = "$skip ${bill.name}",
            side = side,
        )
    }
}

@Composable
private fun SkipAllPill(list: HomeList) {
    Pills { side ->
        KitPill(
            text = stringResource(R.string.k3_input_bill_skip_all),
            onClick = { list.sheets.isSkippingAll = true },
            side = side,
        )
    }
}
