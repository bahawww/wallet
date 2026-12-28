package com.ivy.accounts

import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.Test

class AccountSharesTest {
    private val fixture = AccountsShotFixture

    @Test
    fun `the parts of the accounts, the largest first`() {
        val shares = shares(fixture.usual.reversed(), "IDR")

        shares.map { it.account.name } shouldBe listOf("BCA", "Dana darurat", "GoPay", "Tunai")
        shares.map { percent(it, shares) } shouldBe listOf(68, 16, 10, 6)
    }

    @Test
    fun `from five accounts with money the line has four pieces`() {
        val shares = shares(fixture.usual + fixture.ovo + fixture.card, "IDR")

        pieces(shares).size shouldBe MostPieces
        pieces(shares).sum() shouldBe (1.0 plusOrMinus 0.0001)
        // Below zero: the last one, without a part
        percent(shares.last(), shares) shouldBe null
    }

    @Test
    fun `without a rate an account stands at the end without a part`() {
        val shares = shares(listOf(fixture.dollars.copy(converted = null), fixture.tunai), "IDR")

        shares.last().value shouldBe null
        percent(shares.last(), shares) shouldBe null
        percent(shares.first(), shares) shouldBe 100
    }

    @Test
    fun `a part below one percent is shown as that`() {
        val shares = shares(listOf(fixture.bca, fixture.tunai.copy(balance = 100.0)), "IDR")

        percent(shares.last(), shares) shouldBe 0
    }

    @Test
    fun `a row of Urutkan moves as the card on the screen`() {
        val accounts = listOf(
            fixture.bca,
            fixture.darurat.copy(isInTotal = false),
            fixture.gopay,
            fixture.tunai,
        )

        // The rows are from back to front: Tunai, GoPay, BCA
        sortRows(accounts)[0].map { it.name } shouldBe listOf("Tunai", "GoPay", "BCA")
        moved(accounts, group = 0, from = 0, to = 2) shouldBe listOf(
            fixture.tunai.id,
            fixture.darurat.id,
            fixture.bca.id,
            fixture.gopay.id,
        )
    }
}
