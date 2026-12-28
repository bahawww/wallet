package com.ivy.accounts

import com.ivy.base.model.TransactionType
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.ui.testing.kit.KitClock
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.action.transaction.CalcTrnsIncomeExpenseAct
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsGenerator
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.runBlocking
import com.ivy.legacy.datamodel.Account as LegacyAccount
import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

/** The data of the pictures `saldo-*`: the rules of KitFixture and what is not paid yet. */
internal object BalanceForecastFixture {
    val Total = KitFixture.Total.toDouble()

    fun accounts(): List<LegacyAccount> = KitFixtureDomain.legacyAccounts()

    fun rules(): List<PlannedPaymentRule> = KitFixtureDomain.rules()

    /** Paid and not paid, as the database of the pictures would have them. */
    fun transactions(): List<Transaction> {
        val unpaid = (KitFixtureDomain.unpaid(late = true) + KitFixtureDomain.unpaid(late = false))
            .map {
                unpaid(
                    name = requireNotNull(it.title),
                    accountId = it.accountId,
                    categoryId = requireNotNull(it.categoryId),
                    amount = it.amount.toDouble(),
                    due = requireNotNull(it.dueDate),
                    ruleId = it.recurringRuleId,
                    isIncome = it.type == TransactionType.INCOME,
                )
            }
        // A single payment has its row from the day it was made
        val tax = KitFixture.Bills.first { it.name == "Pajak motor" }
        return KitFixtureDomain.transactions() + unpaid + unpaid(
            name = tax.name,
            accountId = KitFixtureDomain.accountId(tax.account),
            categoryId = KitFixtureDomain.categoryId(tax.category),
            amount = tax.amount.toDouble(),
            due = tax.due.atTime(LocalTime.NOON).atZone(KitFixture.Zone).toInstant(),
            ruleId = KitFixtureDomain.billId(tax),
            isIncome = false,
        )
    }

    fun unpaid(
        name: String,
        accountId: UUID,
        categoryId: UUID,
        amount: Double,
        due: Instant,
        ruleId: UUID?,
        isIncome: Boolean,
    ): Transaction {
        val id = TransactionId(UUID.nameUUIDFromBytes("$name/$due".toByteArray()))
        val title = NotBlankTrimmedString.unsafe(name)
        val value = PositiveValue(PositiveDouble.unsafe(amount), KitFixtureDomain.accounts()[0].asset)
        val metadata = TransactionMetadata(
            recurringRuleId = ruleId,
            paidForDateTime = null,
            loanId = null,
            loanRecordId = null,
        )
        return if (isIncome) {
            Income(
                id = id, title = title, description = null, category = CategoryId(categoryId),
                time = due, settled = false, metadata = metadata, tags = emptyList(),
                value = value, account = AccountId(accountId),
            )
        } else {
            Expense(
                id = id, title = title, description = null, category = CategoryId(categoryId),
                time = due, settled = false, metadata = metadata, tags = emptyList(),
                value = value, account = AccountId(accountId),
            )
        }
    }

    fun act(
        accounts: List<LegacyAccount> = accounts(),
        rules: List<PlannedPaymentRule> = rules(),
        transactions: List<Transaction> = transactions(),
        skipped: List<Instant> = emptyList(),
    ): DuePaymentsAct {
        val repository = mockk<TransactionRepository>()
        coEvery { repository.findAllDueToBetween(any(), any()) } answers {
            val until = secondArg<Instant>()
            transactions.filter { !it.settled && !it.time.isAfter(until) }
        }
        coEvery { repository.findAllByRecurringRuleId(any()) } answers {
            val id = firstArg<UUID>()
            transactions.filter { it.metadata.recurringRuleId == id }
        }
        coEvery { repository.findSkippedDueDates(any()) } returns skipped
        val categories = mockk<CategoryRepository>()
        coEvery { categories.findAll() } returns KitFixtureDomain.categories()
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns accounts.toImmutableList()
        val ruleDao = mockk<PlannedPaymentRuleDao>()
        coEvery { ruleDao.findAll() } returns rules.map { it.toEntity() }
        return DuePaymentsAct(
            transactionRepository = repository,
            categoryRepository = categories,
            accountsAct = accountsAct,
            calcTrnsIncomeExpenseAct = CalcTrnsIncomeExpenseAct(ExchangeAct(mockk())),
            timeConverter = StandardTimeConverter(KitClock),
            timeProvider = KitClock,
            ruleDao = ruleDao,
            generator = PlannedPaymentsGenerator(
                transactionMapper = mockk(),
                transactionRepository = repository,
                timeProvider = KitClock,
                notificationService = mockk(),
                transactionDao = mockk(),
                dataObserver = mockk(),
            ),
        )
    }

    fun payments(act: DuePaymentsAct = act()): List<DuePayment> = runBlocking {
        val until = YearMonth.from(KitFixture.Today)
            .plusMonths(ForecastMonths - 1L)
            .atEndOfMonth()
            .atTime(LocalTime.MAX)
            .atZone(KitFixture.Zone)
            .toInstant()
        act(until = until, baseCurrency = "IDR").payments
    }

    fun months(total: Double = Total, payments: List<DuePayment> = payments()): ImmutableList<ForecastMonth> =
        forecast(total, payments, KitFixture.Today, "IDR") { it.amount }
}
