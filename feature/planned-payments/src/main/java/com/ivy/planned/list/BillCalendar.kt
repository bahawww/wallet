package com.ivy.planned.list

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: for the letter made with Kit.type.style
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitLogo
import com.ivy.ui.kit.KitLogoTint
import com.ivy.ui.kit.benda.CalendarMark
import com.ivy.ui.kit.benda.CalendarMonth
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.TearCalendar
import com.ivy.ui.kit.benda.calendarHeight
import com.ivy.ui.kit.benda.dayOffset
import com.ivy.ui.kit.benda.markTilt
import com.ivy.ui.kit.frame.CalendarPaperSpec
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.rememberCalendarFly
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.kitBillDay
import com.ivy.ui.kit.kitLogoOf
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.TileUi
import kotlinx.collections.immutable.ImmutableList
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

private const val Slide = 420
private const val IconPart = .55f
private const val LetterSize = 18
private const val LetterSpacing = -.03f
private const val SwipeRatio = 1.4f

private val SwipeFar = 40.dp
private val MarkSide = 35.dp
private val MarkSideShared = 33.dp
private val Button = 44.dp
private val ButtonTop = 12.dp
private val ButtonTopShort = 7.dp
private val PreviousRight = 52.dp
private val NextRight = 8.dp
private val CellHeight = 48.dp
private val TileMiddle = 22.dp
private const val GridSide = 24f
private const val Week = 7

/**
 * The wall calendar with what is the caller's: the swipe, the two month buttons and the marked dates.
 * [onDay] gets where the tile of the date is in the window.
 */
@Composable
internal fun BillCalendar(
    months: ImmutableList<BillMonth>,
    month: YearMonth,
    today: LocalDate,
    picked: Int?,
    onMonth: (YearMonth) -> Unit,
    onDay: (day: Int, from: SpreadStart) -> Unit,
) {
    val compact = Kit.window.pendek
    val first = YearMonth.from(today)
    val current = ChronoUnit.MONTHS.between(first, month).toInt().coerceIn(0, MonthsAhead.toInt())
    val pages = calendarPages(months, today)
    val fontScale = LocalDensity.current.fontScale
    val height by animateDpAsState(
        targetValue = calendarHeight(pages[current].rows, fontScale, compact).dp,
        animationSpec = if (Kit.calm) snap() else kitTween(Slide),
        label = "calendar",
    )
    val locale = kitLocale()
    val previous = if (current > 0) month.minusMonths(1) else null
    val next = if (current < pages.lastIndex) month.plusMonths(1) else null

    val toPrevious = rememberUpdatedState(previous?.let { { onMonth(it) } })
    val toNext = rememberUpdatedState(next?.let { { onMonth(it) } })

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(height)
            .swipeMonths(toPrevious, toNext)
    ) {
        val width = maxWidth
        val ink = PaperInk.of(Kit.colors.isDark)
        val calFly = rememberCalendarFly(
            spec = CalendarPaperSpec(
                radius = 22f,
                stack = true,
                ringCount = 11,
                alignTop = true,
                scaleToWidth = true,
            ),
            ink = ink,
        )
        Box(Modifier.wrapContentHeight(Alignment.Top, unbounded = true)) {
            TearCalendar(
                months = pages,
                current = current,
                selected = picked ?: 0,
                weekdays = DayOfWeek.entries.map { it.getDisplayName(TextStyle.SHORT_STANDALONE, locale) },
                ink = ink,
                text = Kit.type.paint,
                modifier = calFly.modifier,
                compact = compact,
                hideChrome = calFly.hideChrome,
                contentModifier = calFly.contentModifier,
            )
            // Says the new month after it changes
            val title = "${pages[current].name} ${pages[current].year}"
            Box(
                Modifier
                    .size(DpSize(width / 2, Button))
                    .padding(start = NextRight)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = title
                    }
            )
            val shown = months.firstOrNull { it.month == month }
            Dates(pages[current], month, shown, picked, today, width, compact, onDay)
            val top = if (compact) ButtonTopShort else ButtonTop
            MonthButton(stringResource(R.string.k3_input_date_prev_month), previous != null, top, PreviousRight) {
                previous?.let(onMonth)
            }
            MonthButton(stringResource(R.string.k3_input_date_next_month), next != null, top, NextRight) {
                next?.let(onMonth)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.MonthButton(
    name: String,
    enabled: Boolean,
    top: Dp,
    right: Dp,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .align(Alignment.TopEnd)
            .padding(top = top, end = right)
            .size(Button)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = name }
    )
}

/** The cells over the grid: a marked date can be tapped and says what is due, the others are only read. */
@Composable
private fun BoxScope.Dates(
    page: CalendarMonth,
    month: YearMonth,
    shown: BillMonth?,
    picked: Int?,
    today: LocalDate,
    width: Dp,
    compact: Boolean,
    onDay: (Int, SpreadStart) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val cell = (width - GridSide.dp) / Week
    val todayName = stringResource(R.string.k3_common_today)
    for (day in 1..page.days) {
        val at = page.dayOffset(day, width.value, fontScale, compact)
        val modifier = Modifier.offset(at.x.dp, at.y.dp).size(cell, CellHeight)
        val marked = shown?.days?.firstOrNull { it.day == day }
        if (marked == null) {
            val read = if (day == page.today) stringResource(R.string.k3_common_pair, "$day", todayName) else "$day"
            Box(modifier.semantics { contentDescription = read })
        } else {
            MarkedDate(marked, month.atDay(day), today, day == picked, cell, onDay, modifier)
        }
    }
}

@Composable
private fun MarkedDate(
    mark: BillDay,
    date: LocalDate,
    today: LocalDate,
    isPicked: Boolean,
    cell: Dp,
    onDay: (Int, SpreadStart) -> Unit,
    modifier: Modifier = Modifier,
) {
    val names = mark.bills.map { billName(it) }.joinToString()
    val words = listOf(kitBillDay(date, today, kitLocale()), names, spokenMoney(dayTotal(mark.bills))).joinToString()
    val read = when {
        mark.isDone -> stringResource(R.string.k3_subs_a11y_finished, words)
        mark.isLate -> stringResource(R.string.k3_subs_a11y_overdue, words)
        else -> words
    }
    val place = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val tilt = if (mark.bills.size == 1) markTilt(mark.day) else 0f
    val middle = with(LocalDensity.current) { Offset((cell / 2).toPx(), TileMiddle.toPx()) }
    Box(
        modifier
            .onGloballyPositioned { place.value = it }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
            ) {
                val corner = place.value?.takeIf { it.isAttached }?.positionInWindow() ?: Offset.Zero
                onDay(mark.day, SpreadStart(corner + middle, tilt))
            }
            .semantics {
                contentDescription = read
                selected = isPicked
            }
    )
}

/** Left = the next month. Over 40 dp and clearly more sideways than up or down, so that the page still scrolls. */
private fun Modifier.swipeMonths(previous: State<(() -> Unit)?>, next: State<(() -> Unit)?>): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var moved = Offset.Zero
            var isDown = true
            while (isDown) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                if (change != null) {
                    moved += change.positionChangeIgnoreConsumed()
                    val isSideways = abs(moved.x) > SwipeRatio * abs(moved.y)
                    // Takes the finger away from the dates and from the scroll of the page
                    if (isSideways && abs(moved.x) > viewConfiguration.touchSlop) change.consume()
                    val isSwiped = isSideways && abs(moved.x) > SwipeFar.toPx()
                    if (change.changedToUpIgnoreConsumed() && isSwiped) {
                        (if (moved.x < 0) next else previous).value?.invoke()
                    }
                }
                isDown = change != null && !change.changedToUpIgnoreConsumed()
            }
        }
    }

/** The 25 sheets. Only the months that are calculated have marks. */
@Composable
private fun calendarPages(months: ImmutableList<BillMonth>, today: LocalDate): List<CalendarMonth> {
    val locale = kitLocale()
    val first = YearMonth.from(today)
    val marks = months.associate { month ->
        month.month to month.days.map { day ->
            CalendarMark(
                day = day.day,
                done = day.isDone,
                late = day.isLate,
                tiles = day.bills.map { bill ->
                    val tile = billTile(bill)
                    val side = if (day.bills.size > 1) MarkSideShared else MarkSide
                    @Composable { Glyph(tile, side) }
                },
            )
        }
    }
    return (0..MonthsAhead).map { index ->
        val month = first.plusMonths(index)
        calendarMonth(month, locale, today.takeIf { index == 0L }?.dayOfMonth ?: 0, marks[month].orEmpty())
    }
}

private fun calendarMonth(month: YearMonth, locale: Locale, today: Int, marks: List<CalendarMark>): CalendarMonth {
    val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    return CalendarMonth(
        name = name.replaceFirstChar { it.uppercase(locale) },
        year = month.year.toString(),
        days = month.lengthOfMonth(),
        lead = month.atDay(1).dayOfWeek.value - 1,
        prevDays = month.minusMonths(1).lengthOfMonth(),
        today = today,
        marks = marks,
    )
}

/** What stands on the tile of a date: the logo, else the icon, else the first letter. */
@Composable
private fun Glyph(tile: TileUi, side: Dp) {
    val logo = (tile as? TileUi.Service)?.let { kitLogoOf(it.name) }
    val icon = (tile as? TileUi.Service)?.fallback
    when {
        logo != null -> Logo(logo, side)
        icon != null -> Icon(icon, side)
        else -> BasicText(
            text = (tile as? TileUi.Service)?.name?.trim()?.take(1)?.uppercase().orEmpty(),
            style = Kit.type.style(LetterSize, 1f, 1f, FontWeight.SemiBold, LetterSpacing) // kit-ok: the letter of 03
                .copy(color = Kit.colors.on),
            maxLines = 1,
        )
    }
}

@Composable
private fun Logo(logo: KitLogo, side: Dp) {
    val colors = Kit.colors
    val isWhite = logo.tint == KitLogoTint.On || logo.tint == KitLogoTint.WhiteInDark && colors.isDark
    Image(
        painter = painterResource(if (colors.isDark) logo.darkRes ?: logo.res else logo.res),
        contentDescription = null,
        modifier = Modifier.size(side * logo.part),
        colorFilter = if (isWhite) ColorFilter.tint(colors.on) else null,
    )
}

@Composable
private fun Icon(@DrawableRes res: Int, side: Dp) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        modifier = Modifier.size(side * IconPart),
        colorFilter = ColorFilter.tint(Kit.colors.on),
    )
}
