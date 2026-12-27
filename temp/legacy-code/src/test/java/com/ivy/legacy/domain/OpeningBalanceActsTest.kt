package com.ivy.legacy.domain

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.wallet.domain.action.account.AccTrnsAct
import com.ivy.wallet.domain.action.account.CalcAccBalanceAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.action.wallet.CalcIncomeExpenseAct
import com.ivy.wallet.domain.deprecated.logic.SmartTitleSuggestionsLogic
import com.ivy.wallet.domain.pure.data.ClosedTimeRange
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class OpeningBalanceActsTest {
    private val fixture = LedgerFixture()
    private val accTrnsAct = AccTrnsAct(fixture.transactionRepository)
    private val balanceAct = CalcAccBalanceAct(accTrnsAct, fixture.timeProvider)

    private suspend fun bank(): Account =
        fixture.accountRepository.findById(AccountId(fixture.bank.id))!!

    private suspend fun prepare() {
        fixture.prepare()
        fixture.transactionDao.saveMany(
            listOf(fixture.opening(100.0), fixture.entry(30.0, title = "Food"))
        )
    }

    @Test
    fun `an opening balance counts in the balance`() = runTest {
        prepare()

        val balance = balanceAct(CalcAccBalanceAct.Input(bank())).balance

        balance.toDouble() shouldBe 70.0
    }

    @Test
    fun `an opening balance is not in the list of an account`() = runTest {
        prepare()

        val list = accTrnsAct(
            AccTrnsAct.Input(fixture.bank.id, ClosedTimeRange.allTimeIvy(fixture.timeProvider))
        )

        list.map { it.title?.value } shouldBe listOf("Food")
    }

    @Test
    fun `the balance of a day before the opening balance has it too`() = runTest {
        prepare()

        val balance = balanceAct(
            CalcAccBalanceAct.Input(bank(), ClosedTimeRange.to(fixture.local("2026-11-01T00:00")))
        ).balance

        balance.toDouble() shouldBe 100.0
    }

    @Test
    fun `today lasts until its end`() = runTest {
        prepare()
        fixture.transactionDao.saveMany(
            listOf(
                fixture.entry(5.0, time = "2026-12-23T23:59"),
                fixture.entry(7.0, time = "2026-12-24T00:00"),
            )
        )

        val balance = balanceAct(CalcAccBalanceAct.Input(bank())).balance

        balance.toDouble() shouldBe 65.0
    }

    @Test
    fun `income and expense have all accounts and no opening balance or coming entry`() = runTest {
        prepare()
        val outside = fixture.savings.copy(includeInBalance = false)
        fixture.accountDao.save(outside)
        fixture.transactionDao.saveMany(
            listOf(
                fixture.entry(4.0, account = outside),
                fixture.entry(9.0, type = TransactionType.INCOME, time = "2026-12-30T10:00"),
            )
        )
        val act = CalcIncomeExpenseAct(
            accTrnsAct = accTrnsAct,
            exchangeAct = ExchangeAct(mockk()),
            timeProvider = fixture.timeProvider,
        )

        val result = act(
            CalcIncomeExpenseAct.Input(
                baseCurrency = "USD",
                accounts = listOf(fixture.bank.toLegacyDomain(), outside.toLegacyDomain()),
                range = ClosedTimeRange(
                    from = fixture.local("2026-12-01T00:00"),
                    to = fixture.local("2026-12-31T23:59"),
                ),
            )
        )

        result.income.toDouble() shouldBe 0.0
        result.expense.toDouble() shouldBe 34.0
    }

    @Test
    fun `the title of an opening balance is not suggested`() = runTest {
        prepare()

        val suggestions = SmartTitleSuggestionsLogic(fixture.transactionDao)
            .suggest(null, null, fixture.bank.id)

        suggestions shouldBe setOf("Food")
    }
}
