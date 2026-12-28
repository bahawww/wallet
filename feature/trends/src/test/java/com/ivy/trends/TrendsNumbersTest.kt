package com.ivy.trends

import com.ivy.domain.money.InsightFilter
import com.ivy.ui.kit.kitShort
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.KitUnit
import com.ivy.ui.testing.kit.KitFixtureDomain
import io.kotest.matchers.shouldBe
import java.time.YearMonth
import java.util.Locale
import org.junit.Test

/** "Beres kalau" of layar/tren and layar/bulan, over the data of the pictures. */
class TrendsNumbersTest {
    private fun month(year: Int, month: Int) = KitPeriod.Month(YearMonth.of(year, month))

    private val december = month(2026, 12)

    private fun trends(period: KitPeriod = december, startDay: Int = 1, filter: InsightFilter = InsightFilter()) =
        kitCalculator(filter = filter, startDay = startDay).trends(period)

    /** "Biasanya" at a day of the month. */
    private fun Trends.usual(day: Int): Double? = days.usual?.get(day - 1)

    private fun Trends.usualTag(): String? = days.usual?.last()?.let(::short)

    private fun Trends.highestBar(): String = short(days.perDay.points.maxOf { it.amount })

    private fun short(value: Double): String = kitShort(value, "IDR", Locale.forLanguageTag("id-ID"))

    private fun Trends.difference(): Double = months[chosen].income - months[chosen].expense

    @Test
    fun december() {
        val trends = trends()

        trends.days.averagePerDay shouldBe 177_500.0
        trends.highestBar() shouldBe "503 rb"
        trends.days.total shouldBe 4_260_000.0
        trends.months[trends.chosen].balance shouldBe 12_450_000.0
        trends.difference() shouldBe 5_740_000.0
        val window = trends.window(TrendsRange.SixMonths)
        window.averageExpense shouldBe 5_160_000.0
        window.averagedMonths shouldBe 5
    }

    @Test
    fun usually() {
        val december = trends()
        december.usual(10) shouldBe 1_914_433.0
        december.usual(15) shouldBe 2_968_933.0
        december.usualTag() shouldBe "5,18 jt"

        val september = trends(month(2026, 9))
        september.usual(10) shouldBe 1_976_733.0
        september.usualTag() shouldBe "5,09 jt"

        val march = trends(month(2026, 3))
        march.usualTag() shouldBe "5,26 jt"

        val bank = trends(filter = InsightFilter(accounts = setOf(KitFixtureDomain.accountId("bca"))))
        bank.usual(10) shouldBe 1_542_100.0
        bank.usualTag() shouldBe "3,77 jt"
    }

    @Test
    fun `months from the 25th`() {
        val trends = trends(startDay = 25)

        trends.days.averagePerDay shouldBe 172_167.0
        trends.usual(10) shouldBe 1_639_367.0
        trends.usualTag() shouldBe "5,1 jt"
        trends.difference() shouldBe 4_835_000.0
    }

    @Test
    fun `long periods`() {
        val sixMonths = trends(KitPeriod.Last(6, KitUnit.Month))
        sixMonths.days.perDay.count shouldBe 26
        sixMonths.days.averagePerDay shouldBe 169_831.0
        sixMonths.highestBar() shouldBe "263 rb"

        val all = trends(KitPeriod.All)
        all.days.averagePerDay shouldBe 171_222.0
        all.highestBar() shouldBe "220 rb"
        all.days.total shouldBe 77_050_000.0
    }

    @Test
    fun `the first two months`() {
        val october = trends(month(2025, 10))
        october.days.usual shouldBe null
        october.days.total shouldBe 5_400_000.0

        val november = trends(month(2025, 11))
        november.usualTag() shouldBe "5,31 jt"
    }

    @Test
    fun `summary of a month`() {
        val calculator = kitCalculator()

        calculator.summary(YearMonth.of(2026, 11)).run {
            month.expense shouldBe 4_750_000.0
            change shouldBe -350_000.0
            month.income shouldBe 6_000_000.0
            month.balance shouldBe 6_710_000.0
        }
        calculator.summary(YearMonth.of(2025, 10)).run {
            month.expense shouldBe 5_400_000.0
            change shouldBe null
            month.income shouldBe 5_500_000.0
            month.balance shouldBe 100_000.0
        }
        calculator.summary(YearMonth.of(2026, 12)).run {
            change shouldBe -490_000.0
            isOver shouldBe false
            month.balance shouldBe 12_450_000.0
        }
        kitCalculator(startDay = 25).summary(YearMonth.of(2026, 12)).run {
            month.expense shouldBe 5_165_000.0
            change shouldBe 14_300.0
        }
    }
}
