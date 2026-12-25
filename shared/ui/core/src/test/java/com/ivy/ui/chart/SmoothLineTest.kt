package com.ivy.ui.chart

import androidx.compose.ui.geometry.Offset
import io.kotest.matchers.collections.shouldBeMonotonicallyIncreasing
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.floats.shouldBeBetween
import io.kotest.matchers.shouldBe
import org.junit.Test

class SmoothLineTest {

    @Test
    fun `the line is flat where it turns`() {
        val slopes = smoothSlopes(listOf(Offset(0f, 0f), Offset(1f, 4f), Offset(2f, 1f), Offset(3f, 1f)))

        slopes shouldBe listOf(4f, 0f, 0f, 0f)
    }

    @Test
    fun `the line stays between its points`() {
        val points = listOf(0f, 0f, 90f, 92f, 92f, 10f, 11f).mapIndexed { x, y -> Offset(x.toFloat(), y) }
        val slopes = smoothSlopes(points)

        points.zipWithNext().forEachIndexed { i, (from, to) ->
            for (step in 0..20) {
                val y = bezier(from.y, from.y + slopes[i] / 3, to.y - slopes[i + 1] / 3, to.y, step / 20f)
                y.shouldBeBetween(minOf(from.y, to.y), maxOf(from.y, to.y), 0.001f)
            }
        }
    }

    @Test
    fun `two points at the same place do not break the line`() {
        smoothSlopes(listOf(Offset(0f, 5f), Offset(0f, 5f), Offset(1f, 6f))) shouldBe listOf(0f, 0f, 1f)
        smoothSlopes(listOf(Offset(0f, 5f))) shouldBe listOf(0f)
        smoothSlopes(emptyList()) shouldBe emptyList()
    }

    @Test
    fun `a softened total ends at the real total and never goes past it`() {
        val total = listOf(0.0, 0.0, 10.0, 10.0, 500.0, 500.0, 510.0, 900.0)

        val soft = softTotal(total)

        soft.last() shouldBe 900.0
        soft.shouldBeMonotonicallyIncreasing()
        soft.max() shouldBe 900.0
    }

    @Test
    fun `nothing spent stays at zero`() {
        softTotal(List(24) { 0.0 }) shouldBe List(24) { 0.0 }
        softDays(List(24) { 0.0 }) shouldBe List(24) { 0.0 }
        softTotal(emptyList()) shouldBe emptyList()
        softDays(emptyList()) shouldBe emptyList()
    }

    @Test
    fun `equal days stay equal`() {
        softDays(List(10) { 25.0 }).forEach { it shouldBe (25.0 plusOrMinus 0.0001) }
        softTotal(listOf(42.0)) shouldBe listOf(42.0)
    }

    private fun bezier(a: Float, b: Float, c: Float, d: Float, t: Float): Float {
        val u = 1 - t
        return u * u * u * a + 3 * u * u * t * b + 3 * u * t * t * c + t * t * t * d
    }
}
