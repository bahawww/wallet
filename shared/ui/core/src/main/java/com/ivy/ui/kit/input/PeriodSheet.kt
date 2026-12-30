package com.ivy.ui.kit.input

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.domain.money.PeriodRules
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitPillSize
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitOpens
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.LocalKitPreview
import com.ivy.ui.kit.frame.kitBleed
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.kitDate
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitInners
import com.ivy.ui.kit.kitShadowLayer
import com.ivy.ui.kit.kitShort
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.KitUnit
import com.ivy.ui.kit.model.OptionUi
import com.ivy.ui.kit.model.days
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

enum class PeriodPart { Months, Dates, Last }

private const val PartFade = 220
private const val SlideTime = 280
private val BackRow = 48.dp
private val SlideFrom = 22.dp
private val SwipeFar = 44.dp
private val PillsTop = 4.dp
private val PillGap = 8.dp
private val CardGap = 12.dp
private val CardSide = 4.dp
private val CardGridSide = 6.dp
private val CardBottom = 10.dp
private val CellGap = 4.dp
private val CellBase = 40.dp
private const val CellPerFont = 26
private val CellShape = RoundedCornerShape(16.dp)
private val PickerCell = 64.dp
private val LinkRow = 52.dp
private val DotSize = 4.dp
private val HeadHeight = 48.dp
private val DatesTop = 0.dp
private val DatesGap = 8.dp
private val DatesHeadBleed = 5.dp
private val NamesBottom = 4.dp
private val RangeHeight = 264.dp
private val RangeBand = 40.dp
private val BoxBase = 34.dp
private const val BoxPerFont = 24
private val BoxSide = 14.dp
private val BoxLine = 1.5.dp
private val ClearSize = 44.dp
private val ClearOut = 2.dp
private val WheelTop = 34.dp
private val WheelRangeTop = 26.dp
private val NumberWheel = 92.dp
private val UnitWheel = 132.dp
private val RepeatNumber = 84.dp
private val RepeatUnit = 124.dp
private val RepeatGap = 8.dp
private val BandShape = RoundedCornerShape(14.dp)
private val WheelRow = 44.dp
private const val MaxNumber = 99
private const val MinWeeks = 5
private const val WeekDays = 7
private const val SmallestCellText = .031f

/** What was chosen inside the sheet when it was closed without using it. */
private class PeriodDraft(val from: LocalDate?, val to: LocalDate?, val last: KitPeriod.Last)

/**
 * [startDay] = "Awal bulan". [firstYear] = year of the first transaction, the last one is the next year.
 * [spending] = what the cells show; [onYear] asks for it when another year comes. [part] is where it opens (snapshot, or the part in use).
 */
@Composable
fun PeriodSheet(
    period: KitPeriod,
    startDay: Int,
    onPick: (KitPeriod) -> Unit,
    onDismiss: () -> Unit,
    firstYear: Int,
    spending: Map<YearMonth, Double> = emptyMap(),
    onYear: (Int) -> Unit = {},
    part: PeriodPart = PeriodPart.Months,
) {
    val overlay = LocalKitOverlay.current
    val title = stringResource(R.string.k3_common_period)
    val today = kitNow().toLocalDate()
    val rules = remember(startDay) { PeriodRules(startDay) }
    val draft = remember { overlay.drafts[title] as? PeriodDraft }
    val usedRange = period as? KitPeriod.Range
    val usedLast = period as? KitPeriod.Last ?: KitPeriod.Last(3, KitUnit.Month)
    var shown by remember { mutableStateOf(part) }
    var inner by remember { mutableStateOf(part) }
    val start = draft ?: PeriodDraft(usedRange?.from, usedRange?.to, usedLast)
    var from by remember { mutableStateOf(start.from) }
    var to by remember { mutableStateOf(start.to) }
    var last by remember { mutableStateOf(start.last) }
    val years = min(firstYear, today.year)..today.year + 1

    fun pick(picked: KitPeriod) {
        overlay.drafts.remove(title)
        if (picked == period) onDismiss() else onPick(picked)
    }

    fun open(to: PeriodPart) {
        if (to != PeriodPart.Months) inner = to
        shown = to
    }

    /** What was chosen but not used waits for the next opening. */
    fun close() {
        val isSame = from == usedRange?.from && to == usedRange?.to && last == usedLast
        if (isSame) overlay.drafts.remove(title) else overlay.drafts[title] = PeriodDraft(from, to, last)
        onDismiss()
    }

    KitSheet(
        title = partTitle(shown),
        onDismiss = ::close,
        onBack = if (shown == PeriodPart.Months) null else ({ open(PeriodPart.Months) }),
        // As high as the title row of the other two parts, which have the back button
        action = { Spacer(Modifier.height(BackRow)) },
    ) {
        val away by animateFloatAsState(
            targetValue = if (shown == PeriodPart.Months) 0f else 1f,
            animationSpec = if (Kit.calm) snap() else kitFade(PartFade),
            label = "part",
        )
        // The months give every part its height
        Box(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .kitShadowLayer { alpha = 1f - away }
                    .then(if (shown != PeriodPart.Months) Modifier.clearAndSetSemantics { } else Modifier)
            ) {
                MonthsPart(
                    period = period,
                    rules = rules,
                    startDay = startDay,
                    today = today,
                    years = years,
                    spending = spending,
                    onYear = onYear,
                    onPick = ::pick,
                    onDates = { open(PeriodPart.Dates) },
                    onLast = { open(PeriodPart.Last) },
                )
            }
            if (shown != PeriodPart.Months || away > 0f) {
                Column(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = away }
                        // No tap reaches the months below
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    if (inner == PeriodPart.Last) {
                        LastPart(last, startDay, today, { last = it }) { pick(last) }
                    } else {
                        DatesPart(from, to, today, years, { start, end ->
                            from = start
                            to = end
                        }) { pick(KitPeriod.Range(from, to)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun partTitle(part: PeriodPart): String = stringResource(
    when (part) {
        PeriodPart.Months -> R.string.k3_common_period
        PeriodPart.Dates -> R.string.k3_common_date
        PeriodPart.Last -> R.string.k3_input_period_last
    }
)

/** A step to the side comes in from 22. */
@Composable
private fun <T : Comparable<T>> slideIn(key: T): Modifier {
    val away = remember { Animatable(0f) }
    var last by remember { mutableStateOf(key) }
    var side by remember { mutableFloatStateOf(1f) }
    val calm = Kit.calm
    LaunchedEffect(key) {
        if (last != key) {
            side = if (key > last) 1f else -1f
            last = key
            if (!calm) {
                away.snapTo(1f)
                away.animateTo(0f, kitTween(SlideTime))
            }
        }
    }
    return Modifier.graphicsLayer {
        translationX = side * SlideFrom.toPx() * away.value
        alpha = 1f - away.value
    }
}

/** A swipe of 44 to the side: the next or the one before. */
@Composable
private fun sideSwipe(onStep: (Int) -> Unit): Modifier {
    val step by rememberUpdatedState(onStep)
    return Modifier.pointerInput(Unit) {
        var way = 0f
        detectHorizontalDragGestures(
            onDragStart = { way = 0f },
            onDragEnd = { if (abs(way) >= SwipeFar.toPx()) step(if (way < 0) 1 else -1) },
        ) { change, amount ->
            change.consume()
            way += amount
        }
    }
}

@Composable
private fun ColumnScope.MonthsPart(
    period: KitPeriod,
    rules: PeriodRules,
    startDay: Int,
    today: LocalDate,
    years: IntRange,
    spending: Map<YearMonth, Double>,
    onYear: (Int) -> Unit,
    onPick: (KitPeriod) -> Unit,
    onDates: () -> Unit,
    onLast: () -> Unit,
) {
    val current = rules.monthOf(today)
    var year by remember {
        mutableStateOf(((period as? KitPeriod.Month)?.name?.year ?: current.year).coerceIn(years))
    }
    val askYear by rememberUpdatedState(onYear)
    LaunchedEffect(year) { askYear(year) }
    fun step(by: Int) {
        year = (year + by).coerceIn(years)
    }

    Spacer(Modifier.height(PillsTop))
    Row(
        Modifier
            .kitBleed()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = KitSize.Side),
        horizontalArrangement = Arrangement.spacedBy(PillGap),
    ) {
        val quick = listOf(
            stringResource(R.string.k3_input_period_this_month) to KitPeriod.Month(current),
            pluralStringResource(R.plurals.k3_input_count_days, 7, 7) to KitPeriod.Last(7, KitUnit.Day),
            pluralStringResource(R.plurals.k3_input_count_weeks, 4, 4) to KitPeriod.Last(4, KitUnit.Week),
            pluralStringResource(R.plurals.k3_input_count_months, 6, 6) to KitPeriod.Last(6, KitUnit.Month),
            pluralStringResource(R.plurals.k3_input_count_months, 12, 12) to KitPeriod.Last(12, KitUnit.Month),
            stringResource(R.string.k3_common_all) to KitPeriod.All,
        )
        quick.forEach { (name, choice) ->
            KitPill(name, { onPick(choice) }, size = KitPillSize.Big, selected = period == choice)
        }
    }
    Spacer(Modifier.height(CardGap))

    val lift = Kit.shadow.lift
    Column(
        Modifier
            .fillMaxWidth()
            .kitDrops(lift, KitRadius.Paper)
            .background(Kit.colors.paper, KitRadius.Paper)
            .kitInners(lift, KitRadius.Paper)
            .then(sideSwipe(::step))
            .padding(start = CardSide, top = CardSide, end = CardSide, bottom = CardBottom)
    ) {
        YearHead(year, years, ::step)
        val height = CellBase + (CellPerFont * Kit.type.kb).dp
        MonthGrid(
            modifier = Modifier
                .padding(horizontal = CardGridSide)
                .then(slideIn(year)),
            cellHeight = height,
        ) { month ->
            val name = YearMonth.of(year, month)
            MonthCell(
                month = name,
                rules = rules,
                startDay = startDay,
                spent = spending[name],
                isSelected = (period as? KitPeriod.Month)?.name == name,
                isCurrent = name == current,
                onClick = { onPick(KitPeriod.Month(name)) },
            )
        }
    }
    Spacer(Modifier.height(CardGap))

    val used: @Composable (Boolean) -> String? = { isUsed ->
        if (isUsed) periodName(period, startDay, today, kitLocale()) else null
    }
    KitRow(
        title = stringResource(R.string.k3_common_date),
        value = used(period is KitPeriod.Range),
        opens = KitOpens.Page,
        minHeight = LinkRow,
        onClick = onDates,
    )
    KitRow(
        title = stringResource(R.string.k3_input_period_last),
        value = used(period is KitPeriod.Last),
        opens = KitOpens.Page,
        minHeight = LinkRow,
        onClick = onLast,
    )
}

@Composable
private fun YearHead(year: Int, years: IntRange, onStep: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(HeadHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Arrow(
            icon = R.drawable.kit_left,
            name = stringResource(R.string.k3_input_date_prev_year),
            enabled = year > years.first,
            onClick = { onStep(-1) },
        )
        BasicText(
            text = year.toString(),
            modifier = Modifier.weight(1f),
            style = Kit.type.bar.copy(color = Kit.colors.on, textAlign = TextAlign.Center),
            maxLines = 1,
        )
        Arrow(
            icon = R.drawable.kit_right,
            name = stringResource(R.string.k3_input_date_next_year),
            enabled = year < years.last,
            onClick = { onStep(1) },
        )
    }
}

/** 3 columns of the 12 months, 4 apart. */
@Composable
private fun MonthGrid(cellHeight: Dp, modifier: Modifier = Modifier, cell: @Composable (Month) -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(CellGap)) {
        Month.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                row.forEach { month ->
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = cellHeight)
                    ) { cell(month) }
                }
            }
        }
    }
}

@Composable
private fun MonthCell(
    month: YearMonth,
    rules: PeriodRules,
    startDay: Int,
    spent: Double?,
    isSelected: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    val locale = kitLocale()
    val colors = Kit.colors
    val type = Kit.type
    val name = month.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
    val below = when {
        // Without spaces, unlike other ranges: the cell is narrow
        startDay > 1 -> rules.range(month).let {
            "${kitDate(it.from, it.from, locale)}–${kitDate(it.to, it.to, locale)}" // kit-ok: dash of the picture
        }
        spent == null -> ""
        LocalAmountsHidden.current -> HiddenDots
        else -> kitShort(spent, LocalBaseCurrency.current, locale)
    }
    val spoken = if (startDay > 1 || below.isEmpty()) {
        null
    } else {
        stringResource(
            R.string.k3_input_period_a11y_month,
            month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale),
            below,
        )
    }
    val height = CellBase + (CellPerFont * type.kb).dp
    val sub = type.style(13.5f, type.kb, 1.3f, FontWeight.Medium, -.01f, tabular = true) // kit-ok: 13,5sb of 04b
    val window = Kit.window.size.width
    val rangeSize = with(LocalDensity.current) {
        min(12.sp.toPx() * type.kb, window.toPx() * SmallestCellText).toSp() // kit-ok: 12 of 04b
    }
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .then(if (isSelected) Modifier.background(colors.pri, CellShape) else Modifier)
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .semantics {
                selected = isSelected
                if (spoken != null) contentDescription = spoken
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(
                text = name,
                style = type.bar.copy(color = if (isSelected) colors.onpri else colors.on),
                maxLines = 1,
            )
            BasicText(
                // Its place is kept while there is no number
                text = below.ifEmpty { " " },
                style = (if (startDay > 1) sub.copy(fontSize = rangeSize) else sub) // kit-ok: fits seven letters
                    .copy(color = if (isSelected) colors.onpri.copy(alpha = .7f) else colors.on2),
                maxLines = 1,
                softWrap = false,
            )
        }
        if (isCurrent && !isSelected) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = CellGap)
                    .size(DotSize)
                    .background(colors.on, CircleShape)
            )
        }
    }
}

@Composable
private fun ColumnScope.DatesPart(
    from: LocalDate?,
    to: LocalDate?,
    today: LocalDate,
    years: IntRange,
    onChange: (LocalDate?, LocalDate?) -> Unit,
    onUse: () -> Unit,
) {
    var isTo by remember { mutableStateOf(false) }
    var month by remember { mutableStateOf(YearMonth.from(from ?: to ?: today)) }
    // A picture of the spec has the months open: KitOpen.held is the name of the head
    val held = LocalKitPreview.current.held
    val pickMonth = stringResource(
        R.string.k3_input_date_pick_month,
        "${month.month.getDisplayName(TextStyle.FULL_STANDALONE, kitLocale())} ${month.year}",
    )
    var isMonths by remember { mutableStateOf(held == pickMonth) }
    val first = YearMonth.of(years.first, 1)
    val latest = YearMonth.of(years.last, 12)
    fun step(by: Int) {
        month = (if (isMonths) month.plusYears(by.toLong()) else month.plusMonths(by.toLong())).coerceIn(first, latest)
    }

    Spacer(Modifier.height(DatesTop))
    if (isMonths) {
        Column(sideSwipe(::step)) {
            YearHead(month.year, years, ::step, Modifier.kitBleed(DatesHeadBleed))
            MonthGrid(PickerCell, slideIn(month.year)) { picked ->
                val isShown = picked == month.month
                val colors = Kit.colors
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(PickerCell)
                        .then(if (isShown) Modifier.background(colors.pri, CellShape) else Modifier)
                        .clickable(interactionSource = null, indication = null, role = Role.Button) {
                            month = month.withMonth(picked.value)
                            isMonths = false
                        }
                        .semantics { selected = isShown },
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = picked.getDisplayName(TextStyle.SHORT_STANDALONE, kitLocale()),
                        style = Kit.type.bar.copy(color = if (isShown) colors.onpri else colors.on),
                        maxLines = 1,
                    )
                }
            }
        }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(DatesGap)) {
        DateBox(
            label = stringResource(R.string.k3_common_from),
            value = from?.let { kitDate(it, today, kitLocale()) },
            isActive = !isTo,
            clearName = stringResource(R.string.k3_input_period_clear_from),
            onClick = {
                isTo = false
                from?.let { month = YearMonth.from(it) }
            },
            onClear = { onChange(null, to) },
            modifier = Modifier.weight(1f),
        )
        DateBox(
            label = stringResource(R.string.k3_common_until),
            value = to?.let { kitDate(it, today, kitLocale()) },
            isActive = isTo,
            clearName = stringResource(R.string.k3_input_period_clear_to),
            onClick = {
                isTo = true
                to?.let { month = YearMonth.from(it) }
            },
            onClear = { onChange(from, null) },
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(DatesGap))
    Column(sideSwipe(::step)) {
        MonthHead(month, first, latest, ::step) { isMonths = true }
        RangeGrid(
            month = month,
            from = from,
            to = to,
            today = today,
            allows = { day -> if (isTo) from == null || day >= from else to == null || day <= to },
            onDay = { day ->
                if (isTo) {
                    onChange(from, day)
                } else {
                    onChange(day, to)
                    isTo = true
                }
            },
            modifier = widerWhenNarrow().then(slideIn(month)),
        )
    }
    Spacer(Modifier.weight(1f))
    KitButton(stringResource(R.string.k3_common_use), onUse, enabled = from != null || to != null)
}

@Composable
private fun DateBox(
    label: String,
    value: String?,
    isActive: Boolean,
    clearName: String,
    onClick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Kit.colors
    val type = Kit.type
    Box(
        modifier
            .heightIn(min = BoxBase + (BoxPerFont * type.k).dp)
            .background(colors.sf, KitRadius.Row)
            .then(if (isActive) Modifier.border(BoxLine, colors.on, KitRadius.Row) else Modifier)
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .semantics { selected = isActive },
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(Modifier.padding(start = BoxSide, end = ClearSize)) {
            val small = type.style(12.5f, type.k, 1.3f, FontWeight.Medium, -.019f) // kit-ok: 12,5 of 04b
            val big = type.style(16, type.kb, 1.3f, FontWeight.SemiBold, -.02f) // kit-ok: 16sb of 04b
            BasicText(label, style = small.copy(color = colors.on2), maxLines = 1)
            BasicText(value ?: " ", style = big.copy(color = colors.on), maxLines = 1)
        }
        if (value != null) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = ClearOut)
                    .size(ClearSize)
                    .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClear)
                    .semantics { contentDescription = clearName },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.kit_x),
                    contentDescription = null,
                    modifier = Modifier.size(KitSize.IconMid),
                    colorFilter = ColorFilter.tint(colors.on2),
                )
            }
        }
    }
}

/** "Desember 2026" opens the 12 months. */
@Composable
private fun MonthHead(
    month: YearMonth,
    first: YearMonth,
    latest: YearMonth,
    onStep: (Int) -> Unit,
    onMonths: () -> Unit,
) {
    val colors = Kit.colors
    val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, kitLocale())
    val spoken = stringResource(R.string.k3_input_date_pick_month, "$name ${month.year}")
    Row(
        Modifier
            .fillMaxWidth()
            .kitBleed(DatesHeadBleed)
            .height(HeadHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Arrow(
            icon = R.drawable.kit_left,
            name = stringResource(R.string.k3_input_date_prev_month),
            enabled = month > first,
            onClick = { onStep(-1) },
        )
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = HeadHeight)
                .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onMonths)
                .semantics { contentDescription = spoken },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val year = SpanStyle(color = colors.on2, fontWeight = FontWeight.Medium) // kit-ok: year w500 of 04
            BasicText(
                text = buildAnnotatedString {
                    append("$name ")
                    withStyle(year) { append(month.year.toString()) }
                },
                style = Kit.type.bar.copy(color = colors.on),
                maxLines = 1,
            )
            Image(
                painter = painterResource(R.drawable.kit_down),
                contentDescription = null,
                modifier = Modifier
                    .padding(start = CellGap)
                    .size(KitSize.IconSmall),
                colorFilter = ColorFilter.tint(colors.on2),
            )
        }
        Arrow(
            icon = R.drawable.kit_right,
            name = stringResource(R.string.k3_input_date_next_month),
            enabled = month < latest,
            onClick = { onStep(1) },
        )
    }
}

/** 264 high: the two ends in circles, a band between them. */
@Composable
private fun RangeGrid(
    month: YearMonth,
    from: LocalDate?,
    to: LocalDate?,
    today: LocalDate,
    allows: (LocalDate) -> Boolean,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = kitLocale()
    val colors = Kit.colors
    val type = Kit.type
    val start = firstDayOfWeek(locale)
    val lead = (month.atDay(1).dayOfWeek.value - start.value + WeekDays) % WeekDays
    val weeks = maxOf(MinWeeks, (lead + month.lengthOfMonth() + WeekDays - 1) / WeekDays)
    val spoken = remember(locale) { java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", locale) }
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(bottom = NamesBottom)) {
            val style = type.style(12, type.k, 1.3f, FontWeight.Medium, -.01f) // kit-ok: 12 of 04
            repeat(WeekDays) {
                BasicText(
                    text = start.plus(it.toLong()).getDisplayName(TextStyle.SHORT_STANDALONE, locale),
                    modifier = Modifier.weight(1f),
                    style = style.copy(color = colors.on2, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
        Column(Modifier.fillMaxWidth().height(RangeHeight)) {
            repeat(weeks) { week ->
                val numbers = (week * WeekDays - lead + 1).let { it until it + WeekDays }
                val days = numbers.map { if (it in 1..month.lengthOfMonth()) month.atDay(it) else null }
                val banded = days.indices.filter { index ->
                    val day = days[index]
                    day != null && from != null && to != null && from < to && day >= from && day <= to
                }
                val band = colors.sf
                Row(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .drawBehind {
                            if (banded.isNotEmpty()) {
                                val cell = size.width / WeekDays
                                val half = RangeBand.toPx() / 2
                                val first = banded.first()
                                val last = banded.last()
                                // Round around an end, else to the edge of the row
                                val left = if (days[first] == from) cell * (first + .5f) - half else cell * first
                                val right = if (days[last] == to) cell * (last + .5f) + half else cell * (last + 1)
                                drawRoundRect(
                                    color = band,
                                    topLeft = Offset(left, size.height / 2 - half),
                                    size = Size(right - left, half * 2),
                                    cornerRadius = CornerRadius(half),
                                )
                            }
                        }
                ) {
                    days.forEach { day ->
                        if (day == null) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            Day(
                                day = day,
                                name = day.format(spoken),
                                isSelected = day == from || day == to,
                                isToday = day == today,
                                enabled = allows(day),
                                onClick = { onDay(day) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The units of the wheels: "hari", "minggu", "bulan", "tahun". */
@Composable
private fun unitNames(n: Int): List<String> = listOf(
    pluralStringResource(R.plurals.k3_input_unit_day, n),
    pluralStringResource(R.plurals.k3_input_unit_week, n),
    pluralStringResource(R.plurals.k3_input_unit_month, n),
    pluralStringResource(R.plurals.k3_input_unit_year, n),
)

/** The number and the unit on one gray band. */
@Composable
private fun NumberWheels(
    n: Int,
    unit: KitUnit,
    onChange: (Int, KitUnit) -> Unit,
    numberWidth: Dp,
    unitWidth: Dp,
    gap: Dp,
) {
    val numbers = remember { (1..MaxNumber).map { it.toString() } }
    val numberName = stringResource(R.string.k3_input_repeat_number)
    val unitName = stringResource(R.string.k3_input_repeat_unit)
    // Both wheels report on their own: each one needs what the other has now
    val number by rememberUpdatedState(n)
    val chosen by rememberUpdatedState(unit)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(WheelRow)
                .background(Kit.colors.sf, BandShape)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            KitWheel(
                items = numbers,
                selected = n.coerceIn(1, MaxNumber) - 1,
                onSelect = { onChange(it + 1, chosen) },
                width = numberWidth,
                modifier = Modifier.semantics { contentDescription = numberName },
            )
            KitWheel(
                items = unitNames(n),
                selected = unit.ordinal,
                onSelect = { onChange(number, KitUnit.entries[it]) },
                width = unitWidth,
                modifier = Modifier.semantics { contentDescription = unitName },
            )
        }
    }
}

@Composable
private fun ColumnScope.LastPart(
    last: KitPeriod.Last,
    startDay: Int,
    today: LocalDate,
    onChange: (KitPeriod.Last) -> Unit,
    onUse: () -> Unit,
) {
    val locale = kitLocale()
    Spacer(Modifier.height(WheelTop))
    NumberWheels(last.n, last.unit, { n, unit -> onChange(KitPeriod.Last(n, unit)) }, NumberWheel, UnitWheel, 0.dp)
    Spacer(Modifier.height(WheelRangeTop))
    val days = last.days(startDay, today, null)
    BasicText(
        text = stringResource(
            R.string.k3_input_period_range,
            kitDate(days.from, today, locale),
            kitDate(days.to, today, locale),
        ),
        modifier = Modifier.fillMaxWidth(),
        style = Kit.type.body.copy(
            color = Kit.colors.on2,
            textAlign = TextAlign.Center,
            fontFeatureSettings = "calt,tnum", // digits as in the pictures
        ),
        maxLines = 1,
    )
    Spacer(Modifier.weight(1f))
    KitButton(stringResource(R.string.k3_common_use), onUse)
}

/** "Desember", "Jan 2025", "5 – 18 Des", "7 hari terakhir": "Nama di bilah" of 04b. The one function for bar, Filter and PDF. */
@Composable
fun periodName(period: KitPeriod, startDay: Int, today: LocalDate, locale: Locale): String = when (period) {
    is KitPeriod.Month -> when {
        startDay > 1 -> PeriodRules(startDay).range(period.name).let { rangeName(it.from, it.to, today, locale) }
        period.name.year == today.year -> period.name.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
        else -> "${period.name.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)} ${period.name.year}"
    }

    is KitPeriod.Last -> pluralStringResource(
        when (period.unit) {
            KitUnit.Day -> R.plurals.k3_input_period_last_days
            KitUnit.Week -> R.plurals.k3_input_period_last_weeks
            KitUnit.Month -> R.plurals.k3_input_period_last_months
            KitUnit.Year -> R.plurals.k3_input_period_last_years
        },
        period.n,
        period.n,
    )

    is KitPeriod.Range -> {
        val from = period.from
        val to = period.to
        when {
            from != null && to != null -> rangeName(from, to, today, locale)
            from != null -> stringResource(R.string.k3_input_period_since, kitDate(from, today, locale))
            else -> stringResource(R.string.k3_input_period_until, kitDate(to ?: today, today, locale))
        }
    }

    KitPeriod.All -> stringResource(R.string.k3_common_all)
}

/** "23 Des", "5 – 18 Des", "25 Nov – 24 Des". */
@Composable
private fun rangeName(from: LocalDate, to: LocalDate, today: LocalDate, locale: Locale): String {
    val start = kitDate(from, today, locale)
    val end = kitDate(to, today, locale)
    if (from == to) return start
    // In one month the month stands once, where the language puts the day first
    val day = from.dayOfMonth.toString()
    val isShort = YearMonth.from(from) == YearMonth.from(to) && start.startsWith(day)
    return stringResource(R.string.k3_input_period_range, if (isShort) day else start, end)
}

/** [interval] null = Sekali. [isWheel] = open on "Tiap ...", for a snapshot. */
@Composable
fun IntervalSheet(
    title: String,
    interval: KitInterval?,
    onPick: (KitInterval?) -> Unit,
    onDismiss: () -> Unit,
    isWheel: Boolean = false,
) {
    val common = listOf(
        null,
        KitInterval(1, KitUnit.Week),
        KitInterval(1, KitUnit.Month),
        KitInterval(1, KitUnit.Year),
    )
    val own = interval.takeIf { it !in common }
    var isOwn by remember { mutableStateOf(isWheel) }
    if (!isOwn) {
        val options = common.map { OptionUi(intervalName(it)) } +
            OptionUi(stringResource(R.string.k3_common_more), value = own?.let { intervalName(it) })
        ListSheet(
            title = title,
            options = options,
            selected = if (own != null) common.size else common.indexOf(interval),
            onPick = { if (it == common.size) isOwn = true else onPick(common[it]) },
            onDismiss = onDismiss,
        )
    } else {
        val start = own ?: KitInterval(2, KitUnit.Week)
        var n by remember { mutableStateOf(start.n) }
        var unit by remember { mutableStateOf(start.unit) }
        KitSheet(
            title = stringResource(R.string.k3_input_repeat_title),
            onDismiss = onDismiss,
            button = { KitButton(stringResource(R.string.k3_common_save), { onPick(KitInterval(n, unit)) }) },
        ) {
            NumberWheels(
                n = n,
                unit = unit,
                onChange = { number, chosen ->
                    n = number
                    unit = chosen
                },
                numberWidth = RepeatNumber,
                unitWidth = RepeatUnit,
                gap = RepeatGap,
            )
        }
    }
}

/** "Tiap bulan", "Tiap 2 minggu", "Sekali". */
@Composable
fun intervalName(interval: KitInterval?): String {
    if (interval == null) return stringResource(R.string.k3_input_repeat_once)
    val (n, unit) = interval
    val single = when (unit) {
        KitUnit.Week -> R.string.k3_input_repeat_weekly
        KitUnit.Month -> R.string.k3_input_repeat_monthly
        KitUnit.Year -> R.string.k3_input_repeat_yearly
        KitUnit.Day -> null
    }
    val plural = when (unit) {
        KitUnit.Day -> R.plurals.k3_input_repeat_days
        KitUnit.Week -> R.plurals.k3_input_repeat_weeks
        KitUnit.Month -> R.plurals.k3_input_repeat_months
        KitUnit.Year -> R.plurals.k3_input_repeat_years
    }
    return if (n == 1 && single != null) stringResource(single) else pluralStringResource(plural, n, n)
}
