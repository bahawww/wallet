package com.ivy.domain.usecase.transaction

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.PeriodRules
import com.ivy.domain.money.entries
import com.ivy.domain.money.expenseByMonth
import com.ivy.domain.money.happened
import kotlinx.coroutines.withContext
import java.time.YearMonth
import javax.inject.Inject

/** What PeriodSheet shows of one year. A month without an expense is not in [months]. */
data class MonthlySpending(val firstYear: Int, val months: Map<YearMonth, Double>)

class MonthlySpendingUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val moneyContext: MoneyContextUseCase,
    private val sharedPrefs: SharedPrefs,
    private val dispatchers: DispatchersProvider,
) {
    /** All accounts, without a filter. */
    suspend operator fun invoke(year: Int): MonthlySpending = withContext(dispatchers.io) {
        val context = moneyContext()
        val periods = PeriodRules(sharedPrefs.getInt(SharedPrefs.START_DATE_OF_MONTH, 1))
        val transactions = transactionRepository.findAll()
        val first = transactions.filter { it.happened(context.today, context.dayOf) }
            .minOfOrNull { context.dayOf(it.time) }
        val entries = transactions.entries(
            today = context.today,
            knownCategories = context.knownCategories,
            dayOf = context.dayOf,
            toBase = context.toBase,
        )
        MonthlySpending(
            firstYear = periods.monthOf(first ?: context.today).year,
            months = entries.expenseByMonth(year, periods).mapValues { it.value.toDouble() },
        )
    }
}
