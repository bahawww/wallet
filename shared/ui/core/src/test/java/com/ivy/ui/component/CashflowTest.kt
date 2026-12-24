package com.ivy.ui.component

import io.kotest.matchers.shouldBe
import org.junit.Test

class CashflowTest {

    @Test
    fun `spent percent compares the expenses with the income`() {
        spentPercent(income = 10_000_000.0, expenses = 460_000.0) shouldBe 5
        spentPercent(income = 100.0, expenses = 0.0) shouldBe 0
        spentPercent(income = 100.0, expenses = 100.0) shouldBe 100
        spentPercent(income = 100.0, expenses = 250.0) shouldBe 250
    }

    @Test
    fun `spent percent is not 100 while some income is left`() {
        spentPercent(income = 100.0, expenses = 99.9) shouldBe 99
    }

    @Test
    fun `there is no spent percent without income`() {
        spentPercent(income = 0.0, expenses = 50.0) shouldBe null
        spentPercent(income = 0.0, expenses = 0.0) shouldBe null
    }
}
