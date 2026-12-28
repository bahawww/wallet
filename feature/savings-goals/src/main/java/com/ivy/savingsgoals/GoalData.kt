package com.ivy.savingsgoals

import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.domain.money.currencyDecimals
import com.ivy.ui.kit.model.AccountUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.roundToInt

/** A goal money is a note on a part of the balance of its account. Both are in its currency. */
data class GoalsData(
    /** In the order of the jars. All their accounts are in [accounts]. */
    val goals: ImmutableList<SavingsGoalEntity>,
    /** With their balances, in the order of the app. */
    val accounts: ImmutableList<AccountUi>,
    val base: String,
    /** What one of a currency is in [base]. No entry without a rate. */
    val rates: ImmutableMap<String, BigDecimal>,
)

private const val FullPercent = 100
private const val MostMonths = 132L
private val MostSaved = BigDecimal("999999999999")

// A coin is worth too much to round to a whole one
private const val CryptoDecimals = 8

internal val SavingsGoalEntity.kept: Double get() = saved ?: 0.0

/** 0 to 1 and more: how much of the target is there. */
internal fun SavingsGoalEntity.part(): Double = if (amount > 0) kept / amount else 0.0

/** 100 only when it is full. */
internal fun percentOf(part: Double): Int =
    if (part >= 1) FullPercent else (part * FullPercent).roundToInt().coerceAtMost(FullPercent - 1)

internal fun SavingsGoalEntity.month(): YearMonth? =
    deadlineEpochDay?.let { YearMonth.from(LocalDate.ofEpochDay(it)) }

/** The deadline is the last day of the picked month. */
internal fun YearMonth.lastEpochDay(): Long = atEndOfMonth().toEpochDay()

internal fun deadlineRange(today: LocalDate): ClosedRange<YearMonth> {
    val month = YearMonth.from(today)
    return month.plusMonths(1)..month.plusMonths(MostMonths)
}

internal fun GoalsData.account(id: UUID): AccountUi? = accounts.find { it.id == id }

internal fun GoalsData.savedIn(accountId: UUID): BigDecimal =
    goals.filter { it.accountId == accountId }
        .sumOf { BigDecimal.valueOf(it.kept) }

/** What of the balance no goal has taken. */
internal fun GoalsData.free(accountId: UUID): Double {
    val balance = BigDecimal.valueOf(account(accountId)?.balance ?: 0.0)
    return (balance - savedIn(accountId)).toDouble().coerceAtLeast(0.0)
}

/** Null without a rate. */
internal fun GoalsData.convert(value: BigDecimal, from: String, to: String): BigDecimal? {
    if (from == to) return value
    val source = rates[from]
    val target = rates[to]
    return if (source == null || target == null) {
        null
    } else {
        value.multiply(source).divide(target, MathContext.DECIMAL64)
    }
}

private fun GoalsData.inBase(value: BigDecimal, currency: String): Double =
    convert(value, currency, base)?.toDouble() ?: 0.0

internal fun GoalsData.total(): Double = accounts.sumOf { inBase(savedIn(it.id), it.currency) }

/** How much the balances are below what the goals say is in them. */
internal fun GoalsData.shortfall(): Double = accounts.sumOf {
    val balance = BigDecimal.valueOf(it.balance ?: 0.0).max(BigDecimal.ZERO)
    val missing = savedIn(it.id) - balance
    if (missing.signum() > 0) inBase(missing, it.currency) else 0.0
}

/** Money of a goal in another currency, rounded as it is saved. */
internal fun rounded(value: BigDecimal, currency: String): Double =
    value.setScale(currencyDecimals(currency), RoundingMode.HALF_UP).toDouble()

/** [change] is negative to take money out. */
internal fun SavingsGoalEntity.plus(change: Double): SavingsGoalEntity {
    val sum = BigDecimal.valueOf(kept) + BigDecimal.valueOf(change)
    return copy(saved = sum.max(BigDecimal.ZERO).min(MostSaved).toDouble())
}

/** The third number of one goal. */
internal sealed interface Pace {
    data class Extra(val value: Double) : Pace
    data class Missing(val value: Double) : Pace
    data class PerMonth(val value: Double) : Pace
}

internal fun pace(goal: SavingsGoalEntity, currency: String, today: LocalDate): Pace {
    val target = BigDecimal.valueOf(goal.amount)
    val saved = BigDecimal.valueOf(goal.kept)
    val rest = target - saved
    val perMonth = goal.deadlineEpochDay?.let {
        val decimals = if (currencyDecimals(currency) == CryptoDecimals) CryptoDecimals else 0
        monthlySaving(target, saved, LocalDate.ofEpochDay(it), today, decimals)
    }
    return when {
        rest.signum() < 0 -> Pace.Extra(rest.negate().toDouble())
        perMonth == null -> Pace.Missing(rest.toDouble())
        else -> Pace.PerMonth(perMonth.toDouble())
    }
}

/** The month in which [rest] is there with [perMonth] each month. */
internal fun deadlineFor(rest: Double, perMonth: Double, today: LocalDate): YearMonth {
    val months = BigDecimal.valueOf(rest)
        .divide(BigDecimal.valueOf(perMonth), 0, RoundingMode.CEILING)
        .max(BigDecimal.ONE)
        .min(BigDecimal.valueOf(MostMonths))
    return YearMonth.from(today).plus(months.toLong(), ChronoUnit.MONTHS)
}

/** A goal that goes to another account takes its money along: it must fit there. */
internal sealed interface Move {
    data object NoRate : Move
    data class NotEnough(val free: Double, val account: AccountUi) : Move
    data class Done(val goal: SavingsGoalEntity) : Move
}

internal fun GoalsData.move(goal: SavingsGoalEntity, to: AccountUi): Move {
    val from = account(goal.accountId)?.currency ?: base
    val saved = convert(BigDecimal.valueOf(goal.kept), from, to.currency)
    val target = convert(BigDecimal.valueOf(goal.amount), from, to.currency)
    val free = free(to.id)
    return when {
        saved == null || target == null -> Move.NoRate
        saved.toDouble() > free -> Move.NotEnough(free, to)
        from == to.currency -> Move.Done(goal.copy(accountId = to.id))
        else -> Move.Done(
            goal.copy(
                accountId = to.id,
                amount = rounded(target, to.currency),
                saved = rounded(saved, to.currency),
            )
        )
    }
}

/** The other account with the most money, for the transfer that makes room. */
internal fun GoalsData.transferSource(to: UUID): AccountUi? = accounts
    .filter { it.id != to && (it.balance ?: 0.0) > 0 }
    .maxByOrNull { it.converted ?: 0.0 }

/** What is [missing] in the currency [to], rounded up. Null = nothing to fill in. */
internal fun GoalsData.transferAmount(missing: Double, from: String, to: String): Double? =
    convert(BigDecimal.valueOf(missing), from, to)
        ?.takeIf { it.signum() > 0 }
        ?.setScale(currencyDecimals(to), RoundingMode.CEILING)
        ?.toDouble()
