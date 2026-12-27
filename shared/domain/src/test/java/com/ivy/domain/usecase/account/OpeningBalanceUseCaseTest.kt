package com.ivy.domain.usecase.account

import com.ivy.base.model.TransactionType
import com.ivy.data.model.openingId
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.domain.usecase.WalletWorld
import com.ivy.domain.usecase.account
import io.kotest.matchers.bigdecimal.shouldBeEqualIgnoringScale
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.math.BigDecimal

class OpeningBalanceUseCaseTest {
    private val world = WalletWorld()
    private val bca = account("BCA", "IDR")
    private val title = NotBlankTrimmedString.unsafe("Saldo awal")

    @Test
    fun `the balance is what was set, and only the entries are in the lists`() = runTest {
        world.add(bca)

        world.openingBalance.setBalance(bca, BigDecimal(500), title)
        world.entry(bca, 100.0)

        world.balance(bca) shouldBeEqualIgnoringScale BigDecimal(400)
        world.transactions.findAll() shouldHaveSize 1
    }

    @Test
    fun `the balance is exact with entries that are there already`() = runTest {
        world.add(bca)
        world.entry(bca, 100.0)

        world.openingBalance.setBalance(bca, BigDecimal(500), title)
        world.openingBalance.setBalance(bca, BigDecimal(300), title)

        world.balance(bca) shouldBeEqualIgnoringScale BigDecimal(300)
    }

    @Test
    fun `zero removes the row`() = runTest {
        world.add(bca)
        world.openingBalance.setBalance(bca, BigDecimal(500), title)

        world.openingBalance.setBalance(bca, BigDecimal.ZERO, title)

        world.transactionDao.findAll().shouldBeEmpty()
    }

    @Test
    fun `add changes the opening balance, also below zero`() = runTest {
        world.add(bca)
        world.openingBalance.setBalance(bca, BigDecimal(500), title)

        world.openingBalance.add(bca, BigDecimal(-800), title)

        val row = world.transactionDao.findById(openingId(bca.id).value)!!
        row.type shouldBe TransactionType.EXPENSE
        row.amount shouldBe 300.0

        world.openingBalance.add(bca, BigDecimal(300), title)
        world.transactionDao.findAll().shouldBeEmpty()
    }
}
