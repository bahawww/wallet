package com.ivy.legacy.ui.kit

import androidx.compose.runtime.mutableStateOf
import com.ivy.legacy.ui.component.edit.AmountEntry
import com.ivy.ui.kit.model.KitKey
import io.kotest.matchers.shouldBe
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Locale

class DraftEntryTest {
    private val locale = Locale.getDefault()

    @Before
    fun setUp() = Locale.setDefault(Locale.forLanguageTag("in-ID"))

    @After
    fun tearDown() = Locale.setDefault(locale)

    @Test
    fun `an untouched amount keeps its decimals`() {
        val entry = entry(28_000.5)

        entry.value shouldBe 28_000.5
        entry.text shouldBe "28.000,50"
        entry.isTouched shouldBe false
    }

    @Test
    fun `the first digit of a sheet starts a new number, also after set`() {
        val entry = entry(28_000.0, replaces = true)

        entry.type("5")
        entry.value shouldBe 5.0

        entry.set(70_000.0)
        entry.value shouldBe 70_000.0
        entry.type("9")
        entry.value shouldBe 9.0
    }

    @Test
    fun `a form goes on with the old number`() {
        val entry = entry(28.0)

        entry.press(KitKey.Digits("000"))

        entry.value shouldBe 28_000.0
    }

    @Test
    fun `no more than 15 digits`() {
        val entry = entry()

        entry.type("1234567890123456789")

        entry.text shouldBe "123.456.789.012.345"
    }

    @Test
    fun `a comma and backspace down to nothing`() {
        val entry = entry(currency = "USD")

        entry.type("12")
        entry.press(KitKey.Decimal)
        entry.text shouldBe "12,"
        entry.type("5")
        entry.value shouldBe 12.5

        entry.press(KitKey.Clear)
        entry.text shouldBe ""
        entry.value shouldBe 0.0
    }

    @Test
    fun `no more than two decimals`() {
        val entry = entry(currency = "USD")

        entry.type("1")
        entry.press(KitKey.Decimal)
        entry.type("234")

        entry.value shouldBe 1.23
    }

    @Test
    fun `the sign flips only where a minus is allowed`() {
        val without = entry(5.0)
        without.flipSign()
        without.value shouldBe 5.0

        val with = entry(5.0, allowsMinus = true)
        with.flipSign()
        with.value shouldBe -5.0
        with.text shouldBe "−5"
    }

    @Test
    fun `the calculator closes an open bracket`() {
        val entry = entry()
        entry.type("28000")

        entry.calculate(true) shouldBe true
        entry.operate('×')
        entry.operate('(')
        entry.type("3")
        entry.operate('+')
        entry.type("2")

        entry.text shouldBe "28.000 × (3 + 2"
        entry.value shouldBe 140_000.0
        entry.calculate(false) shouldBe true
        entry.text shouldBe "140.000"
    }

    @Test
    fun `a calculation without a result keeps the calculator open`() {
        val entry = entry()
        entry.calculate(true)
        entry.type("5")
        entry.operate('÷')
        entry.type("0")

        entry.value shouldBe null
        entry.calculate(false) shouldBe false
        entry.isCalculating shouldBe true
    }

    @Test
    fun `closing an unchanged calculator keeps the number`() {
        val entry = entry(28_000.5)

        entry.calculate(true)
        entry.calculate(false)

        entry.value shouldBe 28_000.5
    }

    private fun entry(
        value: Double = 0.0,
        currency: String = "IDR",
        replaces: Boolean = false,
        allowsMinus: Boolean = false,
    ) = DraftEntry(
        digits = AmountEntry(mutableStateOf(null), false),
        initial = value,
        currency = currency,
        decimals = null,
        replaces = replaces,
        allowsMinus = allowsMinus,
        setTo = mutableStateOf(null),
        minus = mutableStateOf(null),
        expression = mutableStateOf(null),
    )

    private fun DraftEntry.type(digits: String) = digits.forEach { press(KitKey.Digits(it.toString())) }

    private fun DraftEntry.operate(sign: Char) = press(KitKey.Operator(sign))
}
