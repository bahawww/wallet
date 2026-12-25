package com.ivy.legacy.ui.component.edit

import androidx.compose.runtime.mutableStateOf
import io.kotest.matchers.shouldBe
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Locale

class AmountEntryTest {
    private val locale = Locale.getDefault()

    @Before
    fun setUp() = Locale.setDefault(Locale.forLanguageTag("in-ID"))

    @After
    fun tearDown() = Locale.setDefault(locale)

    @Test
    fun `digits are grouped while they are typed`() {
        val entry = entry()

        entry.type("2", "8", "000")

        entry.draft shouldBe "28.000"
        entry.value(0.0) shouldBe 28_000.0
    }

    @Test
    fun `an untouched entry keeps the amount and its decimals`() {
        val entry = entry()

        entry.draft shouldBe null
        entry.value(28_000.5) shouldBe 28_000.5
        entry.text(28_000.0, "IDR") shouldBe "28.000"
        entry.text(28_000.5, "IDR") shouldBe "28.000,50"
        entry.text(0.0, "IDR") shouldBe ""
    }

    @Test
    fun `digits go on with the amount of a copy`() {
        val entry = entry()

        entry.type("0", amount = 28_000.0)

        entry.value(28_000.0) shouldBe 280_000.0
    }

    @Test
    fun `only the first digit in a sheet starts a new number`() {
        val entry = entry(replacesAmount = true)

        entry.type("5", "1", amount = 28_000.0)

        entry.value(28_000.0) shouldBe 51.0
    }

    @Test
    fun `backspace in a sheet corrects the number that is there`() {
        val entry = entry(replacesAmount = true)

        entry.press(AmountKey.Backspace, amount = 28_000.0, currency = "IDR")
        entry.type("5", amount = 28_000.0)

        entry.value(28_000.0) shouldBe 28_005.0
    }

    @Test
    fun `a number never starts with zeros`() {
        val entry = entry()

        entry.type("0", "000")
        entry.draft shouldBe ""
        entry.type("7")

        entry.draft shouldBe "7"
    }

    @Test
    fun `decimals are limited, and zeros after the separator stay`() {
        val entry = entry()

        entry.press(AmountKey.Decimal, amount = 0.0, currency = "USD")
        entry.draft shouldBe "0,"
        entry.type("0", "5", "9", currency = "USD")
        entry.press(AmountKey.Decimal, amount = 0.0, currency = "USD")

        entry.draft shouldBe "0,05"
        entry.value(0.0) shouldBe 0.05
    }

    @Test
    fun `clear empties the number and reset brings the old one back`() {
        val entry = entry()

        entry.press(AmountKey.Clear, amount = 28_000.0, currency = "IDR")
        entry.value(28_000.0) shouldBe 0.0
        entry.reset()

        entry.value(28_000.0) shouldBe 28_000.0
    }

    @Test
    fun `a number that a double can't hold is not typed`() {
        val entry = entry()

        repeat(6) { entry.type("999") }

        entry.value(0.0) shouldBe 999_999_999_999_999.0
    }

    @Test
    fun `only currencies with coins have a decimal key`() {
        usesDecimals("USD") shouldBe true
        usesDecimals("BTC") shouldBe true
        usesDecimals("IDR") shouldBe false
        usesDecimals("JPY") shouldBe false
        // A currency of the user, and an exchange rate
        usesDecimals("POINTS") shouldBe true
        usesDecimals("") shouldBe true
    }

    private fun entry(replacesAmount: Boolean = false) =
        AmountEntry(draftState = mutableStateOf(null), replacesAmount = replacesAmount)

    private fun AmountEntry.type(
        vararg digits: String,
        amount: Double = 0.0,
        currency: String = "IDR"
    ) = digits.forEach { press(AmountKey.Digits(it), amount, currency) }
}
