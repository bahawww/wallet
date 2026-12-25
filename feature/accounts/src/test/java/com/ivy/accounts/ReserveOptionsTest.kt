package com.ivy.accounts

import io.kotest.matchers.shouldBe
import org.junit.Test

class ReserveOptionsTest {
    @Test
    fun `rupiah has the same choices for every balance`() {
        val choices = listOf(500_000.0, 1_000_000.0, 2_000_000.0)

        reserveOptions(total = 12_450_000.0, currency = "IDR") shouldBe choices
        reserveOptions(total = -50_000.0, currency = "IDR") shouldBe choices
    }

    @Test
    fun `the choices of other currencies are round amounts that fit the balance`() {
        reserveOptions(total = 3_400.0, currency = "USD") shouldBe listOf(100.0, 200.0, 400.0)
        reserveOptions(total = 910_000.0, currency = "JPY") shouldBe
            listOf(25_000.0, 50_000.0, 100_000.0)
    }

    @Test
    fun `there are choices without a balance`() {
        reserveOptions(total = 0.0, currency = "USD") shouldBe listOf(50.0, 100.0, 200.0)
        reserveOptions(total = 12.0, currency = "USD") shouldBe listOf(5.0, 10.0, 20.0)
        reserveOptions(total = 0.0, currency = "BTC") shouldBe listOf(0.5, 1.0, 2.0)
    }
}
