package com.ivy.trends

import com.ivy.data.model.Transaction
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

class TrendsDataTest {
    private val bank = UUID.randomUUID()
    private val euro = UUID.randomUUID()
    private val noRate = UUID.randomUUID()
    private val excluded = UUID.randomUUID()
    private val accounts = mapOf(bank to "USD", euro to "EUR", noRate to "XXX")
    private val time = FakeTime()

    private suspend fun history(
        vararg transactions: Transaction,
        startDay: Int = 1,
        clock: FakeTime = time,
    ) = historyOf(
        transactions = transactions.toList(),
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
    fun `the scale of a chart has round steps around zero`() {
        chartScale(listOf(1_300_000.0, 200.0)).ticks shouldBe listOf(0.0, 1_000_000.0, 2_000_000.0)
        chartScale(listOf(-40.0, 90.0)).ticks shouldBe listOf(-100.0, 0.0, 100.0)
        chartScale(listOf(0.0)).part(0.0) shouldBe 0f
    }
}
