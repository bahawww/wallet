package com.ivy.ui.kit

import io.kotest.matchers.shouldBe
import org.junit.Test

class KitTransitionsTest {

    @Test
    fun `below slide offset is always zero when slideBelow is false in LTR and RTL`() {
        val widths = listOf(360, 412, 1080)
        for (width in widths) {
            belowSlideOffset(width, dir = 1, slideBelow = false) shouldBe 0
            belowSlideOffset(width, dir = -1, slideBelow = false) shouldBe 0
        }
    }

    @Test
    fun `below slide offset mirrors cleanly when slideBelow is true`() {
        belowSlideOffset(1000, dir = 1, slideBelow = true) shouldBe -240
        belowSlideOffset(1000, dir = -1, slideBelow = true) shouldBe 240
    }
}
