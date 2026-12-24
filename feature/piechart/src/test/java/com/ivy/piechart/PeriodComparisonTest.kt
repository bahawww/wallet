package com.ivy.piechart

import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import java.time.LocalDate
import org.junit.Test

class PeriodComparisonTest {

    @Test
    fun `a running month is compared with the same days`() {
        range(month = 12, year = 2025, today = "2025-12-24").run {
            dates() shouldBe ("2025-11-01" to "2025-11-24")
            sameDays() shouldBe true
        }
    }

    @Test
    fun `a finished month is compared with the whole month before`() {
        range(month = 11, year = 2025, today = "2025-12-24").run {
            dates() shouldBe ("2025-10-01" to "2025-10-31")
            sameDays() shouldBe false
        }
    }

    @Test
    fun `the last day of a long month ends with the short month before`() {
        range(month = 3, year = 2025, today = "2025-03-31").dates() shouldBe
            ("2025-02-01" to "2025-02-28")
        range(month = 5, year = 2025, today = "2025-05-31").dates() shouldBe
            ("2025-04-01" to "2025-04-30")
    }

    @Test
    fun `January is compared with December of the year before`() {
        range(month = 1, year = 2026, today = "2026-01-05").run {
            dates() shouldBe ("2025-12-01" to "2025-12-05")
            this?.monthValue shouldBe 12
        }
    }

    @Test
    fun `a month that starts on day 25`() {
        range(month = 12, year = 2025, today = "2026-01-03", startDay = 25).dates() shouldBe
            ("2025-11-25" to "2025-12-03")
        range(month = 11, year = 2025, today = "2026-01-03", startDay = 25).dates() shouldBe
            ("2025-10-25" to "2025-11-24")
    }

    @Test
    fun `no comparison for a month that has not started or a period that is not a month`() {
        range(month = 12, year = 2025, today = "2025-11-30") shouldBe null
        comparisonRange(
            period = TimePeriod(fromToRange = FromToTimeRange(null, null)),
            startDayOfMonth = 1,
            today = LocalDate.parse("2025-12-24"),
            timeConverter = UtcTimeConverter,
            timeProvider = mockk(),
        ) shouldBe null
    }

    @Test
    fun `changes of an amount`() {
        amountChange(123.0, 100.0) shouldBe AmountChange.Up(23)
        amountChange(92.0, 100.0) shouldBe AmountChange.Down(8)
        amountChange(100.4, 100.0) shouldBe AmountChange.Same
        amountChange(99.6, 100.0) shouldBe AmountChange.Same
        amountChange(100.5, 100.0) shouldBe AmountChange.Up(1)
        amountChange(5.0, 0.0) shouldBe AmountChange.New
        amountChange(0.0, 0.0) shouldBe AmountChange.Same
        amountChange(0.0, 5.0) shouldBe AmountChange.Down(100)
        AmountChange.Up(999).moreThanTenfold shouldBe false
        (amountChange(1100.0, 100.0) as AmountChange.Up).moreThanTenfold shouldBe true
    }

    private fun range(
        month: Int,
        year: Int,
        today: String,
        startDay: Int = 1
    ) = comparisonRange(
        period = TimePeriod(month = Month(month, ""), year = year),
        startDayOfMonth = startDay,
        today = LocalDate.parse(today),
        timeConverter = UtcTimeConverter,
        timeProvider = mockk(),
    )

    private fun ComparisonRange?.sameDays() = this?.sameDays

    private fun ComparisonRange?.dates() = with(UtcTimeConverter) {
        this@dates?.range?.let {
            it.from().toLocalDate().toString() to it.to().toLocalDate().toString()
        }
    }
}
