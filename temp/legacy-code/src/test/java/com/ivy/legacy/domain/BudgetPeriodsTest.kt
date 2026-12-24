package com.ivy.legacy.domain

import com.ivy.base.legacy.appContext
import com.ivy.base.time.TimeProvider
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.model.IntervalType
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.domain.action.budget.BudgetCalendar
import com.ivy.legacy.domain.action.budget.BudgetPeriod
import com.ivy.legacy.domain.action.budget.currentPeriod
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import org.junit.Test
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

class BudgetPeriodsTest {
    private val calendar = BudgetCalendar(startDayOfMonth = 1, DayOfWeek.MONDAY)

    private fun day(date: String) = LocalDate.parse(date)

    private fun budget(
        since: String?,
        base: Double = 0.0,
        period: IntervalType = IntervalType.MONTH,
        amount: Double = 100.0,
    ) = Budget(
        name = "Food",
        amount = amount,
        categoryIdsSerialized = null,
        accountIdsSerialized = null,
        orderId = 0.0,
        period = period,
        rolloverSince = since?.let { day(it).toEpochDay() },
        rolloverBase = base,
    )

    private fun Budget.on(
        today: String,
        vararg expenses: Pair<String, String>,
        calendar: BudgetCalendar = this@BudgetPeriodsTest.calendar,
    ): BudgetPeriod = currentPeriod(day(today), calendar) { from, until ->
        expenses.filter { day(it.first) >= from && day(it.first) < until }
            .sumOf { BigDecimal(it.second) }
    }

    @Test
    fun `a week starts on the first day of the week of the locale, also across a year`() {
        val sunday = BudgetCalendar(startDayOfMonth = 1, DayOfWeek.SUNDAY)
        val week = IntervalType.WEEK

        // Friday
        calendar.start(day("2027-01-01"), week) shouldBe day("2026-12-28")
        calendar.next(day("2027-01-01"), week) shouldBe day("2027-01-04")
        sunday.start(day("2027-01-01"), week) shouldBe day("2026-12-27")
        sunday.next(day("2027-01-01"), week) shouldBe day("2027-01-03")
        // The first day is in its own week
        calendar.start(day("2026-12-28"), week) shouldBe day("2026-12-28")
        sunday.start(day("2026-12-27"), week) shouldBe day("2026-12-27")
    }

    @Test
    fun `a month that is too short starts on its last day`() {
        val last = BudgetCalendar(startDayOfMonth = 31, DayOfWeek.MONDAY)
        val month = IntervalType.MONTH

        last.start(day("2027-02-27"), month) shouldBe day("2027-01-31")
        last.next(day("2027-02-27"), month) shouldBe day("2027-02-28")
        last.start(day("2027-03-30"), month) shouldBe day("2027-02-28")
        last.next(day("2027-03-30"), month) shouldBe day("2027-03-31")
    }

    @Test
    fun `a month is the one of the rest of the app`() {
        // The name of a month comes from the resources
        appContext = mockk(relaxed = true)
        val timeProvider = mockk<TimeProvider>()
        val today = LocalDate.now()
        (1..31).forEach { startDay ->
            val app = TimePeriod.currentMonth(startDay)
                .toRange(startDay, TestTimeConverter(), timeProvider)
            val calendar = BudgetCalendar(startDay, DayOfWeek.MONDAY)

            calendar.start(today, IntervalType.MONTH) shouldBe
                app.from().atZone(ZoneOffset.UTC).toLocalDate()
            calendar.next(today, IntervalType.MONTH).minusDays(1) shouldBe
                app.to().atZone(ZoneOffset.UTC).toLocalDate()
        }
    }

    @Test
    fun `without rollover nothing is carried`() {
        budget(since = null).on("2027-03-10", "2027-02-10" to "10") shouldBe
            BudgetPeriod(day("2027-03-01"), day("2027-04-01"), limit = 100.0, carried = 0.0)
    }

    @Test
    fun `the first period carries only the base`() {
        val period = budget(since = "2027-01-01", base = 20.0)
            .on("2027-01-31", "2027-01-10" to "50", "2026-12-31" to "5")

        period.carried shouldBe 20.0
        period.limit shouldBe 120.0
    }

    @Test
    fun `the rest adds up over the periods and an overspent one starts again at zero`() {
        val budget = budget(since = "2027-01-01")
        val expenses = arrayOf(
            "2027-01-01" to "10.1",
            "2027-01-31" to "20.2",
            "2027-02-28" to "150",
            "2027-03-01" to "120",
            "2027-04-10" to "99.9",
        )

        budget.on("2027-02-01", *expenses).carried shouldBe 69.7
        budget.on("2027-03-01", *expenses).carried shouldBe 19.7
        // 119.7 - 120
        budget.on("2027-04-01", *expenses).carried shouldBe 0.0
        budget.on("2027-05-01", *expenses).carried shouldBe 0.1
        budget.on("2027-05-01", *expenses).limit shouldBe 100.1
    }

    @Test
    fun `weeks carry over the end of a year`() {
        val period = budget(since = "2026-12-21", period = IntervalType.WEEK)
            .on("2027-01-05", "2026-12-27" to "30", "2026-12-28" to "40", "2027-01-03" to "50")

        period shouldBe BudgetPeriod(day("2027-01-04"), day("2027-01-11"), limit = 180.0, carried = 80.0)
    }

    @Test
    fun `a clock before the first period carries nothing`() {
        budget(since = "2027-02-01", base = 50.0).on("2027-01-31") shouldBe
            BudgetPeriod(day("2027-01-01"), day("2027-02-01"), limit = 100.0, carried = 0.0)
    }

    @Test
    fun `a new start of the month cuts the first period and keeps the rest of it`() {
        // March 1 to 14 is half of the 28 days from February 15 to March 14
        val from15 = BudgetCalendar(startDayOfMonth = 15, DayOfWeek.MONDAY)
        val period = budget(since = "2027-03-01", base = 40.0)
            .on("2027-03-20", "2027-02-28" to "500", "2027-03-14" to "30", "2027-03-15" to "7", calendar = from15)

        period shouldBe BudgetPeriod(day("2027-03-15"), day("2027-04-15"), limit = 160.0, carried = 60.0)
    }

    @Test
    fun `a new start of the month can cut the current period`() {
        val from25 = BudgetCalendar(startDayOfMonth = 25, DayOfWeek.MONDAY)
        val budget = budget(since = "2027-03-01", base = 40.0, amount = 280.0)

        // 24 of the 28 days from February 25 to March 24
        val cut = budget.on("2027-03-20", "2027-02-26" to "500", "2027-03-02" to "30", calendar = from25)
        cut shouldBe BudgetPeriod(day("2027-03-01"), day("2027-03-25"), limit = 280.0, carried = 40.0)

        // What was left is what the next one gets
        val next = budget.on("2027-03-25", "2027-02-26" to "500", "2027-03-02" to "30", calendar = from25)
        next shouldBe BudgetPeriod(day("2027-03-25"), day("2027-04-25"), limit = 530.0, carried = 250.0)
    }

    @Test
    fun `changing the start of the month does not multiply the rest`() {
        val budget = budget(since = "2027-01-01")
        (1..31).forEach { startDay ->
            val other = BudgetCalendar(startDay, DayOfWeek.MONDAY)
            val period = budget.on("2028-01-01", calendar = other)

            // Unspent, so the limit is one amount per month since the start
            val months = ChronoUnit.DAYS.between(day("2027-01-01"), period.end) / 30.4
            period.limit shouldBe (months * 100 plusOrMinus 20.0)
        }
    }

    @Test
    fun `another first day of the week cuts the first week`() {
        val sunday = BudgetCalendar(startDayOfMonth = 1, DayOfWeek.SUNDAY)
        val period = budget(since = "2027-01-04", period = IntervalType.WEEK, amount = 70.0)
            .on("2027-01-10", "2027-01-03" to "500", "2027-01-09" to "15", calendar = sunday)

        // Monday to Saturday: 60 of 70
        period shouldBe BudgetPeriod(day("2027-01-10"), day("2027-01-17"), limit = 115.0, carried = 45.0)
    }
}
