package com.ivy.savingsgoals

import io.kotest.matchers.shouldBe
import org.junit.Test

class GoalColorsTest {
    private val palette = listOf(1, 2, 3)

    @Test
    fun `goals without a color take the palette in order`() {
        goalColors(listOf(null, null, null), palette) shouldBe listOf(1, 2, 3)
    }

    @Test
    fun `a stored color is kept and not given to another goal`() {
        goalColors(listOf(null, 1, null, 99), palette) shouldBe listOf(2, 1, 3, 99)
    }

    @Test
    fun `two goals can keep the same stored color`() {
        goalColors(listOf(2, 2, null), palette) shouldBe listOf(2, 2, 1)
    }

    @Test
    fun `the palette starts over when it is used up`() {
        goalColors(listOf(null, null, null, null, null), palette) shouldBe listOf(1, 2, 3, 1, 2)
        goalColors(listOf(1, 2, 3, null), palette) shouldBe listOf(1, 2, 3, 1)
    }

    @Test
    fun `no goals have no colors`() {
        goalColors(emptyList(), palette) shouldBe emptyList()
    }

    @Test
    fun `the colors to give away are all different`() {
        GoalPalette.distinct() shouldBe GoalPalette
    }
}
