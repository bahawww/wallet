package com.ivy.accounts

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.Transfer
import com.ivy.data.model.getFromAccount
import com.ivy.data.model.getFromValue
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.ui.kit.kitInterval
import com.ivy.legacy.ui.kit.toBill
import com.ivy.ui.kit.model.BillUi
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.transaction.CalcTrnsIncomeExpenseAct
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsGenerator
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A planned payment that is not paid yet. */
@Suppress("DataClassDefaultValues")
@Immutable
data class DuePayment(
    val id: UUID,
    val type: TransactionType,
    val title: String?,
    val category: Category?,
    val dueDate: LocalDate,
    val amount: Double,
    val currency: String,
    /** Its row. With a default, because the page of the accounts does not need one. */
    val bill: BillUi? = null,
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
    private val timeProvider: TimeProvider,
    private val ruleDao: PlannedPaymentRuleDao,
    private val generator: PlannedPaymentsGenerator,
) {
    suspend operator fun invoke(until: Instant, baseCurrency: String): DuePayments {
        val accounts = accountsAct(Unit)
        val inTotal = accounts.filter { it.includeInBalance }.associateBy { it.id }
        val rules = ruleDao.findAll().map { it.toLegacyDomain() }
        val saved = transactionRepository
            .findAllDueToBetween(startDate = FromToTimeRange(null, until).from(), endDate = until)
        val later = rules.flatMap { rule ->
            val account = inTotal[rule.accountId]
            if (account == null) emptyList() else later(rule, account, baseCurrency, until)
        }
        val due = (saved + later)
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
        val byRule = rules.associateBy { it.id }
        // Finding the icon of a row reads the whole icon list, a schedule does that only once
        val rows = mutableMapOf<List<Any?>, BillUi>()
        return DuePayments(
            payments = due.map { transaction ->
                val key = with(transaction) {
                    listOf(metadata.recurringRuleId, title, category, getFromAccount(), this is Income)
                }
                val row = rows.getOrPut(key) {
                    val rule = byRule[transaction.metadata.recurringRuleId]
                    val account = inTotal[transaction.getFromAccount().value]
                    transaction.toRow(categories, account, rule)
                }
                transaction.toDuePayment(categories, row)
            }.toImmutableList(),
            change = (sums.income - sums.expense).toDouble()
        )
    }

    /**
     * The generator saves only some payments ahead (72 of a daily rule). The ones after the last
     * known payment are only made in memory, never saved.
     */
    private suspend fun later(
        rule: PlannedPaymentRule,
        account: Account,
        baseCurrency: String,
        until: Instant,
    ): List<Transaction> {
        val occurrence = generator.occurrences(rule).takeUnless { rule.oneTime }
        val value = valueOf(rule, account.currency ?: baseCurrency)
        if (occurrence == null || value == null || rule.type == TransactionType.TRANSFER) {
            return emptyList()
        }
        val last = transactionRepository.findAllByRecurringRuleId(rule.id).maxOfOrNull {
            if (it.settled) it.metadata.paidForDateTime ?: it.time else it.time
        } ?: timeProvider.utcNow()
        val skipped = transactionRepository.findSkippedDueDates(rule.id).mapTo(mutableSetOf()) {
            with(timeConverter) { it.toLocalDate() }
        }
        return generateSequence(0) { it + 1 }
            .map(occurrence)
            .dropWhile { !it.isAfter(last) }
            .takeWhile { !it.isAfter(until) }
            .filter { with(timeConverter) { it.toLocalDate() } !in skipped }
            .map { planned(rule, value, it) }
            .toList()
    }

    private fun valueOf(rule: PlannedPaymentRule, currency: String): PositiveValue? {
        val amount = PositiveDouble.from(rule.amount).getOrNull()
        val asset = AssetCode.from(currency).getOrNull()
        return if (amount != null && asset != null) PositiveValue(amount, asset) else null
    }

    private fun planned(rule: PlannedPaymentRule, value: PositiveValue, due: Instant): Transaction {
        // The same after a reload
        val id = TransactionId(UUID.nameUUIDFromBytes("${rule.id}/$due".toByteArray()))
        val title = rule.title?.let { NotBlankTrimmedString.from(it).getOrNull() }
        val category = rule.categoryId?.let(::CategoryId)
        val metadata = TransactionMetadata(
            recurringRuleId = rule.id,
            paidForDateTime = null,
            loanId = null,
            loanRecordId = null
        )
        return if (rule.type == TransactionType.INCOME) {
            Income(
                id = id,
                title = title,
                description = null,
                category = category,
                time = due,
                settled = false,
                metadata = metadata,
                tags = emptyList(),
                value = value,
                account = AccountId(rule.accountId)
            )
        } else {
            Expense(
                id = id,
                title = title,
                description = null,
                category = category,
                time = due,
                settled = false,
                metadata = metadata,
                tags = emptyList(),
                value = value,
                account = AccountId(rule.accountId)
            )
        }
    }

    private fun Transaction.toRow(
        categories: Map<CategoryId, Category>,
        account: Account?,
        rule: PlannedPaymentRule?,
    ): BillUi {
        val every = rule?.let { kitInterval(it.intervalN, it.intervalType, it.oneTime) }
        return toBill(every, emptyMap(), categories, timeProvider.getZoneId())
            .copy(account = account?.name)
    }

    /** [row] is the one of this payment or of another one of its schedule. */
    private fun Transaction.toDuePayment(
        categories: Map<CategoryId, Category>,
        row: BillUi,
    ): DuePayment {
        val value = getFromValue()
        val dueDate = with(timeConverter) { time.toLocalDate() }
        return DuePayment(
            id = id.value,
            type = if (this is Income) TransactionType.INCOME else TransactionType.EXPENSE,
            title = title?.value,
            category = category?.let(categories::get),
            dueDate = dueDate,
            amount = value.amount.value,
            currency = value.asset.code,
            bill = row.copy(
                id = id.value,
                due = dueDate,
                amount = value.amount.value,
                currency = value.asset.code,
            ),
        )
    }
}
