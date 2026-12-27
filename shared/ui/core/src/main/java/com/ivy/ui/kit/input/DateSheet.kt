package com.ivy.ui.kit.input

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitBleed
import com.ivy.ui.kit.frame.kitIs24Hours
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.kitTime
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.time.hourSeparator
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.roundToInt

private val HeadHeight = 40.dp
private val ArrowReach = 13.dp
private val NamesTop = 8.dp
private val NamesBottom = 4.dp
private val GridHeight = 288.dp
private val DayCircle = 40.dp
private val DotSize = 4.dp
private val DotBelow = 13.dp
private val NarrowWindow = 384.dp
private val NarrowBleed = 8.dp
private val MonthShape = RoundedCornerShape(20.dp)
private val MonthTop = 8.dp
private val MonthGapX = 6.dp
private val MonthGapY = 4.dp
private val TimeRow = 48.dp
private val TimeRowTouch = 54.dp
private val TimeRowDown = 4.dp
private const val MinWeeks = 5
private const val MonthFade = 200

/** [date] null = nothing chosen, the month of today. [min] and [max] are allowed days. [isMonths] = open on the 12 months. */
@Composable
fun DateSheet(
    title: String,
    date: LocalDate?,
    onSave: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    min: LocalDate? = null,
    max: LocalDate? = null,
    isMonths: Boolean = false,
    action: @Composable RowScope.() -> Unit = {},
) {
    val overlay = LocalKitOverlay.current
    val view = LocalView.current
    val calendar = rememberCalendar(overlay.drafts[title] as? LocalDate ?: date, min, max, isMonths)
    var isMissing by remember { mutableStateOf(false) }
    val missing = stringResource(R.string.k3_input_need_field, title.lowercase(kitLocale()))

    KitSheet(
        title = if (isMissing && calendar.selected == null) missing else title,
        onDismiss = {
            val picked = calendar.selected
            if (picked == null || picked == date) overlay.drafts.remove(title) else overlay.drafts[title] = picked
            onDismiss()
        },
        action = action,
        button = {
            KitButton(stringResource(R.string.k3_common_save), {
                val picked = calendar.selected
                if (picked == null) {
                    isMissing = true
                    view.kitHaptic(KitHaptic.Reject)
                } else {
                    overlay.drafts.remove(title)
                    onSave(picked)
                }
            })
        },
    ) {
        Calendar(calendar)
    }
}

/** Follows 12 or 24 hours of the phone ([is24Hours] null). [isTyping] = open on the keys. */
@Composable
fun TimeSheet(
    title: String,
    time: LocalTime,
    onSave: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
    max: LocalTime? = null,
    is24Hours: Boolean? = null,
    isTyping: Boolean = false,
) {
    val overlay = LocalKitOverlay.current
    TimeSheetOf(
        title = title,
        time = overlay.drafts[title] as? LocalTime ?: time,
        onSave = {
            overlay.drafts.remove(title)
            onSave(it)
        },
        onClose = {
            if (it == time) overlay.drafts.remove(title) else overlay.drafts[title] = it
            onDismiss()
        },
        max = max,
        is24Hours = is24Hours ?: kitIs24Hours(),
        isTyping = isTyping,
    )
}

/** [onClose] gets what stood there when it was closed without "Simpan". */
@Composable
private fun TimeSheetOf(
    title: String,
    time: LocalTime,
    onSave: (LocalTime) -> Unit,
    onClose: (LocalTime) -> Unit,
    max: LocalTime?,
    is24Hours: Boolean,
    isTyping: Boolean,
) {
    val view = LocalView.current
    var picked by remember { mutableStateOf(time) }
    var typing by remember { mutableStateOf(isTyping) }
    var isLate by remember { mutableStateOf(false) }
    val late = max?.let { stringResource(R.string.k3_input_time_max, kitTime(it)) }

    fun pick(new: LocalTime) {
        if (new != picked) isLate = false
        picked = new
    }

    KitSheet(
        title = late?.takeIf { isLate } ?: title,
        onDismiss = { onClose(picked) },
        button = {
            KitButton(stringResource(R.string.k3_common_save), {
                if (max != null && picked > max) {
                    isLate = true
                    view.kitHaptic(KitHaptic.Reject)
                } else {
                    onSave(picked)
                }
            })
        },
    ) {
        if (typing) {
            TypedTime(picked, ::pick, is24Hours) { typing = false }
        } else {
            TimeWheels(picked, ::pick, is24Hours) { typing = true }
        }
    }
}

/** Opens TimeSheet in its own place. [max] null = now. */
@Composable
fun DateTimeSheet(
    dateTime: LocalDateTime,
    onSave: (LocalDateTime) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.k3_common_date),
    max: LocalDateTime? = null,
) {
    val overlay = LocalKitOverlay.current
    val latest = max ?: kitNow()
    val start = overlay.drafts[title] as? LocalDateTime ?: dateTime
    val calendar = rememberCalendar(start.toLocalDate(), null, latest.toLocalDate(), false)
    var time by remember { mutableStateOf(start.toLocalTime()) }
    var isTiming by remember { mutableStateOf(false) }

    // The latest day can't be later than the time of now
    fun result(): LocalDateTime {
        val picked = LocalDateTime.of(calendar.selected ?: start.toLocalDate(), time)
        return if (picked > latest) latest else picked
    }

    val shown = result().toLocalTime()
    val timeName = stringResource(R.string.k3_common_time)
    if (isTiming) {
        TimeSheetOf(
            title = timeName,
            time = shown,
            onSave = {
                time = it
                isTiming = false
            },
            onClose = { isTiming = false },
            max = latest.toLocalTime().takeIf { calendar.selected == latest.toLocalDate() },
            is24Hours = kitIs24Hours(),
            isTyping = false,
        )
    } else {
        KitSheet(
            title = title,
            onDismiss = {
                val picked = result()
                if (picked == dateTime) overlay.drafts.remove(title) else overlay.drafts[title] = picked
                onDismiss()
            },
            button = {
                KitButton(stringResource(R.string.k3_common_save), {
                    overlay.drafts.remove(title)
                    onSave(result())
                })
            },
        ) {
            Calendar(calendar)
            // 48 of the sheet, the row itself a little lower
            DetailRow(
                label = timeName,
                value = kitTime(shown),
                modifier = Modifier.takes(TimeRow, TimeRowDown),
                minHeight = TimeRowTouch,
                onClick = { isTiming = true },
            )
        }
    }
}

private fun Modifier.takes(height: Dp, down: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val extra = (placeable.height - TimeRowTouch.roundToPx()).coerceAtLeast(0)
    layout(placeable.width, height.roundToPx() + extra) { placeable.place(0, down.roundToPx()) }
}

/** The month that is shown and the day that is chosen. */
private class CalendarState(
    date: LocalDate?,
    shown: YearMonth,
    val min: LocalDate?,
    val max: LocalDate?,
    isMonths: Boolean,
) {
    var selected by mutableStateOf(date)
    var month: YearMonth by mutableStateOf(shown)
    var isMonths by mutableStateOf(isMonths)

    fun allows(day: LocalDate): Boolean = (min == null || day >= min) && (max == null || day <= max)

    /** Some day between [from] and [to] is allowed. */
    fun allows(from: LocalDate, to: LocalDate): Boolean = (min == null || to >= min) && (max == null || from <= max)
}

@Composable
private fun rememberCalendar(date: LocalDate?, min: LocalDate?, max: LocalDate?, isMonths: Boolean): CalendarState {
    val today = kitNow().toLocalDate()
    return remember {
        val day = date ?: today.coerceIn(min ?: LocalDate.MIN, max ?: LocalDate.MAX)
        CalendarState(date, YearMonth.from(day), min, max, isMonths)
    }
}

/** Monday, for English what the region says. */
internal fun firstDayOfWeek(locale: Locale): DayOfWeek =
    if (locale.language == "en") WeekFields.of(locale).firstDayOfWeek else DayOfWeek.MONDAY

/** 04: with 384 or less the days reach 8 further on each side. */
@Composable
internal fun widerWhenNarrow(): Modifier =
    if (Kit.window.size.width <= NarrowWindow) Modifier.kitBleed(NarrowBleed) else Modifier

/** The head, then the days or the 12 months: both have the height of the days. */
@Composable
private fun Calendar(state: CalendarState) {
    CalendarHead(state)
    val months by animateFloatAsState(
        targetValue = if (state.isMonths) 1f else 0f,
        animationSpec = if (Kit.calm) snap() else kitFade(MonthFade),
        label = "months",
    )
    Box(Modifier.fillMaxWidth()) {
        val days = Modifier
            .graphicsLayer { alpha = 1f - months }
            .then(if (state.isMonths) Modifier.clearAndSetSemantics { } else Modifier)
        Box(days.then(widerWhenNarrow())) { Days(state) }
        if (state.isMonths || months > 0f) {
            Months(
                state,
                Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = months },
            )
        }
    }
}

@Composable
private fun CalendarHead(state: CalendarState) {
    val locale = kitLocale()
    val month = state.month
    val isMonths = state.isMonths
    val previous = if (isMonths) month.minusYears(1) else month.minusMonths(1)
    val next = if (isMonths) month.plusYears(1) else month.plusMonths(1)

    fun allows(other: YearMonth): Boolean = if (isMonths) {
        state.allows(LocalDate.of(other.year, 1, 1), LocalDate.of(other.year, 12, 31))
    } else {
        state.allows(other.atDay(1), other.atEndOfMonth())
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .kitBleed(ArrowReach)
            .height(HeadHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Arrow(
            icon = R.drawable.kit_left,
            name = stringResource(
                if (isMonths) R.string.k3_input_date_prev_year else R.string.k3_input_date_prev_month
            ),
            enabled = allows(previous),
            onClick = { state.month = previous },
        )
        val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
        val spoken = if (isMonths) {
            stringResource(R.string.k3_input_date_back_to_days)
        } else {
            stringResource(R.string.k3_input_date_pick_month, "$name ${month.year}")
        }
        val quiet = SpanStyle(color = Kit.colors.on2, fontWeight = FontWeight.Medium) // kit-ok: year w500 of 04
        BasicText(
            text = buildAnnotatedString {
                if (isMonths) {
                    append(month.year.toString())
                } else {
                    append("$name ")
                    withStyle(quiet) { append(month.year.toString()) }
                }
            },
            modifier = Modifier
                .weight(1f)
                .clickable(interactionSource = null, indication = null, role = Role.Button) {
                    state.isMonths = !isMonths
                }
                .semantics { contentDescription = spoken }
                .padding(vertical = 8.dp),
            style = Kit.type.bar.copy(color = Kit.colors.on, textAlign = TextAlign.Center),
            maxLines = 1,
        )
        Arrow(
            icon = R.drawable.kit_right,
            name = stringResource(
                if (isMonths) R.string.k3_input_date_next_year else R.string.k3_input_date_next_month
            ),
            enabled = allows(next),
            onClick = { state.month = next },
        )
    }
}

@Composable
internal fun Arrow(icon: Int, name: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .requiredSize(KitSize.Touch)
            .clickable(
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(KitSize.Icon),
            colorFilter = ColorFilter.tint(if (enabled) Kit.colors.on else Kit.colors.on3),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Days(state: CalendarState) {
    val locale = kitLocale()
    val colors = Kit.colors
    val type = Kit.type
    val month = state.month
    val first = firstDayOfWeek(locale)
    val lead = (month.atDay(1).dayOfWeek.value - first.value + 7) % 7
    val weeks = maxOf(MinWeeks, (lead + month.lengthOfMonth() + 6) / 7)
    val today = kitNow().toLocalDate()
    val spoken = remember(locale) { DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", locale) }
    val isLow = Kit.window.rendah
    val view = remember { BringIntoViewRequester() }
    if (isLow) {
        LaunchedEffect(month) { view.bringIntoView() }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(top = NamesTop, bottom = NamesBottom)) {
            val style = type.style(
                12,
                type.k,
                1.3f,
                FontWeight.Medium, // kit-ok: 12 of 04
                -.01f,
            )
            repeat(7) {
                BasicText(
                    text = first.plus(it.toLong()).getDisplayName(TextStyle.SHORT_STANDALONE, locale),
                    modifier = Modifier.weight(1f),
                    style = style.copy(color = colors.on2, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
        Column(Modifier.fillMaxWidth().height(GridHeight)) {
            repeat(weeks) { week ->
                val start = week * 7 - lead + 1
                val days = start until start + 7
                val hasSelected = state.selected?.let { YearMonth.from(it) == month && it.dayOfMonth in days } == true
                Row(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(if (hasSelected) Modifier.bringIntoViewRequester(view) else Modifier)
                ) {
                    days.forEach { number ->
                        if (number in 1..month.lengthOfMonth()) {
                            val day = month.atDay(number)
                            Day(
                                day = day,
                                name = day.format(spoken),
                                isSelected = day == state.selected,
                                isToday = day == today,
                                enabled = !state.isMonths && state.allows(day),
                                onClick = { state.selected = day },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Day(
    day: LocalDate,
    name: String,
    isSelected: Boolean,
    isToday: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Kit.colors
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = name
                selected = isSelected
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(DayCircle)
                .then(if (isSelected) Modifier.background(colors.pri, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            val cell = Kit.type.cell
            BasicText(
                text = day.dayOfMonth.toString(),
                modifier = Modifier.clearAndSetSemantics { },
                style = if (isSelected) {
                    cell.copy(color = colors.onpri, fontWeight = FontWeight.SemiBold) // kit-ok: w600 of 04
                } else {
                    cell.copy(color = if (enabled) colors.on else colors.on3)
                },
                maxLines = 1,
            )
        }
        if (isToday) {
            Box(
                Modifier
                    .padding(top = DotBelow * 2)
                    .size(DotSize)
                    .background(
                        when {
                            isSelected -> colors.onpri
                            enabled -> colors.on
                            else -> colors.on3
                        },
                        CircleShape,
                    )
            )
        }
    }
}

@Composable
private fun Months(state: CalendarState, modifier: Modifier = Modifier) {
    val locale = kitLocale()
    val colors = Kit.colors
    val year = state.month.year
    Column(
        modifier = modifier.padding(top = MonthTop),
        verticalArrangement = Arrangement.spacedBy(MonthGapY),
    ) {
        Month.entries.chunked(3).forEach { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(MonthGapX),
            ) {
                row.forEach { month ->
                    val other = YearMonth.of(year, month)
                    val enabled = state.isMonths && state.allows(other.atDay(1), other.atEndOfMonth())
                    val isShown = month == state.month.month
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(if (isShown) Modifier.background(colors.pri, MonthShape) else Modifier)
                            .clickable(
                                interactionSource = null,
                                indication = null,
                                enabled = enabled,
                                role = Role.Button,
                            ) {
                                state.month = other
                                state.isMonths = false
                            }
                            .semantics { selected = isShown },
                        contentAlignment = Alignment.Center,
                    ) {
                        val style = Kit.type.body
                        BasicText(
                            text = month.getDisplayName(TextStyle.FULL_STANDALONE, locale),
                            style = if (isShown) {
                                style.copy(color = colors.onpri, fontWeight = FontWeight.SemiBold) // kit-ok: w600
                            } else {
                                style.copy(color = if (enabled) colors.on else colors.on3)
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private val WheelRow = 44.dp
private val WheelWidth = 84.dp
private val SeparatorWidth = 16.dp
private val BandShape = RoundedCornerShape(14.dp)
private const val WheelRows = 5
private const val WheelSize = 26
private const val FullFrom = .4f
private const val FullTo = .6f
private const val Noon = 12

/** What a wheel leaves over is not for the pull of the sheet. */
private val KeepScroll = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

/** One wheel of 5 x 44: hours, "1 to 99", "hari, minggu, bulan, tahun". The gray band behind all wheels belongs to the sheet. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KitWheel(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    width: Dp,
    modifier: Modifier = Modifier,
    onTapSelected: (() -> Unit)? = null
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selected)
    val row = with(LocalDensity.current) { WheelRow.roundToPx() }
    val center by remember(row) {
        derivedStateOf {
            state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > row / 2) 1 else 0
        }
    }
    val select by rememberUpdatedState(onSelect)
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val calm = Kit.calm
    var isSet by remember { mutableIntStateOf(selected) }
    LaunchedEffect(state) {
        snapshotFlow { center }.drop(1).collect {
            // Not a step of the finger when the sheet moved the wheel itself
            if (it != isSet && it in items.indices) {
                isSet = it
                view.kitHaptic(KitHaptic.Tick)
                select(it)
            }
        }
    }
    LaunchedEffect(selected) {
        isSet = selected
        if (!state.isScrollInProgress && center != selected) state.scrollToItem(selected)
    }
    val style = wheelStyle()
    LazyColumn(
        state = state,
        modifier = modifier
            .width(width)
            .height(WheelRow * WheelRows)
            .nestedScroll(KeepScroll)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = selected.toFloat(),
                    range = 0f..items.lastIndex.toFloat(),
                    steps = (items.size - 2).coerceAtLeast(0),
                )
                stateDescription = items.getOrElse(selected) { "" }
                setProgress {
                    val to = it.roundToInt().coerceIn(items.indices)
                    scope.launch { state.scrollToItem(to) }
                    true
                }
            }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // Full between 40 and 60 percent, fading to the edges
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        FullFrom to Color.Black, // kit-ok: a mask, only its alpha counts
                        FullTo to Color.Black, // kit-ok: a mask
                        1f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
        contentPadding = PaddingValues(vertical = WheelRow * (WheelRows / 2)),
        flingBehavior = rememberSnapFlingBehavior(state),
    ) {
        items(items.size) { index ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WheelRow)
                    .clickable(interactionSource = null, indication = null) {
                        if (index == center) {
                            onTapSelected?.invoke()
                        } else {
                            scope.launch {
                                if (calm) state.scrollToItem(index) else state.animateScrollToItem(index)
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = items[index],
                    style = style.copy(color = if (index == center) Kit.colors.on else Kit.colors.on2),
                    maxLines = 1,
                )
            }
        }
    }
}

private fun two(number: Int): String = String.format(Locale.ROOT, "%02d", number)

/** The hours of a phone with 12 hours: 12, 1 .. 11. */
private fun hour12(hour: Int): Int = (hour + Noon - 1) % Noon + 1

private fun hourOf(hour12: Int, isAfternoon: Boolean): Int = hour12 % Noon + if (isAfternoon) Noon else 0

@Composable
private fun separator(): String = hourSeparator(kitLocale())

@Composable
private fun SeparatorText(text: String) {
    BasicText(
        text = text,
        modifier = Modifier.width(SeparatorWidth),
        style = wheelStyle().copy(color = Kit.colors.on, textAlign = TextAlign.Center),
        maxLines = 1,
    )
}

@Composable
private fun wheelStyle(): ComposeTextStyle {
    val type = Kit.type
    return type.style(WheelSize, type.kb, 1.3f, FontWeight.SemiBold, -.03f, tabular = true) // kit-ok: 26sb w600
}

@Composable
private fun TimeWheels(time: LocalTime, onChange: (LocalTime) -> Unit, is24Hours: Boolean, onType: () -> Unit) {
    val hours = remember(is24Hours) {
        if (is24Hours) (0..23).map(::two) else (0 until Noon).map { two(hour12(it)) }
    }
    val minutes = remember { (0..59).map(::two) }
    val hourName = stringResource(R.string.k3_input_time_hour)
    val minuteName = stringResource(R.string.k3_input_time_minute)
    val halfName = stringResource(R.string.k3_input_time_ampm)
    val current by rememberUpdatedState(time)
    val isAfternoon = time.hour >= Noon

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(WheelRow)
                .background(Kit.colors.sf, BandShape)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            KitWheel(
                items = hours,
                selected = if (is24Hours) time.hour else time.hour % Noon,
                onSelect = {
                    val hour = if (is24Hours) it else it + if (current.hour >= Noon) Noon else 0
                    onChange(current.withHour(hour))
                },
                width = WheelWidth,
                modifier = Modifier.semantics { contentDescription = hourName },
                onTapSelected = onType,
            )
            SeparatorText(separator())
            KitWheel(
                items = minutes,
                selected = time.minute,
                onSelect = { onChange(current.withMinute(it)) },
                width = WheelWidth,
                modifier = Modifier.semantics { contentDescription = minuteName },
                onTapSelected = onType,
            )
            if (!is24Hours) {
                KitWheel(
                    items = listOf("AM", "PM"),
                    selected = if (isAfternoon) 1 else 0,
                    onSelect = { onChange(current.withHour(hourOf(hour12(current.hour), it == 1))) },
                    width = WheelWidth,
                    modifier = Modifier.semantics { contentDescription = halfName },
                )
            }
        }
    }
}

/**
 * The keys of a time. An hour above 2 (with 12 hours above 1) or of two digits moves on to the minutes, a digit that
 * makes it too large does nothing. A field that is just chosen starts anew with its first digit.
 */
internal data class TimeTyping(
    val time: LocalTime,
    val is24Hours: Boolean,
    val isMinute: Boolean,
    val typed: String,
)

internal fun TimeTyping.press(digit: Int): TimeTyping {
    val text = if (typed.length < 2) typed + digit else digit.toString()
    val number = text.toInt()
    return when {
        !isMinute -> pressHour(text, number)
        number > 59 -> this
        else -> copy(time = time.withMinute(number), typed = text)
    }
}

private fun TimeTyping.pressHour(text: String, number: Int): TimeTyping {
    val hours = if (is24Hours) 0..23 else 1..Noon
    val isDone = text.length == 2 || number * 10 > hours.last
    // With 12 hours "0" waits for its second digit
    if (number > hours.last || isDone && number !in hours) return this
    val hour = if (number !in hours) {
        time.hour
    } else if (is24Hours) {
        number
    } else {
        hourOf(number, time.hour >= Noon)
    }
    return copy(time = time.withHour(hour), isMinute = isDone, typed = if (isDone) "" else text)
}

internal fun TimeTyping.delete(): TimeTyping {
    if (isMinute && typed.isEmpty()) return copy(isMinute = false)
    val text = typed.dropLast(1)
    val number = text.toIntOrNull() ?: 0
    val changed = when {
        isMinute -> time.withMinute(number)
        is24Hours -> time.withHour(number)
        else -> time.withHour(hourOf(if (number == 0) Noon else number, time.hour >= Noon))
    }
    return copy(time = changed, typed = text)
}

internal fun TimeTyping.choose(minute: Boolean): TimeTyping = copy(isMinute = minute, typed = "")

@Composable
private fun TypedTime(time: LocalTime, onChange: (LocalTime) -> Unit, is24Hours: Boolean, onWheels: () -> Unit) {
    var typing by remember { mutableStateOf(TimeTyping(time, is24Hours, isMinute = false, typed = "")) }
    val state = typing.copy(time = time, is24Hours = is24Hours)

    fun set(new: TimeTyping) {
        typing = new
        onChange(new.time)
    }

    val hour = if (is24Hours) time.hour else hour12(time.hour)
    val hourText = state.typed.takeIf { !state.isMinute && it.isNotEmpty() } ?: two(hour)
    val minuteText = state.typed.takeIf { state.isMinute && it.isNotEmpty() } ?: two(time.minute)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TimeBox(hourText, stringResource(R.string.k3_input_time_hour), !state.isMinute) {
                if (state.isMinute) set(state.choose(minute = false)) else onWheels()
            }
            SeparatorText(separator())
            TimeBox(minuteText, stringResource(R.string.k3_input_time_minute), state.isMinute) {
                if (state.isMinute) onWheels() else set(state.choose(minute = true))
            }
            if (!is24Hours) {
                val isAfternoon = time.hour >= Noon
                TimeBox(if (isAfternoon) "PM" else "AM", stringResource(R.string.k3_input_time_ampm), false) {
                    onChange(time.plusHours(Noon.toLong()))
                }
            }
        }
        PlainKeys(
            onDigit = { set(state.press(it)) },
            onDelete = { set(state.delete()) },
            height = WheelRow,
        )
    }
}

@Composable
private fun TimeBox(text: String, name: String, isActive: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(WheelWidth, WheelRow)
            .then(if (isActive) Modifier.background(Kit.colors.sf, BandShape) else Modifier)
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = name
                stateDescription = text
                selected = isActive
            },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = wheelStyle().copy(color = if (isActive) Kit.colors.on else Kit.colors.on2),
            maxLines = 1,
        )
    }
}
