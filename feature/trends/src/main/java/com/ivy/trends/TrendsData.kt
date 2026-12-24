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
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/** The longest history that a scrollable chart shows. */
internal const val MaxMonths = 120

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
internal suspend fun historyOf(
    transactions: List<Transaction>,
    currencyOfAccount: Map<UUID, String>,
    startDayOfMonth: Int,
    timeProvider: TimeProvider,
    timeConverter: TimeConverter,
    exchange: suspend (amount: BigDecimal, currency: String) -> BigDecimal,
): History {
    fun rangeOf(month: YearMonth) = TimePeriod(
        month = Month(month.monthValue, ""),
        year = month.year
    ).toRange(startDayOfMonth, timeConverter, timeProvider)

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
    suspend fun sum(amountOf: (currency: String, total: CurrencyTotals) -> BigDecimal): Double {
        var sum = BigDecimal.ZERO
        for ((currency, total) in totals) {
            sum += exchange(amountOf(currency, total), currency)
        }
        return sum.toDouble()
    }

    return History(
        months = months.mapIndexed { index, month ->
            for ((currency, total) in totals) {
                balances[currency] = balances.getValue(currency) + total.change[index + 1]
            }
            with(timeConverter) {
                MonthTrend(
                    month = month,
                    from = ranges[index].from().toLocalDate(),
                    to = ranges[index].to().toLocalDate(),
                    income = sum { _, total -> total.income[index] },
                    expense = sum { _, total -> total.expense[index] },
                    balance = sum { currency, _ -> balances.getValue(currency) },
                )
            }
        },
        firstWithData = ledger.first
    )
}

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
