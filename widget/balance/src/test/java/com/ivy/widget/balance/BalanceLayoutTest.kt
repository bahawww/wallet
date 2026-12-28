package com.ivy.widget.balance

import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.Test

class BalanceLayoutTest {
    @Test
    fun `a low widget is a strip`() {
        layout(178f, 86f).shape shouldBe BalanceShape.A
        layout(372f, 86f).shape shouldBe BalanceShape.B
    }

    @Test
    fun `the wallet of each size of the spec`() {
        wallet(layout(178f, 186f), BalanceShape.C, step = 9.7f, pocketTop = 48.8f)
        wallet(layout(372f, 186f), BalanceShape.D, step = 7.9f, pocketTop = 41.6f)
        wallet(layout(372f, 254f), BalanceShape.E, step = 9.2f, pocketTop = 46.9f)
        wallet(layout(372f, 337f), BalanceShape.E, step = 30f, pocketTop = 129.9f)
    }

    @Test
    fun `fewer cards show more of themselves`() {
        wallet(layout(372f, 254f, cards = 1), BalanceShape.E, step = 36.9f, pocketTop = 46.9f)
        wallet(layout(372f, 186f, cards = 0), BalanceShape.D, step = 0f, pocketTop = 18f)
    }

    @Test
    fun `a large font takes the month away, then the cards`() {
        wallet(layout(372f, 254f, fontScale = 1.3f), BalanceShape.E, step = 6.5f, pocketTop = 36f)
        wallet(layout(372f, 254f, fontScale = 2f), BalanceShape.D, step = 22f, pocketTop = 98.1f)
        layout(372f, 186f, fontScale = 2f).let {
            it.shape shouldBe BalanceShape.D
            it.isStrip shouldBe true
        }
    }

    @Test
    fun `an unfilled app has no month`() {
        balanceLayout(372f, 337f, 4, 1f, unfilled = true).shape shouldBe BalanceShape.D
    }

    @Test
    fun `the number shrinks to fit, but not below 14`() {
        numberSize(largest = 32f, room = 332f, widthAtOne = 6f) shouldBe 32f
        numberSize(largest = 32f, room = 120f, widthAtOne = 6f) shouldBe 20f
        numberSize(largest = 32f, room = 60f, widthAtOne = 6f) shouldBe 14f
    }

    private fun layout(width: Float, height: Float, cards: Int = 4, fontScale: Float = 1f) =
        balanceLayout(width, height, cards, fontScale, unfilled = false)

    private fun wallet(layout: BalanceLayout, shape: BalanceShape, step: Float, pocketTop: Float) {
        layout.shape shouldBe shape
        layout.isStrip shouldBe false
        layout.step shouldBe (step plusOrMinus .05f)
        layout.pocketTop shouldBe (pocketTop plusOrMinus .05f)
    }
}
