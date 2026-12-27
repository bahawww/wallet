package com.ivy.domain.money

import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.model.isOpening
import java.math.BigDecimal
import java.math.MathContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.Currency
import java.util.UUID

/** An income or an expense that counts. All totals of the app add up these and nothing else. */
@Suppress("DataClassTypedIDs")
data class Entry(
    val id: UUID,
    val day: LocalDate,
    val isIncome: Boolean,
    /** In the base currency, zero without a rate. */
    val amount: BigDecimal,
    val account: UUID,
    val category: UUID?,
)

/** Empty means all. In [categories] null is "without a category". */
@Suppress("DataClassDefaultValues", "DataClassFunctions")
data class InsightFilter(
    val categories: Set<UUID?> = emptySet(),
    val accounts: Set<UUID> = emptySet(),
) {
    fun accepts(entry: Entry): Boolean =
        (accounts.isEmpty() || entry.account in accounts) &&
            (categories.isEmpty() || entry.category in categories)
}

/** Paid, not an opening balance, and not after today. Transfers are part of it. */
fun Transaction.happened(today: LocalDate, dayOf: (Instant) -> LocalDate): Boolean =
    settled && !id.isOpening && dayOf(time) <= today

/** [knownCategories]: a deleted category counts as "without a category". */
fun List<Transaction>.entries(
    today: LocalDate,
    knownCategories: Set<UUID>,
    dayOf: (Instant) -> LocalDate,
    toBase: (PositiveValue) -> BigDecimal?,
): List<Entry> = filter { it.happened(today, dayOf) }.mapNotNull {
    val (value, account) = when (it) {
        is Expense -> it.value to it.account
        is Income -> it.value to it.account
        is Transfer -> return@mapNotNull null
    }
    Entry(
        id = it.id.value,
        day = dayOf(it.time),
        isIncome = it is Income,
        amount = toBase(value) ?: BigDecimal.ZERO,
        account = account.value,
        category = it.category?.value?.takeIf(knownCategories::contains),
    )
}

fun Iterable<Entry>.expense(range: DayRange): BigDecimal =
    filter { !it.isIncome && it.day in range }.sumOf { it.amount }

fun Iterable<Entry>.income(range: DayRange): BigDecimal =
    filter { it.isIncome && it.day in range }.sumOf { it.amount }

/** What the cells of PeriodSheet show: the months of [year] with an expense, by the name that is shown. */
fun Iterable<Entry>.expenseByMonth(year: Int, periods: PeriodRules): Map<YearMonth, BigDecimal> =
    filterNot { it.isIncome }.groupBy { periods.monthOf(it.day) }
        .filterKeys { it.year == year }
        .mapValues { (_, entries) -> entries.sumOf { it.amount } }

/**
 * "Biasanya": item d - 1 is the average spending until day d of the up to three finished months
 * before [month]. Null without any. [recorded] are the days with any transaction, before a filter.
 */
fun usualSpending(
    entries: List<Entry>,
    recorded: Set<LocalDate>,
    month: YearMonth,
    today: LocalDate,
    periods: PeriodRules,
): List<BigDecimal>? {
    val months = (1L..UsualMonths).map { periods.range(month.minusMonths(it)) }
        .filter { range -> range.to < today && recorded.any { it in range } }
    if (months.isEmpty()) return null

    val perDay = entries.filterNot { it.isIncome }.groupingBy { it.day }
        .fold(BigDecimal.ZERO) { sum, entry -> sum + entry.amount }
    val totals = months.map { range ->
        (0L until range.days).runningFold(BigDecimal.ZERO) { sum, day ->
            sum + (perDay[range.from.plusDays(day)] ?: BigDecimal.ZERO)
        }
    }
    return (1..periods.range(month).days).map { day ->
        totals.sumOf { it[minOf(day, it.lastIndex)] }
            .divide(months.size.toBigDecimal(), MathContext.DECIMAL64)
    }
}

/** What a transaction does to the balance of the [accounts] together. */
fun Transaction.effectOn(
    accounts: Set<UUID>,
    toBase: (PositiveValue) -> BigDecimal?,
): BigDecimal {
    fun part(account: UUID, value: PositiveValue): BigDecimal =
        if (account in accounts) toBase(value) ?: BigDecimal.ZERO else BigDecimal.ZERO
    return when (this) {
        is Income -> part(account.value, value)
        is Expense -> part(account.value, value).negate()
        is Transfer -> part(toAccount.value, toValue) - part(fromAccount.value, fromValue)
    }
}

/** The balance at the end of [day], from the balance of today. An opening balance was always there. */
fun List<Transaction>.balanceAt(
    day: LocalDate,
    balanceToday: BigDecimal,
    today: LocalDate,
    accounts: Set<UUID>,
    dayOf: (Instant) -> LocalDate,
    toBase: (PositiveValue) -> BigDecimal?,
): BigDecimal = balanceToday - filter { it.happened(today, dayOf) && dayOf(it.time) > day }
    .sumOf { it.effectOn(accounts, toBase) }

/** For rounding. A code that is no real currency (crypto, own code) has eight. */
fun currencyDecimals(code: String): Int = if (code == "IDR") {
    0
} else {
    runCatching { Currency.getInstance(code).defaultFractionDigits }.getOrNull()?.coerceIn(0, 2)
        ?: OwnDecimals
}

private const val OwnDecimals = 8
private const val UsualMonths = 3L
