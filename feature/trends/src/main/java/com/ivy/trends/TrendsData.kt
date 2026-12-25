package com.ivy.trends

import androidx.compose.runtime.Immutable
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.AccountId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The longest history that a chart shows. */
internal const val MaxMonths = 120

/** A longer period has more than one day in a point of its chart. */
internal const val MaxPoints = 92

/** A month of the user, which starts on their start day. Amounts are in the base currency. */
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

/** What was spent on a day, or on a few days in a row when the period is long. */
@Immutable
data class DaySpending(val from: LocalDate, val to: LocalDate, val amount: Double)

/** What was spent in the chosen period, in the base currency. */
@Immutable
data class Spending(
    val from: LocalDate,
    /** The last day of the period, so it can be after [today]. */
    val to: LocalDate,
    val today: LocalDate,
    /** Of the whole period, like on the other screens. */
    val total: Double,
    /** Until today. Empty when all of the period is still to come. */
    val days: ImmutableList<DaySpending>,
    /** How many [days] there are when the period is over. */
    val count: Int,
    /** The last 7 days start 7 times 24 hours ago, which is in the middle of a day. */
    val startsWithinDay: Boolean = false,
) {
    /** Of one of the [days], which has more than one day when the period is long. */
    val average: Double = if (days.isEmpty()) 0.0 else days.sumOf { it.amount } / days.size
    val averagePerDay: Double = if (days.isEmpty()) {
        0.0
    } else {
        val whole = daysBetween(from, days.last().to) + if (startsWithinDay) 0 else 1
        days.sumOf { it.amount } / whole.coerceAtLeast(1)
    }
    val highest: DaySpending? = days.maxByOrNull { it.amount }
    val isPerDay: Boolean get() = count == daysBetween(from, to) + 1
}

internal data class History(
    /** [MaxMonths] months, the current one last. */
    val months: List<MonthTrend>,
    /** The first month that has a transaction, null without any. */
    val firstWithData: Int?,
)

/**
 * The same rules as the home screen: only accounts that are included in the balance, no planned
 * payments that are not paid, no transfers in income and expenses, and no transactions after now
 * in the balance. Amounts are added up per currency and then exchanged.
 */
internal class TrendsCalculator(
    private val currencyOfAccount: Map<UUID, String>,
    private val startDayOfMonth: Int,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
    private val exchange: suspend (amount: BigDecimal, currency: String) -> BigDecimal,
) {
    suspend fun history(transactions: List<Transaction>): History {
        val now = timeProvider.utcNow()
        val calendarMonth = YearMonth.from(timeProvider.localDateNow())
        val current = if (now < rangeOf(calendarMonth).from()) {
            calendarMonth.minusMonths(1)
        } else {
            calendarMonth
        }
        val months = List(MaxMonths) { current.minusMonths((MaxMonths - 1 - it).toLong()) }
        val ranges = months.map(::rangeOf)
        val starts = ranges.map { it.from() }
        val end = ranges.last().to()

        val ledger = Ledger(currencyOfAccount)
        for (transaction in transactions) {
            val time = transaction.time
            if (!transaction.settled || time > end) continue
            val found = starts.binarySearch(time)
            // -1 is a transaction from before the oldest month
            val month = if (found >= 0) found else -found - 2
            ledger.add(transaction, month, happened = time <= now)
        }
        val totals = ledger.totals

        val balances = totals.mapValues { (_, total) -> total.change[0] }.toMutableMap()
        val trends = months.mapIndexed { index, month ->
            for ((currency, total) in totals) {
                balances[currency] = balances.getValue(currency) + total.change[index + 1]
            }
            MonthTrend(
                month = month,
                from = dateOf(ranges[index].from()),
                to = dateOf(ranges[index].to()),
                income = sum(totals.mapValues { (_, total) -> total.income[index] }),
                expense = sum(totals.mapValues { (_, total) -> total.expense[index] }),
                balance = sum(balances),
            )
        }
        return History(months = trends, firstWithData = ledger.first)
    }

    suspend fun spending(transactions: List<Transaction>, period: TimePeriod): Spending {
        val today = timeProvider.localDateNow()
        val range = period.toRange(startDayOfMonth, timeConverter, timeProvider)
        val expenses = transactions.filterIsInstance<Expense>().filter {
            it.settled && it.account.value in currencyOfAccount && range.includes(it.time)
        }
        // A period without a start begins with what is known
        val from = range.from?.let(::dateOf) ?: expenses.minOfOrNull { it.time }?.let(::dateOf) ?: today
        // Only a month shows its days to come
        val end = range.to?.let(::dateOf)?.takeIf { period.month != null || it < today } ?: today
        val to = maxOf(from, end)

        val length = daysBetween(from, to) + 1
        val step = (length + MaxPoints - 1) / MaxPoints
        val count = (length + step - 1) / step
        val shown = if (today < from) 0 else minOf(daysBetween(from, today) / step + 1, count)

        val amounts = List(shown) { HashMap<String, BigDecimal>() }
        val total = HashMap<String, BigDecimal>()
        for (expense in expenses) {
            val currency = currencyOfAccount.getValue(expense.account.value)
            val amount = expense.value.amount.value.toBigDecimal()
            total.merge(currency, amount, BigDecimal::add)
            val day = dateOf(expense.time)
            if (day <= today) amounts[daysBetween(from, day) / step].merge(currency, amount, BigDecimal::add)
        }
        return Spending(
            from = from,
            to = to,
            today = today,
            total = sum(total),
            days = amounts.mapIndexed { index, amount ->
                val first = from.plusDays(index.toLong() * step)
                DaySpending(first, minOf(first.plusDays(step - 1L), to), sum(amount))
            }.toImmutableList(),
            count = count,
            startsWithinDay = range.from?.let { it > startOf(from) } == true
        )
    }

    private fun rangeOf(month: YearMonth) = TimePeriod(
        month = Month(month.monthValue, ""),
        year = month.year
    ).toRange(startDayOfMonth, timeConverter, timeProvider)

    private fun dateOf(time: Instant): LocalDate = with(timeConverter) { time.toLocalDate() }

    private fun startOf(day: LocalDate): Instant = with(timeConverter) { day.atStartOfDay().toUTC() }

    private suspend fun sum(amounts: Map<String, BigDecimal>): Double {
        var sum = BigDecimal.ZERO
        for ((currency, amount) in amounts) {
            sum += exchange(amount, currency)
        }
        return sum.toDouble()
    }
}

private fun daysBetween(from: LocalDate, to: LocalDate): Int = ChronoUnit.DAYS.between(from, to).toInt()

private class Ledger(private val currencyOfAccount: Map<UUID, String>) {
    val totals = HashMap<String, CurrencyTotals>()
    var first: Int? = null
        private set

    /** [month] is -1 before the oldest month. Only what [happened] changes the balance. */
    fun add(transaction: Transaction, month: Int, happened: Boolean) {
        when (transaction) {
            is Income -> count(transaction.account, transaction.value, month) {
                if (month >= 0) income[month] += it
                if (happened) change[month + 1] += it
            }

            is Expense -> count(transaction.account, transaction.value, month) {
                if (month >= 0) expense[month] += it
                if (happened) change[month + 1] -= it
            }

            is Transfer -> if (happened) {
                count(transaction.fromAccount, transaction.fromValue, month) {
                    change[month + 1] -= it
                }
                count(transaction.toAccount, transaction.toValue, month) {
                    change[month + 1] += it
                }
            }
        }
    }

    private fun count(
        account: AccountId,
        value: PositiveValue,
        month: Int,
        add: CurrencyTotals.(BigDecimal) -> Unit,
    ) {
        val currency = currencyOfAccount[account.value] ?: return
        totals.getOrPut(currency) { CurrencyTotals() }.add(value.amount.value.toBigDecimal())
        val shown = month.coerceAtLeast(0)
        first = minOf(first ?: shown, shown)
    }
}

private class CurrencyTotals {
    val income = Array(MaxMonths) { BigDecimal.ZERO }
    val expense = Array(MaxMonths) { BigDecimal.ZERO }

    /** How the balance changed: index 0 is everything before the oldest month. */
    val change = Array(MaxMonths + 1) { BigDecimal.ZERO }
}
