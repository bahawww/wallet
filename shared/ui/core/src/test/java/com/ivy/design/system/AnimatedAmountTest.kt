package com.ivy.design.system

import io.kotest.matchers.shouldBe
import org.junit.Test

class AnimatedAmountTest {
    @Test
    fun `starts and ends with the exact amounts`() {
        amountBetween(from = 0.1, to = 9_999_999_999_999.99, progress = 0f) shouldBe 0.1
        amountBetween(from = 0.1, to = 9_999_999_999_999.99, progress = 1f) shouldBe
            9_999_999_999_999.99
    }

    @Test
    fun `whole amounts have no cents on the way`() {
        amountBetween(from = 0.0, to = 1_001.0, progress = 0.5f) shouldBe 501.0
    }

    @Test
    fun `cents stay cents on the way`() {
        amountBetween(from = 1.0, to = 1.25, progress = 0.5f) shouldBe 1.13
    }
}
