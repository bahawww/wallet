package com.ivy.legacy.ui.kit

import com.ivy.base.model.TransactionType
import com.ivy.data.model.IntervalType
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.ui.R
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.KitUnit
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.TxUi
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

class KitMappersTest {
    // A month needs the resources of the app for its name, so only the way in is tested
    @Test
    fun `a saved month is the month on the screen`() {
        val saved = TimePeriod(month = Month(12, "Desember"), year = 2026)

        saved.toKit(startDay = 1) shouldBe KitPeriod.Month(YearMonth.of(2026, 12))
    }

    @Test
    fun `a period comes back as it was`() {
        val periods = listOf(
            KitPeriod.Last(3, KitUnit.Week),
            KitPeriod.Range(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 18)),
            KitPeriod.Range(LocalDate.of(2026, 12, 5), null),
            KitPeriod.All,
        )

        periods.forEach { it.toTimePeriod(startDay = 25).toKit(startDay = 25) shouldBe it }
    }

    @Test
    fun `once or without a rule has no interval`() {
        kitInterval(2, IntervalType.WEEK, oneTime = false) shouldBe KitInterval(2, KitUnit.Week)
        kitInterval(1, IntervalType.MONTH, oneTime = true) shouldBe null
        kitInterval(null, null, oneTime = false) shouldBe null
        KitInterval(1, KitUnit.Year).type() shouldBe IntervalType.YEAR
    }

    @Test
    fun `days are newest first, a total only for more than one amount`() {
        val rows = listOf(row(22, 5.0), row(24, 10.0), row(24, 7.0), row(23, 3.0), row(23, -3.0))

        val days = rows.toDays { -it.amount }

        days.map { it.date.dayOfMonth } shouldBe listOf(24, 23, 22)
        days.map { it.total } shouldBe listOf(-17.0, null, null)
        days.first().rows.map { it.amount } shouldBe listOf(10.0, 7.0)
    }

    @Test
    fun `kopi gets the cup only with an icon`() {
        categoryTile("kit_cat_makan", "Kopi susu") shouldBe TileUi.Icon(R.drawable.kit_cat_kopi)
        categoryTile(null, "Kopi susu") shouldBe TileUi.Icon(R.drawable.kit_cat_question)
    }

    private fun row(day: Int, amount: Double) = TxUi(
        id = UUID.randomUUID(),
        type = TransactionType.EXPENSE,
        title = null,
        category = null,
        tile = TileUi.Icon(R.drawable.kit_cat_question),
        date = LocalDate.of(2026, 12, day),
        amount = amount,
        currency = "IDR",
        accountId = null,
        account = null,
    )
}
