package com.ivy.legacy.domain.action.budget

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.temp.migration.getAccountId
import com.ivy.data.temp.migration.getValue
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.data.model.toCloseTimeRange
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.utils.ioThread
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.budget.BudgetsAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.transaction.HistoryTrnsAct
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import com.ivy.wallet.domain.pure.transaction.trnCurrency
import kotlinx.collections.immutable.ImmutableList
import java.math.BigDecimal
import javax.inject.Inject

data class BudgetSpent(val budget: Budget, val spent: Double)

data class CurrentBudgets(
    val budgets: List<BudgetSpent>,
    val range: FromToTimeRange,
    val baseCurrency: String,
    val accounts: ImmutableList<Account>,
)

enum class BudgetLevel { NEAR, EXCEEDED }

private const val NearLimit = "0.8"

fun budgetLevel(spent: Double, limit: Double): BudgetLevel? = when {
    spent > limit -> BudgetLevel.EXCEEDED
    // Not in Double, where 0.8 * 3 is over 2.4
    limit > 0 && limit.isFinite() &&
        spent.toBigDecimal() >= limit.toBigDecimal() * BigDecimal(NearLimit) -> BudgetLevel.NEAR

    else -> null
}

/** The budgets with what was spent of them in the current period. */
@Suppress("LongParameterList")
class CurrentBudgetsAct @Inject constructor(
    private val sharedPrefs: SharedPrefs,
    private val accountsAct: AccountsAct,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val budgetsAct: BudgetsAct,
    private val historyTrnsAct: HistoryTrnsAct,
    private val exchangeAct: ExchangeAct,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) {
    suspend operator fun invoke(): CurrentBudgets {
        val accounts = accountsAct(Unit)
        val baseCurrency = baseCurrencyAct(Unit)
        // Not from IvyWalletCtx: it isn't loaded when this runs in the background
        val startDayOfMonth = sharedPrefs.getInt(SharedPrefs.START_DATE_OF_MONTH, 1)
        val range = TimePeriod.currentMonth(startDayOfMonth)
            .toRange(startDayOfMonth, timeConverter, timeProvider)
        val budgets = budgetsAct(Unit)

        val spent = ioThread {
            val transactions = historyTrnsAct(range.toCloseTimeRange())
            budgets.map {
                BudgetSpent(it, spentAmount(it, transactions, accounts, baseCurrency))
            }
        }
        return CurrentBudgets(spent, range, baseCurrency, accounts)
    }

    private suspend fun spentAmount(
        budget: Budget,
        transactions: List<Transaction>,
        accounts: List<Account>,
        baseCurrencyCode: String,
    ): Double {
        val accountsFilter = budget.parseAccountIds()
        val categoryFilter = budget.parseCategoryIds()

        return transactions
            .filter { accountsFilter.isEmpty() || accountsFilter.contains(it.getAccountId()) }
            .filter { categoryFilter.isEmpty() || categoryFilter.contains(it.category?.value) }
            // Not in Double, where 1.1 + 1.1 + 1.1 is over a budget of 3.3
            .fold(BigDecimal.ZERO) { spent, transaction ->
                when (transaction) {
                    is Income -> spent
                    is Expense -> {
                        val expense = exchangeAct(
                            ExchangeAct.Input(
                                data = ExchangeData(
                                    baseCurrency = baseCurrencyCode,
                                    fromCurrency = trnCurrency(transaction, accounts, baseCurrencyCode)
                                ),
                                amount = transaction.getValue()
                            )
                        ).orNull() ?: BigDecimal.ZERO
                        spent + expense
                    }

                    // Transfers are ignored for simplicity
                    is Transfer -> spent
                }
            }.toDouble()
    }
}
