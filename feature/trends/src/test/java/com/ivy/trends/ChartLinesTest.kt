package com.ivy.trends

import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test

class ChartLinesTest {

    private fun history(vararg months: Triple<Double, Double, Double>, firstWithData: Int? = 0) = History(
        months = months.mapIndexed { index, (income, expense, balance) ->
            val month = YearMonth.of(2026, 12).minusMonths(months.lastIndex - index.toLong())
            MonthTrend(month, month.atDay(1), month.atEndOfMonth(), income, expense, balance)
        },
        firstWithData = firstWithData
    )

    private fun spending(vararg amounts: Double, count: Int = 31): Spending {
        val first = LocalDate.of(2026, 12, 1)
        return Spending(
            from = first,
            to = first.plusDays(count - 1L),
            today = first.plusDays(amounts.lastIndex.toLong()),
            total = amounts.sum(),
            days = amounts.mapIndexed { index, amount ->
                first.plusDays(index.toLong()).let { DaySpending(it, it, amount) }
            }.toImmutableList(),
            count = count
        )
    }

    @Test
    fun `zero is at the bottom and the largest amount at the top`() {
        val scale = HeightScale(listOf(50.0, 200.0))

        scale.heightOf(0.0) shouldBe 0f
        scale.heightOf(50.0) shouldBe 0.25f
        scale.heightOf(200.0) shouldBe 1f
    }

    @Test
    fun `an amount below zero is at the bottom`() {
        val scale = HeightScale(listOf(-50.0, 150.0))

        scale.heightOf(-50.0) shouldBe 0f
        scale.heightOf(0.0) shouldBe 0.25f
        scale.heightOf(150.0) shouldBe 1f
        HeightScale(listOf(-50.0, -10.0)).heightOf(0.0) shouldBe 1f
    }

    @Test
    fun `a chart without amounts is flat`() {
        HeightScale(listOf(0.0, 0.0)).heightOf(0.0) shouldBe 0f
        HeightScale(emptyList()).heightOf(0.0) shouldBe 0f
    }

    @Test
    fun `the days to come keep their place`() {
        val chart = spending(0.0, 10.0, 0.0).toChart()

        chart.line.map { it.x } shouldBe listOf(0f, 1 / 30f, 2 / 30f)
        chart.line.all { it.height in 0f..1f } shouldBe true
    }

    @Test
    fun `the average is never above the chart`() {
        listOf(spending(100.0, 0.0, 100.0), spending(0.0, 100.0), spending(5.0)).forEach {
            val chart = it.toChart()
            (chart.averageHeight!! <= 1f) shouldBe true
            chart.line.all { point -> point.height in 0f..1f } shouldBe true
        }
    }

    @Test
    fun `without spending there is no average and the line is at the bottom`() {
        val chart = spending(0.0, 0.0, 0.0).toChart()

        chart.averageHeight shouldBe null
        chart.line.map { it.height } shouldBe listOf(0f, 0f, 0f)
        spending().toChart().line shouldBe emptyList()
    }

    @Test
    fun `a period of one day has its point at the start`() {
        spending(5.0, count = 1).toChart().line.map { it.x } shouldBe listOf(0f)
        indexAt(0.7f, count = 1) shouldBe 0
    }

    @Test
    fun `the finger reads the closest point`() {
        indexAt(0f, count = 31) shouldBe 0
        indexAt(0.5f, count = 31) shouldBe 15
        indexAt(1f, count = 31) shouldBe 30
        // Six months between two sides of a tenth of the width
        indexAt(0f, count = 6, sides = 0.1f) shouldBe 0
        indexAt(0.17f, count = 6, sides = 0.1f) shouldBe 0
        indexAt(0.19f, count = 6, sides = 0.1f) shouldBe 1
        indexAt(1f, count = 6, sides = 0.1f) shouldBe 5
        // Before the width is known
        indexAt(0.5f, count = 6, sides = 48f) shouldBe 3
    }

    @Test
    fun `income and expenses have one scale`() {
        val months = history(*Array(6) { Triple(200.0, 100.0, it * 10.0) })
            .toChart(TrendsRange.SixMonths, hideIncome = false)

        months.income?.map { it.height } shouldBe List(6) { 1f }
        months.expenses.map { it.height } shouldBe List(6) { 0.5f }
        months.balance.last().height shouldBe 1f
        months.balance[1].x shouldBe (0.2f plusOrMinus 0.0001f)
    }

    @Test
    fun `hidden income does not change the height of the expenses`() {
        val months = history(*Array(6) { Triple(200.0, 100.0, 0.0) }).toChart(TrendsRange.SixMonths, hideIncome = true)

        months.income shouldBe null
        months.expenses.map { it.height } shouldBe List(6) { 1f }
    }

    @Test
    fun `the whole history begins with the first transaction, but is never shorter than six months`() {
        val years = Array(MaxMonths) { Triple(1.0, 1.0, 1.0) }

        history(*years, firstWithData = 0).toChart(TrendsRange.All, false).months.size shouldBe MaxMonths
        history(*years, firstWithData = MaxMonths - 20).toChart(TrendsRange.All, false).months.size shouldBe 20
        history(*years, firstWithData = MaxMonths - 1).toChart(TrendsRange.All, false).months.size shouldBe 6
        history(*years, firstWithData = null).toChart(TrendsRange.All, false).months.size shouldBe 6
        history(*years).toChart(TrendsRange.TwelveMonths, false).months.size shouldBe 12
    }

    @Test
    fun `the average is of the shown months that are over and have history`() {
        val months = Array(12) { Triple(0.0, it * 10.0, 0.0) }

        history(*months, firstWithData = 9).toChart(TrendsRange.SixMonths, false).averageExpense shouldBe 95.0
        // The first transaction is older than what is shown
        history(*months, firstWithData = 0).toChart(TrendsRange.SixMonths, false).averageExpense shouldBe 80.0
        history(*months, firstWithData = 11).toChart(TrendsRange.SixMonths, false).averageExpense shouldBe null
        history(*months, firstWithData = null).toChart(TrendsRange.SixMonths, false).averageExpense shouldBe null
    }

    @Test
    fun `a few months all have a name and more have every second one`() {
        nameStep(count = 6, distance = 66f, name = 33f) shouldBe 1
        nameStep(count = 7, distance = 55f, name = 33f) shouldBe 1
        nameStep(count = 8, distance = 47f, name = 33f) shouldBe 2
        nameStep(count = 12, distance = 30f, name = 33f) shouldBe 2
    }

    @Test
    fun `names that do not fit are left out`() {
        // Long names on a narrow screen
        nameStep(count = 6, distance = 56f, name = 70f) shouldBe 2
        nameStep(count = 24, distance = 14.4f, name = 33f) shouldBe 3
        nameStep(count = MaxMonths, distance = 2.8f, name = 33f) shouldBe 12
        nameStep(count = MaxMonths, distance = 2.3f, name = 43f) shouldBe 24
        (6..MaxMonths).map { nameStep(it, distance = 332f / (it - 1), name = 33f) } shouldNotContain 60
    }
}
