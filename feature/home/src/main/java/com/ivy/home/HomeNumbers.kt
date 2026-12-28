package com.ivy.home

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.model.isOpening
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.PeriodRules
import com.ivy.domain.money.entries
import com.ivy.domain.money.expense
import com.ivy.domain.money.income
import com.ivy.domain.money.usualSpending
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.legacy.ui.kit.toBill
import com.ivy.legacy.ui.kit.toDays
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.days
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** What one load reads. [transactions] with the opening balances. */
internal class HomeData(
    val accounts: List<Account>,
    val categories: List<Category>,
    val transactions: List<Transaction>,
    val money: MoneyContext,
    val zone: ZoneId,
    /** How often each subscription is due, null = once. */
    val intervals: Map<UUID, KitInterval?>,
)

/** The accounts of the screen. */
internal class Wallet(
    val cards: ImmutableList<AccountUi>,
    val others: OtherCards?,
    val total: Double,
    val hasNoBalance: Boolean,
    val accountToFill: AccountUi?,
    /** All of them, in the order of the app. */
    val accounts: ImmutableList<AccountUi>,
)

/** What the accounts have at the end of [day], each in its own currency. An opening balance was always there. */
internal fun List<Transaction>.balancesAt(
    day: LocalDate,
    dayOf: (Instant) -> LocalDate,
): Map<AccountId, BigDecimal> {
    val balances = mutableMapOf<AccountId, BigDecimal>()
    fun add(account: AccountId, value: PositiveValue, sign: Int) {
        val amount = value.amount.value.toBigDecimal() * sign.toBigDecimal()
        balances[account] = (balances[account] ?: BigDecimal.ZERO) + amount
    }
    filter { it.settled && (it.id.isOpening || dayOf(it.time) <= day) }.forEach {
        when (it) {
            is Income -> add(it.account, it.value, 1)
            is Expense -> add(it.account, it.value, -1)
            is Transfer -> {
                add(it.fromAccount, it.fromValue, -1)
                add(it.toAccount, it.toValue, 1)
            }
        }
    }
    return balances
}

/** Zero without a rate. */
internal fun MoneyContext.inBase(amount: BigDecimal, asset: AssetCode): BigDecimal {
    if (amount.signum() == 0) return BigDecimal.ZERO
    val value = PositiveValue(PositiveDouble.unsafe(amount.abs().toDouble()), asset)
    val converted = toBase(value) ?: BigDecimal.ZERO
    return if (amount.signum() < 0) converted.negate() else converted
}

internal fun MoneyContext.hasRate(asset: AssetCode): Boolean =
    toBase(PositiveValue(PositiveDouble.unsafe(1.0), asset)) != null

/**
 * [balances] false: only the names are known, the cards stand as the last time. [end] is the last day of the
 * shown period. The place of a card is by the balance of today, also for an earlier period.
 */
internal fun HomeData.wallet(
    order: AccountOrder,
    unfilled: Set<UUID>,
    isNewApp: Boolean,
    end: LocalDate,
    balances: Boolean,
): Wallet {
    val today = if (balances) transactions.balancesAt(money.today, money.dayOf) else emptyMap()
    val shown = if (balances && end < money.today) transactions.balancesAt(end, money.dayOf) else today
    fun Account.shownBalance(): BigDecimal = shown[id] ?: BigDecimal.ZERO
    fun Account.ui(): AccountUi = toUi(
        balance = shownBalance().toDouble().takeIf { balances && id.value !in unfilled },
    )

    val inBase = accounts.associate { it.id to money.inBase(today[it.id] ?: BigDecimal.ZERO, it.asset) }
        .takeIf { balances }
    val sorted = order.sorted(accounts, inBase, isNewApp)
    val wallet = sorted.filter { it.includeInBalance && money.hasRate(it.asset) }
    val split = order.wallet(wallet, inBase)
    val byId = wallet.associateBy { it.id.value }

    fun sum(of: List<Account>): Double = of.filterNot { isNewApp && it.id.value in unfilled }
        .sumOf { money.inBase(it.shownBalance(), it.asset) }
        .toDouble()

    val rest = split.rest.mapNotNull(byId::get)
    return Wallet(
        cards = split.shown.mapNotNull(byId::get).map { it.ui() }.toImmutableList(),
        others = if (rest.isEmpty()) null else OtherCards(sum(rest).takeIf { balances }),
        total = sum(wallet),
        hasNoBalance = isNewApp && wallet.isNotEmpty() && wallet.all { it.id.value in unfilled },
        // The card that stands the furthest back
        accountToFill = wallet.lastOrNull { isNewApp && it.id.value in unfilled }?.ui(),
        accounts = sorted.map { it.ui() }.toImmutableList(),
    )
}

/** What belongs to the shown period. */
internal class Numbers(
    val days: DayRange,
    val spent: Double,
    val income: Double,
    val usual: Double?,
    val dueInPeriod: Double,
    val overdue: ImmutableList<BillUi>,
    val upcoming: ImmutableList<BillUi>,
    val history: ImmutableList<DayUi>,
)

internal fun HomeData.bill(transaction: Transaction): BillUi {
    val (value, account) = when (transaction) {
        is Income -> transaction.value to transaction.account
        is Expense -> transaction.value to transaction.account
        is Transfer -> transaction.fromValue to transaction.fromAccount
    }
    val isForeign = accounts.any { it.id == account && it.asset != money.base }
    return transaction.toBill(
        every = transaction.metadata.recurringRuleId?.let(intervals::get),
        accounts = accounts.associateBy { it.id },
        categories = categories.associateBy { it.id },
        zone = zone,
        converted = money.toBase(value)?.toDouble()?.takeIf { isForeign },
    )
}

internal fun HomeData.numbers(period: KitPeriod, startDay: Int): Numbers {
    val today = money.today
    val rules = PeriodRules(startDay)
    val ordinary = transactions.filterNot { it.id.isOpening }
    val entries = ordinary.entries(today, money.knownCategories, money.dayOf, money.toBase)
    val days = period.days(startDay, today, entries.minOfOrNull { it.day } ?: today)
    val isNotStarted = days.from > today

    val unpaid = ordinary.filter { !it.settled }.sortedBy { it.time }
    val upcoming = unpaid.filter { isNotStarted && money.dayOf(it.time) in days }
    val isCurrent = period == KitPeriod.Month(rules.monthOf(today))
    val usual = if (isCurrent) {
        usualSpending(
            entries = entries,
            recorded = ordinary.filter { it.settled }.map { money.dayOf(it.time) }.toSet(),
            month = rules.monthOf(today),
            today = today,
            periods = rules,
        )?.getOrNull(DayRange(days.from, today).days - 1)
    } else {
        null
    }

    return Numbers(
        days = days,
        spent = entries.expense(days).toDouble(),
        income = entries.income(days).toDouble(),
        usual = usual?.toDouble(),
        dueInPeriod = upcoming.filterIsInstance<Expense>()
            .sumOf { money.toBase(it.value) ?: BigDecimal.ZERO }
            .toDouble(),
        overdue = unpaid.filter { money.dayOf(it.time) < today }.map(::bill).toImmutableList(),
        upcoming = upcoming.map(::bill).toImmutableList(),
        history = if (isNotStarted) emptyList<DayUi>().toImmutableList() else history(ordinary, days),
    )
}

private fun HomeData.history(ordinary: List<Transaction>, days: DayRange): ImmutableList<DayUi> {
    val accountsById = accounts.associateBy { it.id }
    val categoriesById = categories.associateBy { it.id }
    return ordinary.filter { it.settled && money.dayOf(it.time) in days }
        .sortedByDescending { it.time }
        .map { it.toUi(accountsById, categoriesById, zone) }
        .toDays { row ->
            val value = PositiveValue(PositiveDouble.unsafe(row.amount), AssetCode.unsafe(row.currency))
            val amount = money.toBase(value)?.toDouble()
            when (row.type) {
                TransactionType.INCOME -> amount
                TransactionType.EXPENSE -> amount?.unaryMinus()
                TransactionType.TRANSFER -> null
            }
        }
        .toImmutableList()
}
