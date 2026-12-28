package com.ivy.trends

import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Transaction
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.MoneyContext
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.KitUnit
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import org.junit.Test

class TrendsDataTest {
    private val bank = UUID.randomUUID()
    private val euro = UUID.randomUUID()
    private val noRate = UUID.randomUUID()
    private val excluded = UUID.randomUUID()
    private val accounts = listOf(
        account(bank, "USD"),
        account(euro, "EUR"),
        account(noRate, "XXX"),
        account(excluded, "USD", includeInBalance = false),
    )
    private val time = FakeTime()
    private val december = month(12)

    private fun account(id: UUID, currency: String, includeInBalance: Boolean = true) = Account(
        id = AccountId(id),
        name = NotBlankTrimmedString.unsafe("Account"),
        asset = AssetCode.unsafe(currency),
        color = ColorInt(0),
        icon = null,
        includeInBalance = includeInBalance,
        orderNum = 0.0,
    )

    private fun month(value: Int, year: Int = 2026) = KitPeriod.Month(YearMonth.of(year, value))

    private fun money(clock: FakeTime) = MoneyContext(
        today = clock.localDateNow(),
        base = AssetCode.unsafe("USD"),
        decimals = 2,
        knownCategories = emptySet(),
        dayOf = { with(clock) { it.toLocalDate() } },
        toBase = { value ->
            val amount = value.amount.value.toBigDecimal()
            when (value.asset.code) {
                "USD" -> amount
                "EUR" -> amount * BigDecimal(2)
                else -> null
            }
        },
    )

    private fun calculator(
        transactions: List<Transaction>,
        startDay: Int = 1,
        clock: FakeTime = time,
        filter: InsightFilter = InsightFilter(),
        unfilled: Set<UUID> = emptySet(),
    ) = TrendsCalculator(
        transactions = transactions,
        money = money(clock),
        accounts = accounts,
        unfilled = unfilled,
        filter = filter,
        startDay = startDay,
    )

    private fun history(vararg transactions: Transaction, startDay: Int = 1, clock: FakeTime = time) =
        calculator(transactions.toList(), startDay, clock).trends(december)

    private fun days(
        vararg transactions: Transaction,
        period: KitPeriod = december,
        startDay: Int = 1,
        clock: FakeTime = time,
    ) = calculator(transactions.toList(), startDay, clock).trends(period).days

    private fun Trends.month(month: Int, year: Int = 2026) =
        months.single { it.month == YearMonth.of(year, month) }

    @Test
    fun `a month ends right before the next one starts`() {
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
    fun `months start on the start day of the user`() {
        val history = history(
            income(bank, 10.0, time.at("2026-11-24T23:59")),
            income(bank, 20.0, time.at("2026-11-25T00:00")),
            startDay = 25,
        )

        // Named after the month with the most days: 25 November to 24 December is December
        val current = history.months.last()
        current.month shouldBe YearMonth.of(2026, 12)
        current.from shouldBe LocalDate.of(2026, 11, 25)
        current.to shouldBe LocalDate.of(2026, 12, 24)
        current.income shouldBe 20.0
        history.month(11).income shouldBe 10.0
    }

    @Test
    fun `the time zone decides the month of a transaction`() {
        val spent = expense(bank, 10.0, FakeTime(ZoneId.of("UTC")).at("2026-11-30T20:00"))

        history(spent).month(12).expense shouldBe 10.0
        history(spent, clock = FakeTime(ZoneId.of("UTC"))).month(11).expense shouldBe 10.0
    }

    @Test
    fun `transfers move the balance but are no income or expense`() {
        val history = history(
            income(bank, 100.0, time.at("2026-11-05T10:00")),
            transfer(bank, euro, 40.0, time.at("2026-12-05T10:00"), toAmount = 30.0, toCurrency = "EUR"),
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
    fun `currencies are exchanged and one without a rate counts as zero`() {
        val history = history(
            expense(bank, 10.0, time.at("2026-12-02T10:00")),
            expense(euro, 5.0, time.at("2026-12-02T10:00"), currency = "EUR"),
            expense(noRate, 1000.0, time.at("2026-12-02T10:00"), currency = "XXX"),
        )

        history.month(12).expense shouldBe 20.0
        history.month(12).balance shouldBe -20.0
    }

    @Test
    fun `an account outside of the balance counts in the income, and an unpaid payment in nothing`() {
        val history = history(
            income(excluded, 100.0, time.at("2026-11-05T10:00")),
            expense(bank, 50.0, time.at("2026-12-28T10:00"), settled = false),
        )

        history.month(11).income shouldBe 100.0
        history.firstMonth shouldBe MaxMonths - 2
        history.months.all { it.expense == 0.0 && it.balance == 0.0 } shouldBe true
    }

    @Test
    fun `today counts until its end and a day to come not at all`() {
        val history = history(
            income(bank, 100.0, time.at("2026-12-01T10:00")),
            // The clock says noon
            expense(bank, 4.0, time.at("2026-12-24T23:59")),
            expense(bank, 30.0, time.at("2026-12-30T10:00")),
            expense(bank, 7.0, time.at("2027-01-02T10:00")),
        )

        history.month(12).expense shouldBe 4.0
        history.month(12).balance shouldBe 96.0
    }

    @Test
    fun `the balance adds up over the months, from before the oldest one too`() {
        val history = history(
            income(bank, 1000.0, time.at("2001-03-01T10:00")),
            expense(bank, 100.0, time.at("2026-10-10T10:00")),
            income(bank, 0.1, time.at("2026-12-10T10:00")),
            income(bank, 0.2, time.at("2026-12-11T10:00")),
        )

        history.firstMonth shouldBe 0
        history.months.first().balance shouldBe 1000.0
        history.month(9).balance shouldBe 1000.0
        history.month(10).balance shouldBe 900.0
        // The balance now, without the error of adding doubles
        history.months.last().balance shouldBe 900.3
    }

    @Test
    fun `the first month with a transaction is known`() {
        val history = history(expense(bank, 10.0, time.at("2026-10-10T10:00")))

        history.firstMonth shouldBe MaxMonths - 3
    }

    @Test
    fun `every day until today has what was spent on it, also when that is nothing`() {
        val days = days(
            expense(bank, 10.0, time.at("2026-12-01T00:00")),
            expense(euro, 5.0, time.at("2026-12-01T23:59"), currency = "EUR"),
            expense(bank, 14.0, time.at("2026-12-24T08:00")),
            income(bank, 500.0, time.at("2026-12-03T08:00")),
            expense(excluded, 900.0, time.at("2026-12-03T08:00")),
            expense(bank, 900.0, time.at("2026-12-03T08:00"), settled = false),
            expense(bank, 900.0, time.at("2026-11-30T23:59")),
        )

        days.perDay.points.size shouldBe 24
        days.perDay.count shouldBe 31
        days.perDay.points.map { it.amount } shouldBe listOf(20.0, 0.0, 900.0) + List(20) { 0.0 } + 14.0
        days.perDay.points.last().from shouldBe LocalDate.of(2026, 12, 24)
        days.total shouldBe 934.0
        days.averagePerDay shouldBe 38.92
        days.cumulative.points.map { it.amount }.take(3) shouldBe listOf(20.0, 20.0, 920.0)
        days.cumulative.points.last().amount shouldBe 934.0
    }

    @Test
    fun `what is recorded for a day to come is not spent yet`() {
        val days = days(
            expense(bank, 24.0, time.at("2026-12-02T10:00")),
            expense(bank, 100.0, time.at("2026-12-30T10:00")),
        )

        days.total shouldBe 24.0
        days.perDay.points.sumOf { it.amount } shouldBe 24.0
        days.averagePerDay shouldBe 1.0
    }

    @Test
    fun `a month that is over has all of its days`() {
        val days = days(expense(bank, 30.0, time.at("2026-11-30T23:59")), period = month(11))

        days.perDay.points.size shouldBe 30
        days.perDay.count shouldBe 30
        days.perDay.points.last().amount shouldBe 30.0
    }

    @Test
    fun `a month that is still to come has no days`() {
        val days = days(expense(bank, 30.0, time.at("2026-12-01T10:00")), period = month(1, year = 2027))

        days.perDay.points.size shouldBe 0
        days.perDay.count shouldBe 31
        days.total shouldBe 0.0
        days.averagePerDay shouldBe 0.0
    }

    @Test
    fun `the days start on the start day of the user`() {
        val days = days(expense(bank, 7.0, time.at("2026-11-25T00:00")), startDay = 25)

        days.from shouldBe LocalDate.of(2026, 11, 25)
        days.to shouldBe LocalDate.of(2026, 12, 24)
        days.perDay.points.size shouldBe 30
        days.perDay.points.first().amount shouldBe 7.0
    }

    @Test
    fun `the days of a time zone with a clock change are whole`() {
        val clock = FakeTime(ZoneId.of("Europe/Berlin"), LocalDateTime.of(2026, 10, 31, 12, 0))
        val days = days(
            expense(bank, 1.0, clock.at("2026-10-24T23:59")),
            expense(bank, 2.0, clock.at("2026-10-25T00:00")),
            expense(bank, 3.0, clock.at("2026-10-26T00:00")),
            period = month(10),
            clock = clock,
        )

        days.perDay.points.subList(23, 26).map { it.amount } shouldBe listOf(1.0, 2.0, 3.0)
    }

    @Test
    fun `all of the time begins with the first transaction and has a few days in a point`() {
        val days = days(
            expense(bank, 1000.0, time.at("2016-12-24T10:00")),
            expense(bank, 2653.0, time.at("2026-12-24T10:00")),
            period = KitPeriod.All,
        )

        days.from shouldBe LocalDate.of(2016, 12, 24)
        days.to shouldBe LocalDate.of(2026, 12, 24)
        days.averagePerDay shouldBe 1.0
        days.total shouldBe 3653.0
        // 3653 days: nine weeks in a bar, forty days in a point of the line
        days.perDay.count shouldBe 58
        days.perDay.points.size shouldBe 58
        days.perDay.points.first().amount shouldBe (1000.0 / 63).plusOrMinus(1e-9)
        days.perDay.points.last().amount shouldBe (2653.0 / 62).plusOrMinus(1e-9)
        days.cumulative.count shouldBe MaxPoints
        days.cumulative.points.first().amount shouldBe 1000.0
        days.cumulative.points.last().amount shouldBe 3653.0
        days.cumulative.points.last().to shouldBe LocalDate.of(2026, 12, 24)
        days.cumulative.points.zipWithNext().all { (day, next) -> day.to.plusDays(1) == next.from } shouldBe true
    }

    @Test
    fun `all of the time without an expense is today`() {
        val days = days(period = KitPeriod.All)

        days.from shouldBe LocalDate.of(2026, 12, 24)
        days.perDay.count shouldBe 1
        days.perDay.points.map { it.amount } shouldBe listOf(0.0)
    }

    @Test
    fun `the last days end today`() {
        val days = days(
            expense(bank, 5.0, time.at("2026-12-20T10:00")),
            expense(bank, 2.0, time.at("2026-12-18T00:00")),
            expense(bank, 9.0, time.at("2026-12-17T23:00")),
            period = KitPeriod.Last(7, KitUnit.Day),
        )

        // Seven whole days, today included
        days.from shouldBe LocalDate.of(2026, 12, 18)
        days.to shouldBe LocalDate.of(2026, 12, 24)
        days.perDay.points[2].amount shouldBe 5.0
        days.averagePerDay shouldBe 1.0
        days.usual shouldBe null
    }

    @Test
    fun `the filter of accounts decides the balance, the one of categories does not`() {
        val transactions = listOf(
            income(bank, 100.0, time.at("2026-12-01T10:00")),
            income(excluded, 40.0, time.at("2026-12-01T10:00")),
            expense(excluded, 5.0, time.at("2026-12-02T10:00")),
        )

        val ofAccount = calculator(transactions, filter = InsightFilter(accounts = setOf(excluded)))
            .trends(december)
        ofAccount.month(12).balance shouldBe 35.0
        ofAccount.month(12).income shouldBe 40.0

        val ofCategory = calculator(transactions, filter = InsightFilter(categories = setOf(UUID.randomUUID())))
            .trends(december)
        ofCategory.month(12).balance shouldBe 100.0
        ofCategory.month(12).income shouldBe 0.0
    }

    @Test
    fun `an account without a balance yet is not in the total`() {
        val transactions = listOf(
            expense(bank, 5.0, time.at("2026-12-02T10:00")),
            expense(euro, 5.0, time.at("2026-12-02T10:00"), currency = "EUR"),
        )

        val some = calculator(transactions, unfilled = setOf(bank)).trends(december)
        some.hasBalance shouldBe true
        some.month(12).balance shouldBe -10.0

        val none = calculator(transactions, unfilled = setOf(bank, euro, noRate)).trends(december)
        none.hasBalance shouldBe false
    }

    @Test
    fun `the balance and the difference are of the chosen month when it has history`() {
        val transactions = listOf(expense(bank, 5.0, time.at("2026-10-02T10:00")))
        fun chosen(period: KitPeriod) = calculator(transactions).trends(period).let { it.months[it.chosen].month }

        chosen(month(10)) shouldBe YearMonth.of(2026, 10)
        // Before the history, still to come, and not a month
        chosen(month(9)) shouldBe YearMonth.of(2026, 12)
        chosen(month(1, year = 2027)) shouldBe YearMonth.of(2026, 12)
        chosen(KitPeriod.All) shouldBe YearMonth.of(2026, 12)
    }

    @Test
    fun `the window of the months ends at the current one or at an older chosen one`() {
        val trends = calculator(
            listOf(
                expense(bank, 8.0, time.at("2025-03-02T10:00")),
                expense(bank, 4.0, time.at("2026-11-02T10:00")),
                expense(bank, 100.0, time.at("2026-12-02T10:00")),
            )
        ).trends(month(4, year = 2025))

        val six = trends.window(TrendsRange.SixMonths)
        six.months.first().month shouldBe YearMonth.of(2024, 11)
        six.months.last().month shouldBe YearMonth.of(2025, 4)
        six.first shouldBe 4
        six.rest shouldBe 5
        six.averageExpense shouldBe 4.0
        six.averagedMonths shouldBe 2

        // Twenty-two months since March 2025
        trends.window(TrendsRange.All).months.size shouldBe 22
        trends.window(TrendsRange.TwelveMonths).months.size shouldBe Year
    }

    @Test
    fun `a window without a month that is over has no average`() {
        val trends = history(expense(bank, 8.0, time.at("2026-12-02T10:00")))

        val window = trends.window(TrendsRange.All)
        window.months.size shouldBe ShortestRange
        window.averageExpense shouldBe null
        window.averagedMonths shouldBe 0
    }

    @Test
    fun `nothing is recorded with only a planned payment`() {
        val trends = history(expense(bank, 8.0, time.at("2026-12-28T10:00"), settled = false))

        trends.isRecorded shouldBe false
    }

    @Test
    fun `the month before has no change to compare with when it has no transaction`() {
        val calculator = calculator(listOf(expense(bank, 8.0, time.at("2026-11-02T10:00"))))

        calculator.summary(YearMonth.of(2026, 11)).change shouldBe null
        calculator.summary(YearMonth.of(2026, 12)).change shouldBe -8.0
        calculator.summary(YearMonth.of(2026, 11)).isOver shouldBe true
        calculator.summary(YearMonth.of(2026, 12)).isOver shouldBe false
        calculator.summary(YearMonth.of(2015, 1)).month.balance shouldBe 0.0
    }
}
