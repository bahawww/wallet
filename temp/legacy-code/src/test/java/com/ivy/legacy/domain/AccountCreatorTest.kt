package com.ivy.legacy.domain

import androidx.compose.ui.graphics.Color
import com.ivy.data.model.AccountId
import com.ivy.data.model.openingId
import com.ivy.legacy.domain.deprecated.logic.AccountCreator
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AccountCreatorTest {
    private val fixture = LedgerFixture()
    private val creator = AccountCreator(
        accountLogic = mockk(),
        accountDao = fixture.accountDao,
        accountRepository = fixture.accountRepository,
        currencyRepository = fixture.currencyRepository,
        openingBalance = fixture.openingBalance,
        context = fixture.context,
    )

    private fun data(name: String) = CreateAccountData(
        name = name,
        currency = "USD",
        color = Color.Black,
        icon = null,
        balance = 500.0,
    )

    @Test
    fun `a new account starts with an opening balance behind the others`() = runTest {
        fixture.prepare()

        val id = AccountId(creator.createAccount(data("Cash")) {}!!)

        fixture.accountRepository.findById(id)!!.orderNum shouldBe 2.0
        val opening = fixture.transactionDao.findById(openingId(id).value)!!
        opening.amount shouldBe 500.0
        opening.title shouldBe "Opening balance"
        // No adjustment beside it, so the income stays zero
        fixture.transactionDao.findAll().size shouldBe 1
    }

    @Test
    fun `data without a name makes no account`() = runTest {
        fixture.prepare()

        creator.createAccount(data(" ")) {} shouldBe null

        fixture.accountRepository.findAll().size shouldBe 2
    }
}
