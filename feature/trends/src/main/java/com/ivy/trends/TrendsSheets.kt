package com.ivy.trends

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ivy.domain.money.DayRange
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.benda.TrendSheet
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalIncomeHidden
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitDate
import com.ivy.ui.kit.kitDay
import com.ivy.ui.kit.kitShort
import com.ivy.ui.kit.model.KitPeriod
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** The rows of the highest value of the grid, the second one with large text. */
private const val DaysRows = 4
private const val BalanceRows = 6
private const val DifferenceRows = 7
private const val LargeText = 1.4f
private const val ShortUsualText = 1.35f
private const val LongPeriod = 200

/** The names of the months: each one up to here, then each quarter, then each January. */
private const val NamedMonths = 12
private const val QuarterMonths = 24
private const val Quarter = 3
private const val NameRoom = 36
private const val PaperSides = 44

/** The texts and formats of the sheets, read once so that a point can be named at any time. */
internal data class TrendWords(
    val locale: Locale,
    val currency: String,
    val today: LocalDate,
    val fontScale: Float,
    val isHidden: Boolean,
    val isIncomeHidden: Boolean,
    val todayName: String,
    val yesterdayName: String,
    val averagePerDay: String,
    val perDay: String,
    val perMonth: String,
    val expense: String,
    val income: String,
    val totalBalance: String,
    val difference: String,
    val usual: String,
    /** Templates with `%1$s`. */
    val range: String,
    val bucket: String,
    val usualShort: String,
    val usualAt: String,
    val until: String,
    val balanceEndOf: String,
    val differenceOf: String,
    val expenseOf: String,
    val highest: String,
    val describePerDay: String,
    val describeExpense: String,
    val describeUsual: String,
    val pair: String,
)

@Composable
internal fun trendWords(currency: String, today: LocalDate): TrendWords = TrendWords(
    locale = kitLocale(),
    currency = currency,
    today = today,
    fontScale = Kit.type.k,
    isHidden = LocalAmountsHidden.current,
    isIncomeHidden = LocalIncomeHidden.current,
    todayName = stringResource(R.string.k3_common_today),
    yesterdayName = stringResource(R.string.k3_common_yesterday),
    averagePerDay = stringResource(R.string.k3_trend_average_per_day),
    perDay = stringResource(R.string.k3_common_per_day),
    perMonth = stringResource(R.string.k3_common_per_month),
    expense = stringResource(R.string.k3_common_expense),
    income = stringResource(R.string.k3_common_income),
    totalBalance = stringResource(R.string.k3_common_total_balance),
    difference = stringResource(R.string.k3_common_difference),
    usual = stringResource(R.string.k3_common_usual),
    range = stringResource(R.string.k3_input_period_range),
    bucket = stringResource(R.string.k3_trend_bucket_per_day),
    usualShort = stringResource(R.string.k3_trend_usual_short),
    usualAt = stringResource(R.string.k3_trend_usual_at),
    until = stringResource(R.string.k3_input_period_until),
    balanceEndOf = stringResource(R.string.k3_common_balance_end_of),
    differenceOf = stringResource(R.string.k3_trend_difference_of),
    expenseOf = stringResource(R.string.k3_common_expense_of),
    highest = stringResource(R.string.k3_trend_a11y_highest),
    describePerDay = stringResource(R.string.k3_trend_a11y_per_day),
    describeExpense = stringResource(R.string.k3_trend_a11y_expense),
    describeUsual = stringResource(R.string.k3_trend_a11y_expense_usual),
    pair = stringResource(R.string.k3_common_pair),
)

/** One sheet of the paper, its row, and what the big number says while it is on top. */
internal data class SheetUi(
    val sheet: TrendsSheet,
    val chart: TrendSheet,
    @DrawableRes val icon: Int,
    val row: String,
    val rowValue: Double,
    /** Under the big number when no point is read. */
    val label: String,
    val value: Double,
    val sign: KitSign,
    /** How many points a finger can read, 0 = none. */
    val points: Int,
    val valueAt: (Int) -> Double,
    val labelAt: (Int) -> String,
)

private fun TrendWords.full(value: Double, sign: KitSign = KitSign.Minus): String =
    if (isHidden) HiddenDots else kitAmount(value, currency, locale, sign)

private fun TrendWords.short(value: Double): String =
    if (isHidden) HiddenDots else kitShort(value, currency, locale)

private fun TrendWords.rows(normal: Int): Int = if (fontScale > LargeText) normal + 1 else normal

/** "16 – 22 Des": the month once where both days are in it and the language puts the day first. */
private fun TrendWords.rangeName(from: LocalDate, to: LocalDate): String {
    val start = kitDate(from, today, locale)
    if (from == to) return start
    val day = from.dayOfMonth.toString()
    val isShort = YearMonth.from(from) == YearMonth.from(to) && start.startsWith(day)
    return range.format(if (isShort) day else start, kitDate(to, today, locale))
}

/** "14 Des, 2.150.000": what TalkBack says for a point. */
internal fun TrendWords.said(sheet: SheetUi, index: Int): String =
    pair.format(sheet.labelAt(index), full(sheet.valueAt(index), sheet.sign))

/** "September", of another year "September 2025". */
internal fun TrendWords.monthName(month: YearMonth): String {
    val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
    return if (month.year == today.year) name else "$name ${month.year}"
}

private fun TrendWords.shortMonth(month: YearMonth): String =
    DateTimeFormatter.ofPattern("LLL", locale).format(month)

/** The label of a sheet when there is nothing to show yet. */
internal fun TrendWords.restLabel(sheet: TrendsSheet, period: KitPeriod): String = when (sheet) {
    TrendsSheet.PerDay -> averagePerDay
    TrendsSheet.Spending -> expense
    TrendsSheet.Balance -> totalBalance
    TrendsSheet.Difference -> differenceOf.format(
        monthName((period as? KitPeriod.Month)?.name ?: YearMonth.from(today))
    )
}

/** The four sheets in the order of [TrendsSheet]. [width] of the paper in dp. */
internal fun TrendWords.sheets(
    trends: Trends,
    period: KitPeriod,
    window: MonthWindow,
    width: Float,
    omitLastDay: Boolean,
): List<SheetUi> {
    val isMonth = period is KitPeriod.Month
    val axis = monthAxis(window, width)
    return listOf(
        perDaySheet(trends.days, isMonth, omitLastDay),
        spendingSheet(trends.days, isMonth, omitLastDay),
        balanceSheet(trends, window, axis),
        differenceSheet(trends, window, axis),
    )
}

/** Days are named by their number in a month, by their date in another period, by their month over a long one. */
private fun TrendWords.dayAxisName(days: DaysTrend, isMonth: Boolean, day: LocalDate): String = when {
    isMonth -> day.dayOfMonth.toString()
    DayRange(days.from, days.to).days > LongPeriod -> DateTimeFormatter.ofPattern("LLL yyyy", locale).format(day)
    else -> kitDate(day, today, locale)
}

private fun TrendWords.dayAxis(
    days: DaysTrend,
    points: DayPoints,
    isMonth: Boolean,
    omitLastDay: Boolean,
): List<Pair<Int, String>> {
    val last = points.count - 1
    val lastFrom = if (points.count == 1) days.from else days.to
    val first = 0 to dayAxisName(days, isMonth, days.from)
    // tablet-tren picture keeps the first day and the held day, and leaves the last day off
    if (omitLastDay && last > 0) return listOf(first)
    return listOf(first, last to dayAxisName(days, isMonth, lastFrom)).distinctBy { it.first }
}

private fun TrendWords.perDaySheet(days: DaysTrend, isMonth: Boolean, omitLastDay: Boolean): SheetUi {
    val points = days.perDay.points
    val isDaily = days.perDay.count == DayRange(days.from, days.to).days
    val highest = points.maxByOrNull { it.amount }?.takeIf { it.amount > 0 }

    fun named(point: DayPoint): String = if (isDaily) {
        kitDay(point.from, today, locale, todayName, yesterdayName)
    } else {
        bucket.format(rangeName(point.from, point.to))
    }

    val describe = when {
        isHidden -> perDay
        highest == null -> describePerDay.format(full(days.averagePerDay))
        else -> pair.format(
            describePerDay.format(full(days.averagePerDay)),
            this.highest.format(named(highest), full(highest.amount)),
        )
    }
    return SheetUi(
        sheet = TrendsSheet.PerDay,
        chart = TrendSheet(
            bars = true,
            n = days.perDay.count,
            last = points.lastIndex,
            rest = points.lastIndex.coerceAtLeast(0),
            lines = listOf(points.map { it.amount }),
            topRows = rows(DaysRows),
            axis = dayAxis(days, days.perDay, isMonth, omitLastDay),
            dayName = { dayAxisName(days, isMonth, points[it].from) },
            describe = describe,
            average = days.averagePerDay,
            peakText = highest?.let { short(it.amount) },
        ),
        icon = R.drawable.kit_trend_day,
        row = perDay,
        rowValue = days.averagePerDay,
        label = averagePerDay,
        value = days.averagePerDay,
        sign = KitSign.Minus,
        points = points.size,
        valueAt = { points[it].amount },
        labelAt = { named(points[it]) },
    )
}

private fun TrendWords.spendingSheet(days: DaysTrend, isMonth: Boolean, omitLastDay: Boolean): SheetUi {
    val points = days.cumulative.points
    val usualLine = days.usual
    val rest = points.lastIndex.coerceAtLeast(0)
    val describe = when {
        isHidden -> expense
        usualLine == null -> describeExpense.format(full(days.total))
        else -> describeUsual.format(full(days.total), full(usualLine[rest]))
    }

    fun labelAt(index: Int): String {
        val date = kitDate(points[index].to, today, locale)
        return when {
            usualLine == null -> until.format(date)
            fontScale > ShortUsualText -> usualShort.format(short(usualLine[index]))
            else -> usualAt.format(date, full(usualLine[index]))
        }
    }
    return SheetUi(
        sheet = TrendsSheet.Spending,
        chart = TrendSheet(
            bars = false,
            n = days.cumulative.count,
            last = points.lastIndex,
            rest = rest,
            lines = listOf(points.map { it.amount }),
            topRows = rows(DaysRows),
            axis = dayAxis(days, days.cumulative, isMonth, omitLastDay),
            dayName = { dayAxisName(days, isMonth, points[it].from) },
            describe = describe,
            usual = usualLine,
            peakText = points.lastOrNull()?.takeIf { usualLine == null }?.let { short(it.amount) },
            tags = usualLine?.let { line -> { _: Int -> listOf(usual to short(line.last())) } },
            tagUsual = usualLine != null,
        ),
        icon = R.drawable.kit_trend_spending,
        row = expense,
        rowValue = days.total,
        label = expense,
        value = days.total,
        sign = KitSign.Minus,
        points = points.size,
        valueAt = { points[it].amount },
        labelAt = ::labelAt,
    )
}

/** Months before the first one with history have no line, and must not change the scale of the others. */
private fun MonthWindow.line(value: (MonthTrend) -> Double): List<Double> =
    months.indices.map { value(months[maxOf(it, first)]) }

private fun TrendWords.balanceName(trends: Trends, month: MonthTrend): String = when {
    month.month == trends.months.last().month -> totalBalance
    trends.startDay != 1 -> balanceEndOf.format(kitDate(month.to, today, locale))
    else -> balanceEndOf.format(monthName(month.month))
}

/** "Total saldo 12.450.000", then each month. */
private fun TrendWords.describeMonths(
    window: MonthWindow,
    title: String,
    value: String,
    month: (MonthTrend) -> String,
): String = if (isHidden) {
    title
} else {
    window.months.drop(window.first)
        .map { pair.format(monthName(it.month), month(it)) }
        .fold(pair.format(title, value), pair::format)
}

private fun TrendWords.balanceSheet(
    trends: Trends,
    window: MonthWindow,
    axis: List<Pair<Int, String>>,
): SheetUi {
    val months = window.months
    val shown = months[window.rest]
    val name = balanceName(trends, shown)
    val line = window.line { it.balance }
    val last = months.lastIndex
    return SheetUi(
        sheet = TrendsSheet.Balance,
        chart = TrendSheet(
            bars = false,
            n = months.size,
            last = last,
            rest = window.rest,
            lines = listOf(line),
            topRows = rows(BalanceRows),
            axis = axis,
            dayName = { shortMonth(months[it].month) },
            describe = describeMonths(window, name, full(shown.balance)) { full(it.balance) },
            first = window.first,
            peakText = short(line.max()),
        ),
        icon = R.drawable.kit_trend_balance,
        row = name,
        rowValue = shown.balance,
        label = name,
        value = shown.balance,
        sign = KitSign.Minus,
        points = months.size,
        valueAt = { months[it].balance },
        labelAt = { balanceName(trends, months[it]) },
    )
}

/** Without the income there is only the spending of each month. */
private fun TrendWords.differenceSheet(
    trends: Trends,
    window: MonthWindow,
    axis: List<Pair<Int, String>>,
): SheetUi {
    val months = window.months
    val shown = months[window.rest]

    fun valueOf(month: MonthTrend): Double = if (isIncomeHidden) {
        month.expense
    } else {
        month.income.toBigDecimal().subtract(month.expense.toBigDecimal()).toDouble()
    }

    fun labelOf(month: MonthTrend): String = when {
        isIncomeHidden -> expenseOf.format(monthName(month.month))
        trends.startDay != 1 -> differenceOf.format(rangeName(month.from, month.to))
        else -> differenceOf.format(monthName(month.month))
    }

    fun tags(index: Int): List<Pair<String, String>> {
        val month = months[if (index < 0) window.rest else index]
        val spent = expense to short(month.expense)
        return if (isIncomeHidden) listOf(spent) else listOf(spent, income to short(month.income))
    }

    val sign = if (isIncomeHidden) KitSign.Minus else KitSign.Both
    val row = if (isIncomeHidden) perMonth else difference
    return SheetUi(
        sheet = TrendsSheet.Difference,
        chart = TrendSheet(
            bars = false,
            n = months.size,
            last = months.lastIndex,
            rest = window.rest,
            lines = if (isIncomeHidden) {
                listOf(window.line { it.expense })
            } else {
                listOf(window.line { it.expense }, window.line { it.income })
            },
            topRows = DifferenceRows,
            axis = axis,
            dayName = { shortMonth(months[it].month) },
            describe = describeMonths(window, labelOf(shown), full(valueOf(shown), sign)) {
                full(valueOf(it), sign)
            },
            first = window.first,
            tags = ::tags,
        ),
        icon = if (isIncomeHidden) R.drawable.kit_trend_expense else R.drawable.kit_trend_difference,
        row = row,
        rowValue = valueOf(shown),
        label = labelOf(shown),
        value = valueOf(shown),
        sign = sign,
        points = months.size,
        valueAt = { valueOf(months[it]) },
        labelAt = { labelOf(months[it]) },
    )
}

/** The names under the sheets by months. */
private fun TrendWords.monthAxis(window: MonthWindow, width: Float): List<Pair<Int, String>> {
    val months = window.months.map { it.month }
    val count = months.size
    val named = when {
        count <= NamedMonths -> {
            val isRoomy = (width - PaperSides) / (count - 1) > NameRoom * fontScale
            months.indices.filter { isRoomy || (count - 1 - it) % 2 == 0 }
        }

        count <= QuarterMonths -> months.indices.filter {
            (months[it].monthValue - 1) % Quarter == 0 || it == 0 && months[it].month != Month.DECEMBER
        }

        else -> months.indices.filter { months[it].month == Month.JANUARY }
    }
    return named.map {
        val isYear = count > NamedMonths && (it == 0 || months[it].month == Month.JANUARY)
        it to if (isYear) months[it].year.toString() else shortMonth(months[it])
    }
}

/** "6 bulan", "12 bulan", "Semua". */
@Composable
internal fun rangeLabel(range: TrendsRange): String {
    val months = range.months
    return if (months == null) {
        stringResource(R.string.k3_common_all)
    } else {
        pluralStringResource(R.plurals.k3_input_count_months, months, months)
    }
}
