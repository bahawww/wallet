package com.ivy.exchangerates

import io.kotest.matchers.shouldBe
import java.util.Locale
import org.junit.Test

class RatesMathTest {
    private val indonesian = Locale.forLanguageTag("id-ID")

    private fun result(value: Double): String = numberText(resultNumber(value), indonesian)

    private fun price(value: Double, isOwn: Boolean = false): String =
        numberText(priceNumber(value, isOwn), indonesian)

    @Test
    fun `a result has two decimals, a small one three digits`() {
        result(1_670_000.0) shouldBe "1.670.000"
        result(59.880239) shouldBe "59,88"
        result(0.05988023) shouldBe "0,0599"
        result(0.0) shouldBe "0"
    }

    @Test
    fun `an automatic price has four digits, six from 1000 on`() {
        price(16_700.0) shouldBe "16.700"
        price(107.0) shouldBe "107"
        price(19_500.0 / 16_700) shouldBe "1,168"
        price(1 / 16_700.0) shouldBe "0,00005988"
    }

    @Test
    fun `an own price keeps its digits`() {
        price(108.25, isOwn = true) shouldBe "108,25"
        price(1 / (1 / 108.25), isOwn = true) shouldBe "108,25"
    }

    @Test
    fun `swapping twice brings the amount back`() {
        val there = swappedAmount(converted(100.0, 16_700.0, toBase = true))
        val back = swappedAmount(converted(there, 16_700.0, toBase = false))

        there shouldBe 1_670_000.0
        back shouldBe 100.0
    }

    @Test
    fun `without a rate the result is zero`() {
        converted(100.0, null, toBase = true) shouldBe 0.0
    }
}
