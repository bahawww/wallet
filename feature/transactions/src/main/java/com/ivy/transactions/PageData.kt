package com.ivy.transactions

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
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
import com.ivy.domain.money.balanceAt
import com.ivy.domain.money.effectOn
import com.ivy.domain.money.entries
import com.ivy.domain.money.expense
import com.ivy.domain.money.happened
import com.ivy.domain.money.income
import com.ivy.legacy.ui.kit.toBill
import com.ivy.legacy.ui.kit.toDays
import com.ivy.legacy.ui.kit.toUi
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.days
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.time.ZoneId
import java.util.UUID

/** What one load reads. [accounts] in the order of the app, [transactions] with the opening balances. */
internal class PageData(
    val accounts: List<Account>,
    val categories: List<Category>,
    val categoryTypes: Map<CategoryId, TransactionType>,
    val transactions: List<Transaction>,
    val money: MoneyContext,
    val zone: ZoneId,
    /** How often each subscription is due, null = once. */
    val intervals: Map<UUID, KitInterval?>,
    /** The accounts whose balance the user did not say yet. */
    val unfilled: Set<UUID>,
    /** Transfers are part of "Masuk" and "Keluar" of an account and of the totals of its days. */
    val countsTransfers: Boolean,
)

/** What a screen shows of a [PageData]. */
internal class Page(
    val account: AccountContent?,
    val category: CategoryContent?,
    val late: ImmutableList<BillUi>,
    val next: ImmutableList<BillUi>,
    /** "Berikutnya" of the current period of an account is folded at first. */
    val isNextFoldable: Boolean,
    val history: ImmutableList<DayUi>,
)

internal fun TransactionsScreen.categoryKind(): CategoryKind = when {
    unspecifiedCategory != true -> CategoryKind.Normal
    // The charts give their transfers along. The list only marks the page, they are read again
    transactions.any { it.type == TransactionType.TRANSFER } -> CategoryKind.Transfer
    else -> CategoryKind.Unspecified
}

/** Null when the account or the category of the [screen] is not there any more. */
internal fun PageData.page(screen: TransactionsScreen, period: KitPeriod, startDay: Int): Page? {
    val accountId = screen.accountId
    return when {
        accountId != null -> accountPage(accountId, period, startDay)
        screen.categoryKind() == CategoryKind.Transfer -> transferPage(screen, period, startDay)
        else -> categoryPage(screen, period, startDay)
    }
}

/** An opening balance is part of a balance and of nothing else. */
internal fun PageData.ordinary(): List<Transaction> = transactions.filterNot { it.id.isOpening }

internal fun PageData.days(period: KitPeriod, startDay: Int): DayRange {
    val first = ordinary().filter { it.happened(money.today, money.dayOf) }
        .minOfOrNull { money.dayOf(it.time) }
    return period.days(startDay, money.today, first)
}

internal fun PageData.isNewApp(): Boolean =
    accounts.any { it.id.value in unfilled } || ordinary().none { it.happened(money.today, money.dayOf) }

/** The amount as it is, in the currency of its account. */
private val OwnAmount: (PositiveValue) -> BigDecimal? = { it.amount.value.toBigDecimal() }

/** What the account has now, in its own currency. */
internal fun PageData.balanceToday(account: AccountId): BigDecimal = transactions
    .filter { it.settled && (it.id.isOpening || money.dayOf(it.time) <= money.today) }
    .sumOf { it.effectOn(setOf(account.value), OwnAmount) }

/** Zero without a rate. */
internal fun MoneyContext.inBase(amount: BigDecimal, asset: AssetCode): BigDecimal {
    if (amount.signum() == 0) return BigDecimal.ZERO
    val value = PositiveValue(PositiveDouble.unsafe(amount.abs().toDouble()), asset)
    val converted = toBase(value) ?: BigDecimal.ZERO
    return if (amount.signum() < 0) converted.negate() else converted
}

private fun MoneyContext.hasRate(asset: AssetCode): Boolean =
    toBase(PositiveValue(PositiveDouble.unsafe(1.0), asset)) != null

private fun Transaction.isOf(account: UUID): Boolean = when (this) {
    is Income -> this.account.value == account
    is Expense -> this.account.value == account
    is Transfer -> fromAccount.value == account || toAccount.value == account
}

private fun PageData.accountPage(id: UUID, period: KitPeriod, startDay: Int): Page? {
    val account = accounts.find { it.id.value == id } ?: return null
    val days = days(period, startDay)
    val own = ordinary().filter { it.isOf(id) }
    val isNewApp = isNewApp()
    val isMissing = id in unfilled
    val isPast = days.to < money.today

    val balance = balanceToday(account.id)
    val atEnd = if (isPast) {
        transactions.balanceAt(days.to, balance, money.today, setOf(id), money.dayOf, OwnAmount)
    } else {
        balance
    }
    val inPeriod = own.filter { it.happened(money.today, money.dayOf) && money.dayOf(it.time) in days }
    val number = if (isMissing) inPeriod.filterIsInstance<Expense>().sumOf { it.amount() } else atEnd
    val isForeign = account.asset != money.base
    val label = when {
        isMissing -> BalanceLabel.Spending
        isPast -> if (period is KitPeriod.Month && startDay == 1) BalanceLabel.EndOfMonth else BalanceLabel.EndOfDay
        isForeign -> BalanceLabel.Foreign
        !account.includeInBalance -> BalanceLabel.Outside
        days.from > money.today -> BalanceLabel.Today
        else -> BalanceLabel.Balance
    }
    // A past period has nothing left to pay, and a new app starts without bills
    val unpaid = if (isPast || isNewApp) emptyList() else unpaidIn(own, days)
    val (late, next) = unpaid.partition { money.dayOf(it.time) < money.today }

    return Page(
        account = AccountContent(
            account = account.toUi(),
            number = number.toDouble(),
            label = label,
            end = days.to,
            converted = if (isForeign && money.hasRate(account.asset)) {
                money.inBase(number, account.asset).toDouble()
            } else {
                null
            },
            balance = balance.toDouble(),
            income = incomeOf(account.id, inPeriod).toDouble(),
            expense = expenseOf(account.id, inPeriod).toDouble(),
            countsTransfers = countsTransfers,
            isBalanceMissing = isMissing,
            isNewApp = isNewApp,
            hasNoTransactions = own.none { it.settled },
            isCurrent = money.today in days,
            transferTo = accounts.firstOrNull { it.id != account.id }?.id?.value,
        ),
        category = null,
        late = late.map(::bill).toImmutableList(),
        next = next.map(::bill).toImmutableList(),
        isNextFoldable = money.today in days,
        history = historyOfAccount(account.id, own.filter { it.settled && money.dayOf(it.time) in days }),
    )
}

private fun Expense.amount(): BigDecimal = value.amount.value.toBigDecimal()

private fun PageData.incomeOf(account: AccountId, transactions: List<Transaction>): BigDecimal =
    transactions.sumOf {
        when {
            it is Income -> it.value.amount.value.toBigDecimal()
            it is Transfer && countsTransfers && it.toAccount == account -> it.toValue.amount.value.toBigDecimal()
            else -> BigDecimal.ZERO
        }
    }

private fun PageData.expenseOf(account: AccountId, transactions: List<Transaction>): BigDecimal =
    transactions.sumOf {
        when {
            it is Expense -> it.amount()
            it is Transfer && countsTransfers && it.fromAccount == account -> it.fromValue.amount.value.toBigDecimal()
            else -> BigDecimal.ZERO
        }
    }

/** The totals of the days are what the rows do to this account, in the currency of the app. */
private fun PageData.historyOfAccount(account: AccountId, rows: List<Transaction>): ImmutableList<DayUi> {
    val values = rows.associate {
        val effect = it.effectOn(setOf(account.value), money.toBase)
        it.id.value to effect.toDouble().takeIf { _ -> countsTransfers || it !is Transfer }
    }
    return history(rows) { values[it] }
}

private fun PageData.history(rows: List<Transaction>, value: (UUID) -> Double?): ImmutableList<DayUi> {
    val accountsById = accounts.associateBy { it.id }
    val categoriesById = categories.associateBy { it.id }
    return rows.sortedByDescending { it.time }
        .map { it.toUi(accountsById, categoriesById, zone) }
        .toDays { value(it.id) }
        .toImmutableList()
}

private fun PageData.unpaidIn(transactions: List<Transaction>, days: DayRange): List<Transaction> =
    transactions.filter { !it.settled && money.dayOf(it.time) in days }.sortedBy { it.time }

internal fun PageData.bill(transaction: Transaction): BillUi {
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

private fun PageData.categoryPage(screen: TransactionsScreen, period: KitPeriod, startDay: Int): Page? {
    val kind = screen.categoryKind()
    val category = categories.find { it.id.value == screen.categoryId }
        .takeIf { kind == CategoryKind.Normal }
    if (kind == CategoryKind.Normal && category == null) return null

    val days = days(period, startDay)
    val picked = screen.accountIdFilterList.toSet()
    val own = ordinary().filter { it.isOfCategory(category?.id?.value, picked, money.knownCategories) }
    val entries = own.entries(money.today, money.knownCategories, money.dayOf, money.toBase)
    val income = entries.income(days)
    val expense = entries.expense(days)
    val type = category?.let { categoryTypes[it.id] } ?: TransactionType.EXPENSE
    val unpaid = if (days.to < money.today) emptyList() else unpaidIn(own, days)
    val (late, next) = unpaid.partition { money.dayOf(it.time) < money.today }
    val rows = own.filter { it.settled && money.dayOf(it.time) in days }
    val everyAccount = accounts.mapTo(mutableSetOf()) { it.id.value }
    val values = rows.associate { it.id.value to it.effectOn(everyAccount, money.toBase).toDouble() }

    return Page(
        account = null,
        category = CategoryContent(
            kind = kind,
            name = category?.name?.value,
            icon = category?.icon?.id,
            type = type,
            total = (if (type == TransactionType.INCOME) income - expense else expense - income).toDouble(),
            income = income.toDouble(),
            expense = expense.toDouble(),
        ),
        late = late.map(::bill).toImmutableList(),
        next = next.map(::bill).toImmutableList(),
        isNextFoldable = false,
        history = history(rows) { values[it] },
    )
}

/** [category] null = without a category, also one that was deleted. Transfers are of none. */
private fun Transaction.isOfCategory(category: UUID?, accounts: Set<UUID>, known: Set<UUID>): Boolean {
    val (own, account) = when (this) {
        is Income -> this.category to this.account
        is Expense -> this.category to this.account
        is Transfer -> return false
    }
    return own?.value?.takeIf(known::contains) == category && (accounts.isEmpty() || account.value in accounts)
}

/** The transfers of one account in the direction of the chart that was tapped. */
private fun PageData.transferPage(screen: TransactionsScreen, period: KitPeriod, startDay: Int): Page {
    val days = days(period, startDay)
    val accounts = screen.accountIdFilterList.toSet()
    val isIncome = screen.transactionType == TransactionType.INCOME
    val rows = ordinary().filterIsInstance<Transfer>().filter {
        val side = if (isIncome) it.toAccount else it.fromAccount
        it.settled && money.dayOf(it.time) in days && (accounts.isEmpty() || side.value in accounts)
    }
    val total = rows.filter { it.happened(money.today, money.dayOf) }
        .sumOf { money.toBase(if (isIncome) it.toValue else it.fromValue) ?: BigDecimal.ZERO }
        .toDouble()

    return Page(
        account = null,
        category = CategoryContent(
            kind = CategoryKind.Transfer,
            name = null,
            icon = null,
            type = TransactionType.TRANSFER,
            total = total,
            income = 0.0,
            expense = 0.0,
        ),
        late = persistentListOf(),
        next = persistentListOf(),
        isNextFoldable = false,
        history = history(rows) { null },
    )
}
