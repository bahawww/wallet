package com.ivy.legacy.utils

import com.ivy.wallet.ui.theme.modal.edit.calculate
import com.ivy.wallet.ui.theme.modal.edit.confirmedAmount
import com.ivy.wallet.ui.theme.modal.edit.formatExpression
import com.ivy.wallet.ui.theme.modal.edit.formatNumber
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Test

class AmountFormattingTest {
    private val original = Locale.getDefault()

    @Before
    fun setup() {
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        Locale.setDefault(original)
        hideZeroDecimalsOfIdr = false
    }

    @Test
    fun `typing keeps amounts above the 32-bit integer limit`() {
        formatInputAmount(currency = "IDR", amount = "300,000,000", newSymbol = "0") shouldBe "3,000,000,000"
    }

    @Test
    fun `balance integer part keeps amounts above the 32-bit integer limit`() {
        integerPartFormatted(3_000_000_000.5) shouldBe "3,000,000,000"
    }

    @Test
    fun `short amounts use b from one billion`() {
        shortenAmount(999_000_000.0, "USD") shouldBe "999m"
        shortenAmount(2_500_000_000_000.0, "USD") shouldBe "2.50t"
        shortenAmount(2_999_550_000.0, "USD") shouldBe "3b"
        shortenAmount(-3_500_000_000.0, "USD") shouldBe "-3.50b"
    }

    @Test
    fun `short amounts use the Indonesian units`() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))

        shortenAmount(462_000.0, "USD") shouldBe "462 rb"
        shortenAmount(1_500_000.0, "USD") shouldBe "1,50 jt"
        shortenAmount(3_000_000_000.0, "USD") shouldBe "3 M"
    }

    @Test
    fun `rupiah has its own units in every language`() {
        shortenAmount(460_000.0, "IDR") shouldBe "460 rb"
        shortenAmount(10_000_000.0, "IDR") shouldBe "10 jt"
        shortenAmount(3_000_000_000.0, "IDR") shouldBe "3 M"
        shortenAmount(2_000_000_000_000.0, "IDR") shouldBe "2 T"
        shortenAmount(10_000_000.0, "USD") shouldBe "10m"
    }

    @Test
    fun `a short amount that rounds up takes the next unit`() {
        shortenAmount(999_994.0, "IDR") shouldBe "999.99 rb"
        shortenAmount(999_995.0, "IDR") shouldBe "1 jt"
        shortenAmount(-999_999_999.0, "IDR") shouldBe "-1 M"
        shortenAmount(999_999_999_999.0, "USD") shouldBe "1t"
        shortenAmount(999.0, "USD") shouldBe "999"
    }

    @Test
    fun `only a sheet that allows it confirms an empty amount`() {
        confirmedAmount("", isEmptyZero = true) shouldBe 0.0
        confirmedAmount("", isEmptyZero = false) shouldBe null
        confirmedAmount("2,500", isEmptyZero = true) shouldBe 2_500.0
        confirmedAmount("-", isEmptyZero = true) shouldBe null
    }

    @Test
    fun `small exchange rates keep their digits`() {
        0.0000542512.formatRate() shouldBe "0.0000542512"
        18432.5.formatRate() shouldBe "18,432.50"
        0.0000542512.formatRate().amountToDouble() shouldBe 0.0000542512
    }

    @Test
    fun `amounts can be typed in a locale with its own digits`() {
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))

        val typed = "1250".fold("") { amount, digit ->
            formatInputAmount(currency = "EGP", amount = amount, newSymbol = digit.toString())!!
        }

        typed.amountToDouble() shouldBe 1250.0
    }

    @Test
    fun `a negative amount can be read back in a locale with its own minus`() {
        listOf("sv-SE", "he-IL").forEach {
            Locale.setDefault(Locale.forLanguageTag(it))

            (-1250.5).format("SEK").amountToDouble() shouldBe -1250.5
        }
    }

    @Test
    fun `a locale without a country has a default currency`() {
        Locale.setDefault(Locale.forLanguageTag("es-419"))

        getDefaultFIATCurrency().currencyCode shouldBe "USD"
    }

    @Test
    fun `short amounts below one thousand have at most two decimals`() {
        shortenAmount(312.508123, "USD") shouldBe "312.51"
        shortenAmount(500.0, "USD") shouldBe "500"
    }

    @Test
    fun `a number between minus one and zero keeps its sign`() {
        formatInputAmount(currency = "USD", amount = "-0.5", newSymbol = "5") shouldBe "-0.55"
    }

    @Test
    fun `backspace on a long exchange rate removes one digit`() {
        formatNumber("0.0000542512") shouldBe "0.0000542512"
        formatNumber("1,25") shouldBe "125"
        formatNumber("-") shouldBe null
    }

    @Test
    fun `a number typed in the calculator does not change the other numbers`() {
        formatExpression("105+05", currency = "USD") shouldBe "105+5"
        formatExpression("1,000×1,0000", currency = "USD") shouldBe "1,000×10,000"
    }

    @Test
    fun `calculator gives no result for a broken or infinite expression`() {
        calculate("1,200×2−(100+50)") shouldBe 2250.0
        calculate("5÷0") shouldBe null
        calculate("5+") shouldBe null
        calculate("") shouldBe null
    }

    @Test
    fun `calculator starts from a negative amount in any locale`() {
        listOf("en-US", "ar-EG", "ar-MA", "fa-IR", "he-IL", "sv-SE", "nb-NO", "fi-FI").forEach {
            Locale.setDefault(Locale.forLanguageTag(it))
            val initial = (-1250.5).formatForInput("USD")

            withClue(it) {
                calculate(initial) shouldBe -1250.5
                calculate("$initial+1") shouldBe -1249.5
                calculate(formatExpression("$initial×2", currency = "USD")) shouldBe -2501.0
            }
        }
    }

    @Test
    fun `only the zero decimals of rupiah are hidden and only when asked`() {
        listOf("id-ID" to "10.000", "en-US" to "10,000", "ar-EG" to "١٠٬٠٠٠").forEach { (locale, short) ->
            Locale.setDefault(Locale.forLanguageTag(locale))
            val separator = localDecimalSeparator()

            withClue(locale) {
                hideZeroDecimalsOfIdr = false
                10_000.0.format("IDR") shouldBe short + separator + formatInt(0).repeat(2)

                hideZeroDecimalsOfIdr = true
                10_000.0.format("IDR") shouldBe short
                (-10_000.0).format("IDR").amountToDouble() shouldBe -10_000.0
                0.0.format("IDR") shouldBe formatInt(0)
                10_000.0.format("USD") shouldBe short + separator + formatInt(0).repeat(2)
                1_234.5.format("IDR").amountToDouble() shouldBe 1_234.5
                10_000.0.formatForInput("IDR").amountToDouble() shouldBe 10_000.0
            }
        }
    }
}
