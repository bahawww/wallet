package com.ivy.legacy.domain

import arrow.core.Some
import com.ivy.data.model.AccountId
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.Transfer
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.ExchangeRate
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import com.ivy.wallet.domain.pure.exchange.exchange
import com.ivy.wallet.domain.pure.transaction.WalletValueFunctions
import com.ivy.wallet.domain.pure.transaction.trnCurrency
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

class ExchangeTest {
    private val rates = mapOf("IDR" to 16_000.0, "EUR" to 0.8)

    private suspend fun convert(data: ExchangeData, amount: BigDecimal) = exchange(data, amount) { base, to ->
        rates[to]?.let { ExchangeRate(baseCurrency = base, currency = to, rate = it) }
    }

    @Test
    fun `a small amount in a weak currency isn't rounded to one decimal`() = runTest {
        val usd = convert(ExchangeData("USD", Some("IDR")), 5_000.0.toBigDecimal())

        usd.orNull()!!.toDouble() shouldBe (0.3125 plusOrMinus 1e-9)
    }

    @Test
    fun `exchange between two non-base currencies keeps the precision`() = runTest {
        val eur = convert(ExchangeData("USD", Some("IDR"), "EUR"), 500.0.toBigDecimal())

        eur.orNull()!!.toDouble() shouldBe (0.025 plusOrMinus 1e-9)
    }

    @Test
    fun `transfer income uses the received amount and its currency`() = runTest {
        val eurAccount = Account(name = "Cash", currency = "EUR", color = 0)
        val transfer = transfer(from = "IDR" to 160_000.0, to = "EUR" to 9.0, toAccount = eurAccount.id)

        val income = WalletValueFunctions.transferIncome(
            transfer,
            WalletValueFunctions.Argument(
                accounts = listOf(eurAccount),
                baseCurrency = "USD",
                exchange = ::convert
            )
        )

        income.toDouble() shouldBe (11.25 plusOrMinus 1e-9)
    }

    @Test
    fun `transaction currency is known without its account in the list`() {
        val transfer = transfer(from = "IDR" to 160_000.0, to = "EUR" to 9.0, toAccount = UUID.randomUUID())

        trnCurrency(transfer, accounts = emptyList(), baseCurrency = "USD") shouldBe Some("IDR")
    }

    private fun transfer(from: Pair<String, Double>, to: Pair<String, Double>, toAccount: UUID) = Transfer(
        id = TransactionId(UUID.randomUUID()),
        title = null,
        description = null,
        category = null,
        time = Instant.EPOCH,
        settled = true,
        metadata = TransactionMetadata(recurringRuleId = null, paidForDateTime = null, loanRecordId = null),
        tags = emptyList(),
        fromAccount = AccountId(UUID.randomUUID()),
        fromValue = PositiveValue(PositiveDouble.unsafe(from.second), AssetCode.unsafe(from.first)),
        toAccount = AccountId(toAccount),
        toValue = PositiveValue(PositiveDouble.unsafe(to.second), AssetCode.unsafe(to.first)),
    )
}
