package com.ivy.base

import io.kotest.matchers.shouldBe
import org.junit.Test

class DecimalParserTest {
    @Test
    fun `decimal comma, decimal point and grouping`() {
        "12,50".parseDecimal() shouldBe 12.5
        "-12,5".parseDecimal() shouldBe -12.5
        "1.234,56".parseDecimal() shouldBe 1234.56
        "1,234.56".parseDecimal() shouldBe 1234.56
        "1 234,56".parseDecimal() shouldBe 1234.56
        "1,234".parseDecimal() shouldBe 1234.0
        "0,125".parseDecimal() shouldBe 0.125
        "1,234,567".parseDecimal() shouldBe 1234567.0
        "1.234.567".parseDecimal() shouldBe 1234567.0
        "0.00012".parseDecimal() shouldBe 0.00012
        "abc".parseDecimal() shouldBe null
    }
}
