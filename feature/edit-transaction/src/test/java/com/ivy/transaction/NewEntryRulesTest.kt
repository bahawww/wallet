package com.ivy.transaction

import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import io.kotest.matchers.shouldBe
import java.util.UUID
import org.junit.Test

class NewEntryRulesTest {
    private val food = CategoryId(UUID.randomUUID())
    private val cash = AccountId(UUID.randomUUID())
    private val bank = AccountId(UUID.randomUUID())

    /** Newest first. */
    private val history = listOf(
        NameUse("Gojek", category = null, account = bank),
        NameUse("Kopi Kenangan", category = food, account = bank),
        NameUse("Warung Bu Sri", category = food, account = cash),
        NameUse("warung bu sri", category = food, account = cash),
        NameUse("Ayam Geprek Warung", category = null, account = cash),
    )

    @Test
    fun `names of the category and the account come first`() {
        suggestNames(history, typed = "", category = food.value, account = cash.value) shouldBe
            listOf("Warung Bu Sri", "Kopi Kenangan", "Ayam Geprek Warung", "Gojek")
    }

    @Test
    fun `a name that starts with what is typed comes before one that only has it`() {
        suggestNames(history, typed = "war", category = null, account = cash.value) shouldBe
            listOf("Warung Bu Sri", "Ayam Geprek Warung")
    }

    @Test
    fun `no more than ten names`() {
        val many = (1..12).map { NameUse("Name $it", category = null, account = cash) }

        suggestNames(many, typed = "", category = null, account = null).size shouldBe 10
    }

    @Test
    fun `what arrives is rounded to the decimals of its currency`() {
        convertedTo(1_670_000.0, rate = 1.0 / 16_700, currency = "USD") shouldBe 100.0
        convertedTo(1_670_000.0, rate = 1.0 / 16_000, currency = "USD") shouldBe 104.38
        convertedTo(12.5, rate = 16_700.4, currency = "IDR") shouldBe 208_755.0
    }

    @Test
    fun `a rate is written for one of the other currency`() {
        quoteOf("IDR", "USD", base = "IDR", rate = 1.0 / 16_700) shouldBe
            RateQuote(of = "USD", to = "IDR", value = 16_700.0)
        quoteOf("USD", "IDR", base = "IDR", rate = 16_700.0) shouldBe
            RateQuote(of = "USD", to = "IDR", value = 16_700.0)
        quoteOf("USD", "EUR", base = "IDR", rate = .92) shouldBe
            RateQuote(of = "USD", to = "EUR", value = .92)
        quoteOf("IDR", "USD", base = "IDR", rate = 0.0).value shouldBe null
        rateOfQuote(16_000.0, from = "IDR", base = "IDR") shouldBe 1.0 / 16_000
        rateOfQuote(16_000.0, from = "USD", base = "IDR") shouldBe 16_000.0
    }

    @Test
    fun `what is left is told only when this entry takes the account below zero`() {
        leftAfter(balance = 1_284_500.0, amount = 9_900_000.0, fee = 0.0) shouldBe -8_615_500.0
        leftAfter(balance = 10.0, amount = 10.0, fee = 2.5) shouldBe -2.5
        leftAfter(balance = 10.0, amount = 10.0, fee = 0.0) shouldBe null
        leftAfter(balance = -5.0, amount = 10.0, fee = 0.0) shouldBe null
        leftAfter(balance = null, amount = 10.0, fee = 0.0) shouldBe null
    }
}
