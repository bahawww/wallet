package com.ivy.widget.transaction

import io.kotest.matchers.shouldBe
import org.junit.Test

class InputShapeTest {
    @Test
    fun `a narrow widget has two buttons, a tall one three`() {
        inputShape(width = 186f, height = 86f, fontScale = 1f) shouldBe InputShape.Pair
        inputShape(width = 178f, height = 186f, fontScale = 1f) shouldBe InputShape.Grid
    }

    @Test
    fun `labels need room for the font of the phone`() {
        inputShape(width = 372f, height = 96f, fontScale = 1f) shouldBe InputShape.Three
        inputShape(width = 372f, height = 97f, fontScale = 1f) shouldBe InputShape.Labeled
        inputShape(width = 372f, height = 97f, fontScale = 1.3f) shouldBe InputShape.Three
    }
}
