package com.ivy.piechart

import io.kotest.matchers.collections.shouldBeUnique
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test

class CategoryChartTest {

    @Test
    fun `a category gets the tone that is closest to its own color`() {
        val amounts = listOf(
            categoryAmount("Food", 50.0, color = 0xFFE67B45),
            categoryAmount("Groceries", 40.0, color = 0xFFAAF2E0),
            categoryAmount("Bills", 30.0, color = 0xFF352680),
            categoryAmount("Transport", 20.0, color = 0xFF457BE6),
            categoryAmount("Fun", 10.0, color = 0xFFFF4CA6),
        )

        chart(amounts).rows.map { it.tone } shouldContainExactly listOf(
            ChartTone.Orange,
            ChartTone.Green,
            ChartTone.Purple,
            ChartTone.Blue,
            ChartTone.Pink
        )
    }

    @Test
    fun `categories of the same color get different tones that do not depend on the amounts`() {
        val names = List(ChartTone.Colored.size) { "Category $it" }
        fun tones(names: List<String>) = chart(
            names.mapIndexed { index, name ->
                categoryAmount(
                    name = name,
                    amount = 100.0 - index,
                    color = 0xFF6B4DFF,
                    orderNum = name.last().digitToInt().toDouble()
                )
            }
        ).rows.associate { it.key to it.tone }

        val tones = tones(names)

        tones.values.toList().shouldBeUnique()
        tones.values.first() shouldBe ChartTone.Purple
        tones(names.reversed()) shouldBe tones
    }

    @Test
    fun `what has no category takes a tone that no category wants`() {
        val rows = chart(
            listOf(
                categoryAmount(null, 50.0),
                categoryAmount("Food", 40.0, color = 0xFFE67B45),
                categoryAmount("Gray", 30.0, color = 0xFF808080),
            )
        ).rows

        rows.map { it.tone } shouldContainExactly
            listOf(ChartTone.Purple, ChartTone.Orange, ChartTone.Green)
    }

    @Test
    fun `small categories share the last part of the strip`() {
        val chart = chart(List(12) { categoryAmount("Category $it", 120.0 - it) })

        chart.rows.size shouldBe 12
        chart.parts.size shouldBe 8
        chart.parts.sumOf { it.share } shouldBe (1.0 plusOrMinus 1e-9)
        val small = chart.parts.last()
        small.amount shouldBe (0 until 5).sumOf { 109.0 + it }
        small.tone shouldBe ChartTone.Neutral
        chart.rows.filter { it.overlaps(small) } shouldContainExactly chart.rows.takeLast(5)
        chart.parts.filter { it.overlaps(chart.rows.last()) } shouldContainExactly listOf(small)
    }

    @Test
    fun `one small category keeps its own part`() {
        val chart = chart(List(8) { categoryAmount("Category $it", 80.0 - it) })

        chart.parts shouldBe chart.rows
    }

    @Test
    fun `a month without categories has an empty chart`() {
        chart(emptyList()) shouldBe
            CategoryChart(0.0, emptyList<ChartShare>().toImmutableList(), emptyList<ChartShare>().toImmutableList())
    }

    private fun chart(amounts: List<CategoryAmount>): CategoryChart =
        CategoryTotals(total = amounts.sumOf { it.amount }, categories = amounts.toImmutableList()).toChart()
}
