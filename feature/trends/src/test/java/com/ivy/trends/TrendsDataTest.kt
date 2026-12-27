package com.ivy.trends

import com.ivy.data.model.IntervalType
import com.ivy.data.model.Transaction
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.LastNTimeRange
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Test

class TrendsDataTest {
    private val bank = UUID.randomUUID()
    private val euro = UUID.randomUUID()
    private val noRate = UUID.randomUUID()
    private val excluded = UUID.randomUUID()
    private val accounts = mapOf(bank to "USD", euro to "EUR", noRate to "XXX")
    private val time = FakeTime()
    private val december = month(12)

    private fun month(value: Int, year: Int = 2026) = TimePeriod(month = Month(value, ""), year = year)

    private fun calculator(startDay: Int, clock: FakeTime) = TrendsCalculator(
        currencyOfAccount = accounts,
        startDayOfMonth = startDay,
        timeProvider = clock,
        timeConverter = clock,
    ) { amount, currency ->
        when (currency) {
            "USD" -> amount
            "EUR" -> amount * BigDecimal(2)
            else -> BigDecimal.ZERO
        }
    }

    private suspend fun history(
        vararg transactions: Transaction,
        startDay: Int = 1,
        clock: FakeTime = time,
    ) = calculator(startDay, clock).history(transactions.toList())

    private suspend fun spending(
        vararg transactions: Transaction,
        period: TimePeriod = december,
        startDay: Int = 1,
        clock: FakeTime = time,
    ) = calculator(startDay, clock).spending(transactions.toList(), period)

    private fun History.month(month: Int, year: Int = 2026) =
        months.single { it.month == YearMonth.of(year, month) }

    @Test
    fun `a month ends right before the next one starts`() = runTest {
        val history = history(
            expense(bank, 10.0, time.at("2026-11-30T23:59:59")),
            expense(bank, 20.0, time.at("2026-12-01T00:00")),
        )

        history.month(11).expense shouldBe 10.0
        history.month(12).expense shouldBe 20.0
        history.months.last().month shouldBe YearMonth.of(2026, 12)
        history.months.size shouldBe MaxMonths
    }

    @Test
    fun `months start on the start day of the user`() = runTest {
        val history = history(
            income(bank, 10.0, time.at("2026-11-24T23:59")),
            income(bank, 20.0, time.at("2026-11-25T00:00")),
            startDay = 25,
        )

        // On 24 December the month that started on 25 November is still running
        val current = history.months.last()
        current.month shouldBe YearMonth.of(2026, 11)
        current.from shouldBe LocalDate.of(2026, 11, 25)
        current.to shouldBe LocalDate.of(2026, 12, 24)
        current.income shouldBe 20.0
        history.month(10).income shouldBe 10.0
    }

    @Test
    fun `the time zone decides the month of a transaction`() = runTest {
        val spent = expense(bank, 10.0, FakeTime(ZoneId.of("UTC")).at("2026-11-30T20:00"))

        history(spent).month(12).expense shouldBe 10.0
        history(spent, clock = FakeTime(ZoneId.of("UTC"))).month(11).expense shouldBe 10.0
    }

    @Test
    fun `transfers move the balance but are no income or expense`() = runTest {
        val history = history(
            income(bank, 100.0, time.at("2026-11-05T10:00")),
            transfer(bank, euro, 40.0, time.at("2026-12-05T10:00"), toAmount = 30.0),
            transfer(bank, excluded, 10.0, time.at("2026-12-06T10:00")),
        )

        val december = history.month(12)
        december.income shouldBe 0.0
        december.expense shouldBe 0.0
        // 100 - 40 - 10 in USD and 30 EUR at 2
        december.balance shouldBe 110.0
        history.month(11).balance shouldBe 100.0
    }

    @Test
    fun `currencies are exchanged and one without a rate counts as zero`() = runTest {
        val history = history(
            expense(bank, 10.0, time.at("2026-12-02T10:00")),
            expense(euro, 5.0, time.at("2026-12-02T10:00")),
            expense(noRate, 1000.0, time.at("2026-12-02T10:00")),
        )

        history.month(12).expense shouldBe 20.0
        history.month(12).balance shouldBe -20.0
    }

    @Test
    fun `accounts outside of the balance and unpaid payments do not count`() = runTest {
        val history = history(
            income(excluded, 100.0, time.at("2026-11-05T10:00")),
            expense(bank, 50.0, time.at("2026-12-28T10:00"), settled = false),
        )

        history.firstWithData shouldBe null
        history.months.all { it.income == 0.0 && it.expense == 0.0 && it.balance == 0.0 } shouldBe
            true
    }

    @Test
    fun `a transaction after now is in its month but not in the balance`() = runTest {
        val history = history(
            income(bank, 100.0, time.at("2026-12-01T10:00")),
            expense(bank, 30.0, time.at("2026-12-30T10:00")),
            expense(bank, 7.0, time.at("2027-01-02T10:00")),
        )

        history.month(12).expense shouldBe 30.0
        history.month(12).balance shouldBe 100.0
    }

    @Test
    fun `the balance adds up over the months, from before the oldest one too`() = runTest {
        val history = history(
            income(bank, 1000.0, time.at("2001-03-01T10:00")),
            expense(bank, 100.0, time.at("2026-10-10T10:00")),
            income(bank, 0.1, time.at("2026-12-10T10:00")),
            income(bank, 0.2, time.at("2026-12-11T10:00")),
        )

        history.firstWithData shouldBe 0
        history.months.first().balance shouldBe 1000.0
        history.month(9).balance shouldBe 1000.0
        history.month(10).balance shouldBe 900.0
        // The balance now, without the error of adding doubles
        history.months.last().balance shouldBe 900.3
    }

    @Test
    fun `the first month with a transaction is known`() = runTest {
        val history = history(expense(bank, 10.0, time.at("2026-10-10T10:00")))

        history.firstWithData shouldBe MaxMonths - 3
    }

    @Test
    fun `every day until today has what was spent on it, also when that is nothing`() = runTest {
        val spending = spending(
            expense(bank, 10.0, time.at("2026-12-01T00:00")),
            expense(euro, 5.0, time.at("2026-12-01T23:59")),
            expense(bank, 14.0, time.at("2026-12-24T08:00")),
            income(bank, 500.0, time.at("2026-12-03T08:00")),
            expense(excluded, 900.0, time.at("2026-12-03T08:00")),
            expense(bank, 900.0, time.at("2026-12-03T08:00"), settled = false),
            expense(bank, 900.0, time.at("2026-11-30T23:59")),
        )

        spending.days.size shouldBe 24
        spending.count shouldBe 31
        spending.days.map { it.amount } shouldBe listOf(20.0) + List(22) { 0.0 } + 14.0
        spending.days.last().from shouldBe LocalDate.of(2026, 12, 24)
        spending.total shouldBe 34.0
        spending.average shouldBe 34.0 / 24
        spending.averagePerDay shouldBe 34.0 / 24
        spending.highest?.from shouldBe LocalDate.of(2026, 12, 1)
    }

    @Test
    fun `what is recorded for a day to come is in the total and not in a day`() = runTest {
        val spending = spending(
            expense(bank, 24.0, time.at("2026-12-02T10:00")),
            expense(bank, 100.0, time.at("2026-12-30T10:00")),
        )

        spending.total shouldBe 124.0
        spending.days.sumOf { it.amount } shouldBe 24.0
        spending.average shouldBe 1.0
    }

    @Test
    fun `a month that is over has all of its days`() = runTest {
        val spending = spending(expense(bank, 30.0, time.at("2026-11-30T23:59")), period = month(11))

        spending.days.size shouldBe 30
        spending.count shouldBe 30
        spending.days.last().amount shouldBe 30.0
    }

    @Test
    fun `a month that is still to come has no days`() = runTest {
        val spending = spending(
            expense(bank, 30.0, time.at("2026-12-01T10:00")),
            period = month(1, year = 2027)
        )

        spending.days.size shouldBe 0
        spending.count shouldBe 31
        spending.total shouldBe 0.0
        spending.average shouldBe 0.0
        spending.averagePerDay shouldBe 0.0
        spending.highest shouldBe null
    }

    @Test
    fun `the days start on the start day of the user`() = runTest {
        val spending = spending(
            expense(bank, 7.0, time.at("2026-11-25T00:00")),
            period = month(11),
            startDay = 25
        )

        spending.from shouldBe LocalDate.of(2026, 11, 25)
        spending.to shouldBe LocalDate.of(2026, 12, 24)
        spending.days.size shouldBe 30
        spending.days.first().amount shouldBe 7.0
    }

    @Test
    fun `the days of a time zone with a clock change are whole`() = runTest {
        val clock = FakeTime(ZoneId.of("Europe/Berlin"), LocalDateTime.of(2026, 10, 31, 12, 0))
        val spending = spending(
            expense(bank, 1.0, clock.at("2026-10-24T23:59")),
            expense(bank, 2.0, clock.at("2026-10-25T00:00")),
            expense(bank, 3.0, clock.at("2026-10-26T00:00")),
            period = month(10),
            clock = clock
        )

        spending.days.subList(23, 26).map { it.amount } shouldBe listOf(1.0, 2.0, 3.0)
    }

    @Test
    fun `all of the time begins with the first expense and has a few days in a point`() = runTest {
        val spending = spending(
            expense(bank, 1.0, time.at("2016-12-24T10:00")),
            expense(bank, 2.0, time.at("2026-12-24T10:00")),
            period = TimePeriod(fromToRange = FromToTimeRange.allTime(time))
        )

        spending.from shouldBe LocalDate.of(2016, 12, 24)
        spending.to shouldBe LocalDate.of(2026, 12, 24)
        spending.days.size shouldBe spending.count
        (spending.count <= MaxPoints) shouldBe true
        spending.isPerDay shouldBe false
        spending.averagePerDay shouldBe 3.0 / 3653
        spending.total shouldBe 3.0
        spending.days.first().amount shouldBe 1.0
        spending.days.last().amount shouldBe 2.0
        spending.days.last().to shouldBe LocalDate.of(2026, 12, 24)
        spending.days.zipWithNext().all { (day, next) -> day.to.plusDays(1) == next.from } shouldBe true
    }

    @Test
    fun `all of the time without an expense is today`() = runTest {
        val spending = spending(period = TimePeriod(fromToRange = FromToTimeRange.allTime(time)))

        spending.from shouldBe LocalDate.of(2026, 12, 24)
        spending.count shouldBe 1
        spending.days.map { it.amount } shouldBe listOf(0.0)
    }

    @Test
    fun `the last days end today`() = runTest {
        val spending = spending(
            expense(bank, 5.0, time.at("2026-12-20T10:00")),
            expense(bank, 2.0, time.at("2026-12-18T00:00")),
            expense(bank, 9.0, time.at("2026-12-17T23:00")),
            period = TimePeriod(lastNRange = LastNTimeRange(7, IntervalType.DAY))
        )

        // Seven whole days, today included
        spending.from shouldBe LocalDate.of(2026, 12, 18)
        spending.to shouldBe LocalDate.of(2026, 12, 24)
        spending.days[2].amount shouldBe 5.0
        spending.averagePerDay shouldBe 1.0
    }
}
