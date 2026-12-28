@file:Suppress("MagicNumber")

package com.ivy.piechart

import com.ivy.base.model.TransactionType
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.PeriodRules
import com.ivy.ui.kit.benda.coinCount
import com.ivy.ui.kit.benda.coinUnit
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.YearMonth

/** "Beres kalau" of layar/insight-kategori and layar/kategori-akun, with the data of the mockup. */
class CategoriesNumbersTest {

    @Test
    fun `December, its coins and what changed since November`() {
        val data = data()

        data.chart.total shouldBe 4_260_000.0
        coins(data) shouldBe listOf(26, 19, 17, 12, 11)
        data.lines.map { it.change } shouldBe listOf(324_000.0, -214_000.0, -40_000.0, 96_000.0, 249_000.0)
        data.income.single().change shouldBe 4_000_000.0
    }

    @Test
    fun `two categories of one account`() {
        val filter = InsightFilter(
            categories = setOf("makan", "transport").map(KitFixtureDomain::categoryId).toSet(),
            accounts = setOf(KitFixtureDomain.accountId("gopay")),
        )
        val data = data(CategoriesFixture.state(filter = filter))

        data.chart.total shouldBe 435_000.0
        coins(data) shouldBe listOf(16, 6)
        data.lines.map { it.change } shouldBe listOf(267_000.0, 49_000.0)
    }

    @Test
    fun `February, the last seven days and a month that starts on the 25th`() {
        val february = data(
            CategoriesFixture.state(period = CategoriesFixture.month(YearMonth.of(2026, 2)))
        )
        february.chart.total shouldBe 5_300_000.0
        february.lines.single { it.item.category?.name?.value == "Belanja" }.change!!.rounded() shouldBe 573

        val week = data(CategoriesFixture.state(period = CategoriesFixture.days(18, 24)))
        week.chart.total shouldBe 1_057_400.0
        week.lines.mapNotNull { it.change } shouldBe emptyList()

        val month = PeriodRules(25).monthOf(KitFixture.Today)
        val from25 = data(
            CategoriesFixture.state(period = CategoriesFixture.month(month), startDay = 25)
        )
        from25.chart.total shouldBe 5_165_000.0
        from25.lines.first().change!!.rounded() shouldBe 161
    }

    @Test
    fun `nine categories are six and the others`() {
        val data = data(CategoriesFixture.state(extras = CategoriesFixture.nine()))

        data.chart.parts.size shouldBe 7
        data.chart.parts.last().amount shouldBe 410_000.0
        data.chart.parts.sumOf { it.amount } shouldBe data.chart.total
    }

    @Test
    fun `what left BCA and what came to GoPay`() {
        val out = data(CategoriesFixture.state(account = "bca"))
        out.chart.total shouldBe 5_398_500.0
        out.lines.map { it.amount } shouldBe
            listOf(2_250_000.0, 850_000.0, 778_000.0, 730_500.0, 498_000.0, 292_000.0)
        out.lines.first().change!!.rounded() shouldBe 1_300

        val gopay = data(CategoriesFixture.state(type = TransactionType.INCOME, account = "gopay"))
        gopay.chart.total shouldBe 500_000.0
        gopay.chart.parts.size shouldBe 1
    }

    private fun data(state: CategoriesPageState = CategoriesFixture.state()): CategoriesData =
        checkNotNull(state.data)

    private fun coins(data: CategoriesData): List<Int> {
        val unit = coinUnit(data.chart.parts.maxOf { it.amount })
        return data.chart.parts.map { coinCount(it.amount, unit) }
    }

    /** In thousands, as the row says it. */
    private fun Double.rounded(): Int = Math.round(this / 1_000).toInt()
}
