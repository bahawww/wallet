package com.ivy.legacy.domain.action.budget

import arrow.core.Option
import arrow.core.toOption
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.IntervalType
import com.ivy.domain.money.BudgetShare
import com.ivy.domain.money.BudgetTotals
import com.ivy.domain.money.totals
import com.ivy.data.temp.migration.getValue
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.toCloseTimeRange
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.datamodel.ExchangeRate
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.utils.ioThread
import com.ivy.ui.time.DevicePreferences
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.budget.BudgetsAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.transaction.HistoryTrnsAct
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import com.ivy.wallet.domain.pure.exchange.exchange
import com.ivy.wallet.domain.pure.transaction.trnCurrency
import kotlinx.collections.immutable.ImmutableList
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.NavigableMap
import java.util.TreeMap
import javax.inject.Inject

/** [range] are the days of the [period]. */
data class BudgetSpent(
    val budget: Budget,
    val spent: Double,
    val period: BudgetPeriod,
    val range: FromToTimeRange,
)

data class CurrentBudgets(
    val budgets: List<BudgetSpent>,
    val month: FromToTimeRange,
    val week: FromToTimeRange,
    /** The first days of all current periods, also of those that no budget has. */
    val periodStarts: Set<LocalDate>,
    val baseCurrency: String,
    val accounts: ImmutableList<Account>,
)

/** The big numbers of Budget and the pocket of the wallet on Beranda. */
fun CurrentBudgets.totals(): BudgetTotals = budgets.map {
    BudgetShare(
        isWeekly = it.budget.period == IntervalType.WEEK,
        isForAll = it.budget.parseCategoryIds().isEmpty(),
        limit = it.period.limit.toBigDecimal(),
        spent = it.spent.toBigDecimal(),
    )
}.totals()

/** Whether [expense] is of an account and a category of this budget. */
fun Budget.counts(expense: Expense): Boolean = expenseFilter()(expense)

/** Reads the ids of the budget once for many expenses. */
private fun Budget.expenseFilter(): (Expense) -> Boolean {
    val accounts = parseAccountIds().map(::AccountId).toSet()
    val categories = parseCategoryIds().map(::CategoryId).toSet()
    return { expense ->
        (accounts.isEmpty() || expense.account in accounts) &&
            (categories.isEmpty() || expense.category in categories)
    }
}

enum class BudgetLevel { NEAR, EXCEEDED }

private const val NearLimit = "0.8"

fun budgetLevel(spent: Double, limit: Double): BudgetLevel? = when {
    spent > limit -> BudgetLevel.EXCEEDED
    // Not in Double, where 0.8 * 3 is over 2.4
    limit > 0 && limit.isFinite() &&
        spent.toBigDecimal() >= limit.toBigDecimal() * BigDecimal(NearLimit) -> BudgetLevel.NEAR

    else -> null
}

private data class DayExpense(
    val day: LocalDate,
    val expense: Expense,
    val amount: BigDecimal,
)

/** The budgets with what was spent of them in their current period. */
@Suppress("LongParameterList")
class CurrentBudgetsAct @Inject constructor(
    private val sharedPrefs: SharedPrefs,
    private val accountsAct: AccountsAct,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val budgetsAct: BudgetsAct,
    private val historyTrnsAct: HistoryTrnsAct,
    private val exchangeRatesDao: ExchangeRatesDao,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
    private val devicePreferences: DevicePreferences,
) {
    suspend operator fun invoke(): CurrentBudgets {
        val accounts = accountsAct(Unit)
        val baseCurrency = baseCurrencyAct(Unit)
        val calendar = calendar()
        val today = timeProvider.localDateNow()
        val budgets = spentOf(budgetsAct(Unit), accounts, baseCurrency, calendar, today)

        fun start(period: IntervalType) = calendar.start(today, period)
        fun range(period: IntervalType) = range(start(period), calendar.next(today, period))
        return CurrentBudgets(
            budgets = budgets,
            month = range(IntervalType.MONTH),
            week = range(IntervalType.WEEK),
            periodStarts = budgets.map { it.period.start }.toSet() +
                start(IntervalType.MONTH) + start(IntervalType.WEEK),
            baseCurrency = baseCurrency,
            accounts = accounts,
        )
    }

    /** The current period of a [budget] that can differ from the saved one. */
    suspend fun currentPeriod(budget: Budget): BudgetPeriod = spentOf(
        budgets = listOf(budget),
        accounts = accountsAct(Unit),
        baseCurrency = baseCurrencyAct(Unit),
        calendar = calendar(),
        today = timeProvider.localDateNow(),
    ).single().period

    fun currentStart(period: IntervalType): LocalDate =
        calendar().start(timeProvider.localDateNow(), period)

    private fun calendar(): BudgetCalendar = BudgetCalendar(
        // Not from IvyWalletCtx: it isn't loaded when this runs in the background
        startDayOfMonth = sharedPrefs.getInt(SharedPrefs.START_DATE_OF_MONTH, 1),
        firstDayOfWeek = WeekFields.of(devicePreferences.locale()).firstDayOfWeek,
    )

    private suspend fun spentOf(
        budgets: List<Budget>,
        accounts: List<Account>,
        baseCurrency: String,
        calendar: BudgetCalendar,
        today: LocalDate,
    ): List<BudgetSpent> = ioThread {
        if (budgets.isEmpty()) return@ioThread emptyList()

        // Loaded once for all budgets and periods
        val range = range(
            start = budgets.minOf { it.firstCountedDay(today, calendar) },
            end = budgets.maxOf { calendar.next(today, it.period) },
        )
        val expenses = expenses(range, accounts, baseCurrency)
        budgets.map { budget ->
            val byDay = expensesByDay(budget, expenses)
            val spent = { from: LocalDate, until: LocalDate ->
                // Not in Double, where 1.1 + 1.1 + 1.1 is over a budget of 3.3
                byDay.subMap(from, until).values.fold(BigDecimal.ZERO, BigDecimal::add)
            }
            val period = budget.currentPeriod(today, calendar, spent)
            BudgetSpent(
                budget = budget,
                spent = spent(period.start, period.end).toDouble(),
                period = period,
                range = range(period.start, period.end),
            )
        }
    }

    private fun range(start: LocalDate, end: LocalDate): FromToTimeRange = with(timeConverter) {
        FromToTimeRange(
            from = start.atStartOfDay().toUTC(),
            to = end.atStartOfDay().toUTC().minusNanos(1),
        )
    }

    private fun expensesByDay(
        budget: Budget,
        expenses: List<DayExpense>,
    ): NavigableMap<LocalDate, BigDecimal> {
        val counts = budget.expenseFilter()
        val byDay = TreeMap<LocalDate, BigDecimal>()
        expenses
            .filter { counts(it.expense) }
            .forEach { byDay.merge(it.day, it.amount, BigDecimal::add) }
        return byDay
    }

    /** Without transfers, for simplicity. */
    private suspend fun expenses(
        range: FromToTimeRange,
        accounts: List<Account>,
        baseCurrency: String,
    ): List<DayExpense> {
        // One query per currency and not per transaction
        val rates = mutableMapOf<Pair<String, String>, Option<ExchangeRate>>()
        return historyTrnsAct(range.toCloseTimeRange())
            .filterIsInstance<Expense>()
            .map { expense ->
                val amount = exchange(
                    data = ExchangeData(
                        baseCurrency = baseCurrency,
                        fromCurrency = trnCurrency(expense, accounts, baseCurrency),
                    ),
                    amount = expense.getValue(),
                    getExchangeRate = { from, to ->
                        rates.getOrPut(from to to) {
                            exchangeRatesDao.findByBaseCurrencyAndCurrency(from, to)
                                ?.toLegacyDomain().toOption()
                        }.orNull()
                    },
                ).orNull() ?: BigDecimal.ZERO
                DayExpense(
                    day = with(timeConverter) { expense.time.toLocalDate() },
                    expense = expense,
                    amount = amount,
                )
            }
    }
}
