package com.ivy.accounts

import com.ivy.base.model.TransactionType
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.model.Account
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.Transfer
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.datamodel.Account as LegacyAccount
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.action.transaction.CalcTrnsIncomeExpenseAct
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.runBlocking
import org.junit.Test

class DuePaymentsActTest {
    private val bank = account("Bank")
    private val savings = account("Savings")
    private val excluded = account("Excluded", includeInBalance = false)
    private val monthEnd = Instant.parse("2024-12-31T23:59:59Z")

    @Test
    fun `what is due changes the total, the first one first`() {
        val phone = expense("Phone", 115.0, "2024-12-28T09:00:00Z")
        val overdue = expense("Rent", 385.0, "2024-11-30T09:00:00Z")
        val refund = Income(
            id = TransactionId(UUID.randomUUID()),
            title = null,
            description = null,
            category = null,
            time = Instant.parse("2024-12-29T09:00:00Z"),
            settled = false,
            metadata = NoMetadata,
            tags = emptyList(),
            value = value(100.0),
            account = bank.id
        )

        val due = duePayments(phone, refund, overdue)

        due.change shouldBe -400.0
        due.payments.map { it.title } shouldBe listOf("Rent", "Phone", null)
        due.payments.map { it.type } shouldBe
            listOf(TransactionType.EXPENSE, TransactionType.EXPENSE, TransactionType.INCOME)
        due.payments.first().dueDate shouldBe LocalDate.of(2024, 11, 30)
    }

    @Test
    fun `what does not change the total is not there`() {
        val transfer = Transfer(
            id = TransactionId(UUID.randomUUID()),
            title = null,
            description = null,
            category = null,
            time = monthEnd,
            settled = false,
            metadata = NoMetadata,
            tags = emptyList(),
            fromAccount = bank.id,
            fromValue = value(10.0),
            toAccount = savings.id,
            toValue = value(10.0)
        )
        val paid = expense("Paid", 10.0, "2024-12-01T09:00:00Z").copy(settled = true)
        val ofExcluded = expense("Excluded", 10.0, "2024-12-28T09:00:00Z").copy(account = excluded.id)

        val due = duePayments(transfer, paid, ofExcluded)

        due shouldBe DuePayments(payments = emptyList<DuePayment>().toImmutableList(), change = 0.0)
    }

    private fun duePayments(vararg transactions: Transaction): DuePayments = runBlocking {
        val repository = mockk<TransactionRepository>()
        coEvery { repository.findAllDueToBetween(any(), monthEnd) } returns transactions.toList()
        val accounts = mockk<AccountsAct>()
        coEvery { accounts(Unit) } returns
            listOf(bank, savings, excluded).map { it.toLegacy() }.toImmutableList()
        DuePaymentsAct(
            transactionRepository = repository,
            categoryRepository = mockk { coEvery { findAll() } returns emptyList() },
            accountsAct = accounts,
            calcTrnsIncomeExpenseAct = CalcTrnsIncomeExpenseAct(ExchangeAct(mockk())),
            timeConverter = TestTimeConverter(),
            timeProvider = mockk { every { getZoneId() } returns ZoneOffset.UTC },
            ruleDao = mockk { coEvery { findAll() } returns emptyList() },
            generator = mockk()
        )(until = monthEnd, baseCurrency = "IDR")
    }

    private fun expense(title: String, amount: Double, due: String) = Expense(
        id = TransactionId(UUID.randomUUID()),
        title = NotBlankTrimmedString.unsafe(title),
        description = null,
        category = null,
        time = Instant.parse(due),
        settled = false,
        metadata = NoMetadata,
        tags = emptyList(),
        value = value(amount),
        account = bank.id
    )

    private fun value(amount: Double) = PositiveValue(PositiveDouble.unsafe(amount), bank.asset)

    private fun Account.toLegacy() = LegacyAccount(
        name = name.value,
        color = color.value,
        currency = asset.code,
        includeInBalance = includeInBalance,
        id = id.value
    )

    private companion object {
        val NoMetadata = TransactionMetadata(
            recurringRuleId = null,
            paidForDateTime = null,
            loanId = null,
            loanRecordId = null
        )
    }
}
