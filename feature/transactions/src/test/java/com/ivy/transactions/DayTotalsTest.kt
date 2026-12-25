package com.ivy.transactions

import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Test

class DayTotalsTest {
    private val account = UUID.randomUUID()
    private val other = UUID.randomUUID()
    private val today = TransactionHistoryDateDivider(LocalDate.of(2024, 12, 23), 100.0, 5.0)
    private val yesterday = today.copy(date = LocalDate.of(2024, 12, 22), income = 0.0)

    @Test
    fun `a transfer adds to the day of one account or takes from it`() = runBlocking<Unit> {
        val sent = transfer(from = account, to = other, amount = 20, toAmount = 1)
        val received = transfer(from = other, to = account, amount = 1, toAmount = 7)
        val salary = transfer(account, other, 100).copy(type = TransactionType.INCOME)

        val totals = listOf(today, sent, salary, yesterday, received)
            .withTransfersInTotals(account) { it.toDouble() }

        totals shouldBe listOf(
            today.copy(expenses = 25.0),
            sent,
            salary,
            yesterday.copy(income = 7.0),
            received
        )
    }

    @Test
    fun `the transfers of an account in another currency are converted`() = runBlocking<Unit> {
        val sent = transfer(from = account, to = other, amount = 20)

        val totals = listOf(today, sent).withTransfersInTotals(account) { it.toDouble() * 10 }

        totals.first() shouldBe today.copy(expenses = 205.0)
    }

    private fun transfer(from: UUID, to: UUID, amount: Long, toAmount: Long = amount) = Transaction(
        accountId = from,
        toAccountId = to,
        type = TransactionType.TRANSFER,
        amount = BigDecimal.valueOf(amount),
        toAmount = BigDecimal.valueOf(toAmount)
    )
}
