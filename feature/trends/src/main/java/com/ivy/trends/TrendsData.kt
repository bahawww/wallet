package com.ivy.trends

import androidx.compose.runtime.Immutable
import com.ivy.data.model.Account
import com.ivy.data.model.Transaction
import com.ivy.data.model.isOpening
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.Entry
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.PeriodRules
import com.ivy.domain.money.balanceAt
import com.ivy.domain.money.effectOn
import com.ivy.domain.money.entries
import com.ivy.domain.money.expense
import com.ivy.domain.money.happened
import com.ivy.domain.money.income
import com.ivy.domain.money.usualSpending
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.days
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The longest history that the sheets by months show. */
internal const val MaxMonths = 120

/** A longer period has more than one day in a point of the spending sheet. */
internal const val MaxPoints = 92

private const val MaxDailyBars = 62
private const val MaxWeeklyDays = 434
private const val Week = 7

/** A month of the user, named like the one that is shown. Amounts are in the base currency. */
@Immutable
data class MonthTrend(
    val month: YearMonth,
    val from: LocalDate,
    val to: LocalDate,
    val income: Double,
    val expense: Double,
    /** The total balance at the end of the month, or now for the current month. */
    val balance: Double,
)

/** A day, or a few days in a row when the period is long. */
@Immutable
data class DayPoint(val from: LocalDate, val to: LocalDate, val amount: Double)

/** The points of a sheet by days: [points] go until today, [count] is how many there are when the period is over. */
@Immutable
data class DayPoints(val points: ImmutableList<DayPoint>, val count: Int)

/** The two sheets by days of the chosen period. */
@Immutable
data class DaysTrend(
    val from: LocalDate,
    /** The last day of the period, so it can be after [today]. */
    val to: LocalDate,
    val today: LocalDate,
    /** Spent in the period until today. */
    val total: Double,
    val averagePerDay: Double,
    /** What was spent per day in each point. */
    val perDay: DayPoints,
    /** What was spent from the first day until the end of each point. */
    val cumulative: DayPoints,
    /** "Biasanya" at each point of [cumulative]. Only a month has one. */
    val usual: ImmutableList<Double>?,
)

@Immutable
data class Trends(
    val days: DaysTrend,
    /** [MaxMonths] months, the current one last. */
    val months: ImmutableList<MonthTrend>,
    /** The first month with a transaction, the current one without any. */
    val firstMonth: Int,
    /** The month of the balance and of the difference. */
    val chosen: Int,
    /** There is a transaction besides the opening balances. */
    val isRecorded: Boolean,
    /** False while no account of the total has its balance filled in. */
    val hasBalance: Boolean,
    val startDay: Int,
    /** Of the base currency. */
    val decimals: Int,
)

/** One month, for its summary. */
@Immutable
data class MonthSummary(
    val month: MonthTrend,
    /** Spent more than in the month before, null when that one has no transaction. */
    val change: Double?,
    val isOver: Boolean,
)

/**
 * The money rules of 08 for Tren and for the summary of one month. Income and expenses are of all accounts that the
 * filter takes, the balance is of the accounts in the total, or of the accounts of the filter.
 */
internal class TrendsCalculator(
    private val transactions: List<Transaction>,
    private val money: MoneyContext,
    accounts: List<Account>,
    /** The accounts without a balance yet. */
    unfilled: Set<UUID>,
    filter: InsightFilter,
    private val startDay: Int,
) {
    private val rules = PeriodRules(startDay)

    /** Without the opening balances, which only count in the balance. */
    private val ordinary = transactions.filterNot { it.id.isOpening }
    private val happened = ordinary.filter { it.happened(money.today, money.dayOf) }
    private val entries = ordinary
        .entries(money.today, money.knownCategories, money.dayOf, money.toBase)
        .filter(filter::accepts)
    private val firstDay = happened.minOfOrNull { money.dayOf(it.time) }

    private val counted = filter.accounts.ifEmpty {
        accounts.filter { it.includeInBalance }.map { it.id.value }.toSet()
    }
    private val inTotal = counted - unfilled
    private val hasBalance = counted.isEmpty() || inTotal.isNotEmpty()
    private val balanceToday = transactions
        .filter { it.settled && (it.id.isOpening || money.dayOf(it.time) <= money.today) }
        .sumOf { it.effectOn(inTotal, money.toBase) }

    fun trends(period: KitPeriod): Trends {
        val current = rules.monthOf(money.today)
        val months = months(current)
        val firstMonth = firstDay
            ?.let { MaxMonths - 1 - ChronoUnit.MONTHS.between(rules.monthOf(it), current).toInt() }
            ?.coerceIn(0, MaxMonths - 1)
            ?: (MaxMonths - 1)
        // A month that has not started, or one without history, has the balance of now
        val asked = (period as? KitPeriod.Month)?.name?.takeIf { rules.range(it).from <= money.today }
        val chosen = months.indexOfFirst { it.month == asked }.takeIf { it >= firstMonth } ?: months.lastIndex
        return Trends(
            days = days(period),
            months = months,
            firstMonth = firstMonth,
            chosen = chosen,
            isRecorded = ordinary.any { it.settled },
            hasBalance = hasBalance,
            startDay = startDay,
            decimals = money.decimals,
        )
    }

    fun summary(name: YearMonth): MonthSummary {
        val range = rules.range(name)
        val before = rules.range(name.minusMonths(1))
        val month = MonthTrend(
            month = name,
            from = range.from,
            to = range.to,
            income = entries.income(range).toDouble(),
            expense = entries.expense(range).toDouble(),
            balance = transactions
                .balanceAt(range.to, balanceToday, money.today, inTotal, money.dayOf, money.toBase)
                .toDouble(),
        )
        val change = if (happened.any { money.dayOf(it.time) in before }) {
            (entries.expense(range) - entries.expense(before)).toDouble()
        } else {
            null
        }
        return MonthSummary(month = month, change = change, isOver = range.to < money.today)
    }

    private fun months(current: YearMonth): ImmutableList<MonthTrend> {
        val entriesOf = entries.groupBy { rules.monthOf(it.day) }
        val effects = happened.groupBy { rules.monthOf(money.dayOf(it.time)) }
            .mapValues { (_, ofMonth) -> ofMonth.sumOf { it.effectOn(inTotal, money.toBase) } }
        var balance = balanceToday
        return List(MaxMonths) { back ->
            val name = current.minusMonths(back.toLong())
            val range = rules.range(name)
            val ofMonth: List<Entry> = entriesOf[name].orEmpty()
            val month = MonthTrend(
                month = name,
                from = range.from,
                to = range.to,
                income = ofMonth.income(range).toDouble(),
                expense = ofMonth.expense(range).toDouble(),
                balance = balance.toDouble(),
            )
            balance -= effects[name] ?: BigDecimal.ZERO
            month
        }.asReversed().toImmutableList()
    }

    private fun days(period: KitPeriod): DaysTrend {
        val today = money.today
        val range = period.days(startDay, today, firstDay)
        val from = range.from
        val to = maxOf(from, range.to)
        val length = DayRange(from, to).days
        val now = if (today < from) 0 else DayRange(from, minOf(today, to)).days

        val spent = entries.filterNot { it.isIncome }
            .groupBy { it.day }
            .mapValues { (_, ofDay) -> ofDay.sumOf { it.amount } }
        // Item d is what was spent on the first d days
        val running = (0 until now).runningFold(BigDecimal.ZERO) { sum, day ->
            sum + (spent[from.plusDays(day.toLong())] ?: BigDecimal.ZERO)
        }
        val total = running.last()

        fun points(step: Int, amount: (start: Int, end: Int) -> BigDecimal) = DayPoints(
            points = List(parts(now, step)) {
                val first = from.plusDays(it.toLong() * step)
                DayPoint(
                    from = first,
                    to = minOf(first.plusDays(step - 1L), to),
                    amount = amount(it * step, minOf((it + 1) * step, now)).toDouble(),
                )
            }.toImmutableList(),
            count = parts(length, step),
        )

        val barStep = when {
            length <= MaxDailyBars -> 1
            length <= MaxWeeklyDays -> Week
            else -> parts(length, MaxWeeklyDays) * Week
        }
        val step = parts(length, MaxPoints)
        val cumulative = points(step) { _, end -> running[end] }
        return DaysTrend(
            from = from,
            to = to,
            today = today,
            total = total.toDouble(),
            averagePerDay = if (now == 0) {
                0.0
            } else {
                total.divide(now.toBigDecimal(), money.decimals, RoundingMode.HALF_UP).toDouble()
            },
            perDay = points(barStep) { start, end ->
                (running[end] - running[start]).divide((end - start).toBigDecimal(), MathContext.DECIMAL64)
            },
            cumulative = cumulative,
            usual = (period as? KitPeriod.Month)?.let { usual(it.name, step, cumulative.count) },
        )
    }

    private fun usual(month: YearMonth, step: Int, count: Int): ImmutableList<Double>? {
        val recorded = ordinary.filter { it.settled }.map { money.dayOf(it.time) }.toSet()
        return usualSpending(entries, recorded, month, money.today, rules)?.let { perDay ->
            List(count) {
                val sum = perDay[minOf((it + 1) * step, perDay.size) - 1]
                sum.setScale(money.decimals, RoundingMode.HALF_UP).toDouble()
            }.toImmutableList()
        }
    }
}

/** How many parts of [size] it takes to hold [whole]. */
private fun parts(whole: Int, size: Int): Int = (whole + size - 1) / size
