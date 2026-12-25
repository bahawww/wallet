package com.ivy.accounts

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Income
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.model.getFromAccount
import com.ivy.data.model.getFromValue
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.transaction.CalcTrnsIncomeExpenseAct
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A planned payment that is not paid yet. */
@Immutable
data class DuePayment(
    val id: UUID,
    val type: TransactionType,
    val title: String?,
    val category: Category?,
    val dueDate: LocalDate,
    val amount: Double,
    val currency: String,
)

@Immutable
data class DuePayments(
    val payments: ImmutableList<DuePayment>,
    /** In the base currency. Below zero when more goes out than comes in. */
    val change: Double,
)

/**
 * What is still planned until a day, also what is overdue. Transfers and the accounts that are not in
 * the total balance are left out, because they do not change it.
 */
class DuePaymentsAct @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val accountsAct: AccountsAct,
    private val calcTrnsIncomeExpenseAct: CalcTrnsIncomeExpenseAct,
    private val timeConverter: TimeConverter,
) {
    suspend operator fun invoke(until: Instant, baseCurrency: String): DuePayments {
        val accounts = accountsAct(Unit)
        val inTotal = accounts.filter { it.includeInBalance }.mapTo(mutableSetOf()) { it.id }
        val due = transactionRepository
            .findAllDueToBetween(startDate = FromToTimeRange(null, until).from(), endDate = until)
            .filter { !it.settled && it !is Transfer && it.getFromAccount().value in inTotal }
            .sortedBy { it.time }
        if (due.isEmpty()) return DuePayments(payments = persistentListOf(), change = 0.0)

        val sums = calcTrnsIncomeExpenseAct(
            CalcTrnsIncomeExpenseAct.Input(
                transactions = due,
                baseCurrency = baseCurrency,
                accounts = accounts
            )
        )
        val categories = categoryRepository.findAll().associateBy { it.id }
        return DuePayments(
            payments = due.map { it.toDuePayment(categories) }.toImmutableList(),
            change = (sums.income - sums.expense).toDouble()
        )
    }

    private fun Transaction.toDuePayment(categories: Map<CategoryId, Category>): DuePayment {
        val value = getFromValue()
        return DuePayment(
            id = id.value,
            type = if (this is Income) TransactionType.INCOME else TransactionType.EXPENSE,
            title = title?.value,
            category = category?.let(categories::get),
            dueDate = with(timeConverter) { time.toLocalDate() },
            amount = value.amount.value,
            currency = value.asset.code
        )
    }
}
