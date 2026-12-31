package com.ivy.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.ExchangeRatesScreen
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.LoansScreen
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.navigation.SavingsGoalsScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.SettingsScreen
import com.ivy.navigation.TemplatesScreen
import com.ivy.navigation.PaneDefault
import com.ivy.navigation.isPaneSelected
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.paperPad
import com.ivy.ui.kit.benda.wireRings
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.CalendarPaperSpec
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.paneMark
import com.ivy.ui.kit.frame.rememberCalendarFly
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.kitBillDay
import com.ivy.ui.kit.kitTween
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val CalendarWidth = 148.dp
private val CalendarSide = 14.dp
private val CalendarTop = 22.dp
private val CalendarBottom = 14.dp
private val RingsSide = 2.dp
private val ButtonTop = 24.dp
private val ButtonBottom = 26.dp
private val NextTop = 30.dp
private val NameTop = 3.dp
private val SmallSkeleton = 110.dp
private val NameSkeleton = 150.dp
private val SkeletonHeight = 11.dp
private const val PressedScale = .97f
private const val PressMillis = 320
private const val Rings = 3
private const val DateSize = 76

// "Shifted .05em left" of the mockup, whose browser puts all of the letter spacing after a digit
private const val DateSpacing = -.06f
private const val DateShift = .02f
private const val SmallSize = 14
private const val SmallLine = 1.3f
private const val NextBase = 8f
private const val NextPerScale = 12f
private const val DayBase = 4f
private const val DayPerScale = 10f
private const val NextSpacing = -.03f
private const val SmallSpacing = -.017f
private const val NextSide = .22f

private class MenuLink(val label: Int, val icon: Int, val screen: Screen)

private val Menu = listOf(
    MenuLink(R.string.k3_common_budget, R.drawable.kit_budget, BudgetScreen),
    MenuLink(R.string.k3_common_debts, R.drawable.kit_loan, LoansScreen),
    MenuLink(R.string.k3_common_goals, R.drawable.kit_goal, SavingsGoalsScreen),
    MenuLink(R.string.k3_common_templates, R.drawable.kit_template, TemplatesScreen),
)

private val Manage = listOf(
    MenuLink(R.string.k3_common_categories, R.drawable.kit_category, CategoriesScreen),
    MenuLink(R.string.k3_common_rates, R.drawable.kit_rates, ExchangeRatesScreen),
    MenuLink(
        R.string.k3_common_import_data,
        R.drawable.kit_import,
        ImportScreen(launchedFromOnboarding = false)
    ),
    MenuLink(R.string.k3_common_settings, R.drawable.kit_settings, SettingsScreen),
)

@Composable
fun BoxWithConstraintsScope.MoreTab() {
    val viewModel: MoreViewModel = screenScopedViewModel()
    val nav = navigation()
    PaneDefault(screen = PlannedPaymentsScreen, emptyIcon = null)
    MoreUi(state = viewModel.uiState(), onOpen = nav::navigateTo)
}

@Composable
fun MoreUi(state: MoreState, onOpen: (Screen) -> Unit, modifier: Modifier = Modifier) {
    KitPage(bar = { KitBar(title = stringResource(R.string.k3_common_more)) }, modifier = modifier) {
        item(key = "next") { NextSubscription(state) { onOpen(PlannedPaymentsScreen) } }
        Menu.forEach { link ->
            item(key = link.label) { MenuRow(link, onOpen) }
        }
        item(key = "manage") { DayHeader(stringResource(R.string.k3_more_manage)) }
        Manage.forEach { link ->
            item(key = link.label) { MenuRow(link, onOpen) }
        }
    }
}

@Composable
private fun MenuRow(link: MenuLink, onOpen: (Screen) -> Unit) {
    KitRow(
        title = stringResource(link.label),
        tile = { PlainTile(link.icon) },
        selected = isPaneSelected { it == link.screen },
        onClick = { onOpen(link.screen) },
    )
}

/** The calendar and what stands below it are one button. */
@Composable
private fun NextSubscription(state: MoreState, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) PressedScale else 1f,
        animationSpec = kitTween(PressMillis),
        label = "press",
    )
    val next = state.next.takeUnless { state.isLoading }
    val spoken = spokenNext(state.today, next)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .paneMark(
                selected = isPaneSelected { it == PlannedPaymentsScreen },
                radius = 24.dp,
                top = 10.dp,
                side = 8.dp,
                bottom = 12.dp,
            )
            .clickable(interaction, indication = null, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            }
            .padding(top = ButtonTop, bottom = ButtonBottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Calendar(
            date = next?.date ?: state.today,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        )
        Spacer(Modifier.height(NextTop))
        when {
            state.isLoading -> Loading()
            next == null -> BasicText(
                text = stringResource(R.string.k3_common_subscriptions),
                style = nameStyle().copy(color = Kit.colors.on),
            )

            else -> Next(next)
        }
    }
}

@Composable
private fun spokenNext(today: LocalDate, next: NextBill?): String {
    if (next == null) return stringResource(R.string.k3_common_subscriptions)
    return stringResource(
        R.string.k3_more_next_a11y,
        next.name ?: stringResource(R.string.k3_common_expense),
        spokenMoney(money(next.amount, next.currency)),
        kitBillDay(next.date, today, kitLocale()),
    )
}

@Composable
private fun Calendar(date: LocalDate, modifier: Modifier = Modifier) {
    val ink = PaperInk.of(Kit.colors.isDark)
    val calFly = rememberCalendarFly(
        spec = CalendarPaperSpec(radius = 22f, stack = true, ringCount = Rings, ringSide = RingsSide.value),
        ink = ink,
    )
    Box(
        modifier
            .width(CalendarWidth)
            .then(calFly.modifier)
            .paperPad(ink, show = { !calFly.hideChrome() })
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(horizontal = RingsSide)
                .wireRings(Rings, show = { !calFly.hideChrome() })
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(calFly.contentModifier)
                .padding(
                    start = CalendarSide,
                    end = CalendarSide,
                    top = CalendarTop,
                    bottom = CalendarBottom,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(
                text = DateTimeFormatter.ofPattern("EEEE", kitLocale()).format(date),
                style = Kit.type.style(
                    size = DayBase + DayPerScale * Kit.type.k,
                    scale = 1f,
                    lineHeight = SmallLine, // kit-ok: size of the mockup
                    weight = FontWeight.Medium, // kit-ok: size of the mockup
                    spacing = SmallSpacing,
                ).copy(color = Kit.colors.on2),
            )
            val dateStyle = Kit.type.style(
                size = DateSize,
                scale = 1f,
                lineHeight = 1f, // kit-ok: size of the mockup
                weight = FontWeight.SemiBold, // kit-ok: size of the mockup
                spacing = DateSpacing,
                tabular = true,
            )
            val shift = with(LocalDensity.current) { (dateStyle.fontSize * DateShift).toDp() }
            BasicText(
                text = date.dayOfMonth.toString(),
                modifier = Modifier.shiftX(shift),
                style = dateStyle.copy(color = Kit.colors.on),
            )
        }
    }
}

private fun Modifier.shiftX(by: Dp): Modifier = graphicsLayer { translationX = by.toPx() }

@Composable
private fun smallStyle(): TextStyle = Kit.type.style(
    size = SmallSize,
    scale = Kit.type.k,
    lineHeight = SmallLine, // kit-ok: size of the mockup
    weight = FontWeight.Medium, // kit-ok: size of the mockup
    spacing = SmallSpacing,
)

@Composable
private fun nameStyle(): TextStyle = Kit.type.style(
    size = NextBase + NextPerScale * Kit.type.k,
    scale = 1f,
    lineHeight = SmallLine, // kit-ok: size of the mockup
    weight = FontWeight.SemiBold, // kit-ok: size of the mockup
    spacing = NextSpacing,
)

/** The name and the amount on one line; a long name wraps and the amount goes down whole. */
@Composable
private fun Next(next: NextBill) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(
            text = stringResource(R.string.k3_more_next),
            style = smallStyle().copy(color = Kit.colors.on2),
        )
        Spacer(Modifier.height(NameTop))
        val name = nameStyle()
        val side = with(LocalDensity.current) { (name.fontSize * NextSide).toDp() }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            BasicText(
                text = next.name ?: stringResource(R.string.k3_common_expense),
                modifier = Modifier.padding(horizontal = side),
                style = name.copy(color = Kit.colors.on, textAlign = TextAlign.Center),
            )
            BasicText(
                text = money(next.amount, next.currency),
                modifier = Modifier.padding(horizontal = side),
                style = name.copy(color = Kit.colors.on2, fontWeight = FontWeight.Medium), // kit-ok: size of the mockup
            )
        }
    }
}

/** Two blocks in the middle of the two lines, so that nothing moves when the bill is there. */
@Composable
private fun Loading() {
    val density = LocalDensity.current
    val small = with(density) { (smallStyle().fontSize * SmallLine).toDp() }
    val name = with(density) { (nameStyle().fontSize * SmallLine).toDp() }
    Skeleton {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.height(small), contentAlignment = Alignment.Center) {
                SkeletonBox(SmallSkeleton, SkeletonHeight)
            }
            Spacer(Modifier.height(NameTop))
            Box(Modifier.height(name), contentAlignment = Alignment.Center) {
                SkeletonBox(NameSkeleton, SkeletonHeight)
            }
        }
    }
}
