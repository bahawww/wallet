package com.ivy.piechart

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test

class CategoryChartTest {

    @Test
    fun `up to seven categories each have their own stack`() {
        val chart = chart(List(7) { categoryAmount("Category $it", 70.0 - it) })

        chart.parts.map { it.category } shouldContainExactly chart.rows
    }

    @Test
    fun `with more than seven the six largest keep theirs and the others are one`() {
        val chart = chart(List(9) { categoryAmount("Category $it", 90.0 - it) })

        chart.rows.size shouldBe 9
        chart.parts.size shouldBe 7
        chart.parts.take(6).map { it.category } shouldContainExactly chart.rows.take(6)
        val small = chart.parts.last()
        small.key shouldBe SmallCategoriesKey
        small.category shouldBe null
        small.categories shouldContainExactly chart.rows.takeLast(3)
        small.amount shouldBe 84.0 + 83.0 + 82.0
        chart.parts.sumOf { it.amount } shouldBe chart.total
    }

    @Test
    fun `the change is the amount less the one of the time before`() {
        val before = totals(categoryAmount("Food", 5.0), categoryAmount("Fun", 2.0))

        val lines = totals(categoryAmount("Food", 8.0), categoryAmount("Bills", 3.0)).lines(before)

        lines.map { it.item.category?.name?.value } shouldContainExactly listOf("Food", "Bills", "Fun")
        lines.map { it.amount } shouldContainExactly listOf(8.0, 3.0, 0.0)
        lines.map { it.change } shouldContainExactly listOf(3.0, 3.0, -2.0)
    }

    @Test
    fun `without anything before there is no change`() {
        totals(categoryAmount("Food", 8.0)).lines(before = null).single().change shouldBe null
    }

    @Test
    fun `a group without an amount stays empty also when the time before had one`() {
        CategoryTotals.Nothing.lines(totals(categoryAmount("Food", 5.0))) shouldBe emptyList()
    }

    @Test
    fun `the filter keeps its categories and the order of the user decides between equal ones`() {
        val food = categoryAmount("Food", 5.0)
        val bills = categoryAmount("Bills", 5.0)
        val leisure = categoryAmount("Fun", 9.0)
        val order = listOf(bills, food, leisure).withIndex()
            .associate { checkNotNull(it.value.category).id.value to it.index }

        val all = totals(food, bills, leisure).shownWith(emptySet(), order)
        all.categories shouldContainExactly listOf(leisure, bills, food)
        all.total shouldBe 19.0

        val some = totals(food, bills, leisure).shownWith(setOf(food.category?.id?.value), order)
        some.categories shouldContainExactly listOf(food)
        some.total shouldBe 5.0
    }

    private fun totals(vararg amounts: CategoryAmount) =
        CategoryTotals(amounts.sumOf { it.amount }, amounts.toList().toImmutableList())

    private fun chart(amounts: List<CategoryAmount>) =
        totals(*amounts.toTypedArray()).toChart()
}
