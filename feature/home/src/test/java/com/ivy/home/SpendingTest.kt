package com.ivy.home

import com.ivy.data.model.AccountId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.home.HomeFixture.MockupAverage
import com.ivy.home.HomeFixture.MockupDays
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeMonotonicallyIncreasing
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.UUID
import org.junit.Test

class SpendingTest {
    private val start = LocalDate.of(2026, 12, 1)
    private val end = LocalDate.of(2026, 12, 31)
    private val today = LocalDate.of(2026, 12, 24)

    @Test
    fun `the current month ends today and compares with the usual pace`() {
        val spending = december(MockupDays, average = MockupAverage, planned = 500_000.0)

        spending.points.size shouldBe 24
        spending.latest.total shouldBe 4_260_000.0
        spending.latest.usual shouldBe 4_660_000.0
        spending.points[14] shouldBe SpendingPoint(start.plusDays(14), total = 2_885_600.0, usual = 3_820_000.0)
        spending.line.first().x shouldBe 0f
        spending.line.last().x shouldBe (23f / 30f plusOrMinus 0.001f)
        spending.usualLine.last().x shouldBe 1f
    }

    @Test
    fun `the line has room for the average and for what is planned`() {
        val usual = december(mapOf(today to 100.0), average = 400.0, planned = 50.0)
        usual.usualLine.last().height shouldBe 1f
        usual.line.last().height shouldBe 0.25f

        val expensive = december(mapOf(today to 900.0), average = 400.0, planned = 100.0)
        expensive.line.last().height shouldBe 0.9f
        expensive.usualLine.last().height shouldBe 0.4f
    }

    @Test
    fun `an expense after today is not spent yet`() {
        val spending = december(mapOf(today to 100.0, today.plusDays(1) to 900.0))

        spending.latest shouldBe SpendingPoint(today, total = 100.0, usual = null)
    }

    @Test
    fun `a month that is over is shown until its last day`() {
        val spending = december(mapOf(start to 100.0, end to 50.0), today = end.plusDays(9))

        spending.points.size shouldBe 31
        spending.latest shouldBe SpendingPoint(end, total = 150.0, usual = null)
        spending.line.last().x shouldBe 1f
    }

    @Test
    fun `a month to come has only what is usual`() {
        val spending = december(emptyMap(), today = start.minusDays(1), average = 200.0, currency = "USD")

        spending.points.shouldBeEmpty()
        spending.line.shouldBeEmpty()
        spending.usualLine.size shouldBe 31
        spending.latest shouldBe SpendingPoint(end, total = 0.0, usual = 200.0)
        spending.indexAt(0.5f).shouldBeNull()
    }

    @Test
    fun `without expenses the line stays at the bottom`() {
        val spending = december(emptyMap())

        spending.latest.total shouldBe 0.0
        spending.line.all { it.height == 0f } shouldBe true
        spending.usualLine.shouldBeEmpty()
    }

    @Test
    fun `the finger reads the closest day until today`() {
        val spending = december(MockupDays)

        spending.indexAt(0f) shouldBe 0
        spending.indexAt(14.4f / 30f) shouldBe 14
        spending.indexAt(14.6f / 30f) shouldBe 15
        spending.indexAt(1f) shouldBe 23
    }

    @Test
    fun `a long period has a limited number of points and keeps its total`() {
        val from = LocalDate.of(2020, 1, 1)
        val spending = spendingOf(
            from = from,
            to = today,
            today = today,
            spentPerDay = generateSequence(from) { it.plusDays(1) }.takeWhile { it <= today }.associateWith { 1.0 },
            average = null,
            planned = 0.0,
            currency = "USD"
        )

        (spending.points.size <= MaxPoints) shouldBe true
        spending.latest shouldBe SpendingPoint(today, total = 2550.0, usual = null)
        spending.points.map { it.total }.shouldBeMonotonicallyIncreasing()
        spending.line.last().x shouldBe 1f
    }

    @Test
    fun `a period of one day has one point at its end`() {
        val spending = spendingOf(today, today, today, mapOf(today to 5.0), null, 0.0, "USD")

        spending.points.size shouldBe 1
        spending.line.single().x shouldBe 1f
    }

    @Test
    fun `months before the first expense are not part of the average`() {
        averageOfMonths(listOf(5_700_000.0, 5_100_000.0, 4_750_000.0)) shouldBe (MockupAverage plusOrMinus 0.01)
        averageOfMonths(listOf(0.0, 0.0, 300.0)) shouldBe 300.0
        averageOfMonths(listOf(200.0, 0.0, 100.0)) shouldBe 100.0
        averageOfMonths(listOf(0.0, 0.0, 0.0)).shouldBeNull()
        averageOfMonths(emptyList()).shouldBeNull()
    }

    @Test
    fun `the usual spending is a round number in every currency`() {
        roundUsual(4_655_123.4, average = 5_183_333.0, currency = "IDR") shouldBe 4_660_000.0
        roundUsual(31_234.0, average = 40_000.0, currency = "IDR") shouldBe 31_000.0
        roundUsual(1_234.56, average = 2_345.0, currency = "USD") shouldBe 1_230.0
        roundUsual(12.34, average = 45.0, currency = "USD") shouldBe 12.3
        roundUsual(0.012345, average = 0.02, currency = "BTC") shouldBe 0.0123
        roundUsual(0.0, average = 0.0, currency = "USD") shouldBe 0.0
    }

    @Test
    fun `only paid expenses of the known accounts count, in the base currency`() {
        val cash = UUID.randomUUID()
        val dollars = UUID.randomUUID()
        val unknownRate = UUID.randomUUID()
        val excluded = UUID.randomUUID()
        val transactions = listOf(
            expense(cash, 100.0),
            expense(cash, 50.0),
            expense(cash, 25.0, date = today.minusDays(1)),
            expense(dollars, 2.0),
            expense(unknownRate, 1_000.0),
            expense(excluded, 1_000.0),
            expense(cash, 1_000.0, settled = false),
            Income(
                id = TransactionId(UUID.randomUUID()), title = null, description = null, category = null,
                time = today.noon(), settled = true, metadata = Metadata, tags = emptyList(),
                value = value(1_000.0), account = AccountId(cash)
            )
        )

        transactions.spentPerDay(
            currencyOfAccount = mapOf(cash to "IDR", dollars to "USD", unknownRate to "XAU"),
            rates = mapOf("IDR" to 1.0, "USD" to 10.0),
            dateOf = { it.atZone(ZoneOffset.UTC).toLocalDate() }
        ) shouldBe mapOf(today to 170.0, today.minusDays(1) to 25.0)
    }

    private fun december(
        spentPerDay: Map<LocalDate, Double>,
        today: LocalDate = this.today,
        average: Double? = null,
        planned: Double = 0.0,
        currency: String = "IDR",
    ) = spendingOf(start, end, today, spentPerDay, average, planned, currency)

    private fun expense(
        account: UUID,
        amount: Double,
        date: LocalDate = today,
        settled: Boolean = true,
    ) = Expense(
        id = TransactionId(UUID.randomUUID()),
        title = null,
        description = null,
        category = null,
        time = date.noon(),
        settled = settled,
        metadata = Metadata,
        tags = emptyList(),
        value = value(amount),
        account = AccountId(account)
    )

    private fun value(amount: Double) = PositiveValue(PositiveDouble.unsafe(amount), AssetCode.unsafe("IDR"))

    private fun LocalDate.noon() = atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC)

    private companion object {
        val Metadata = TransactionMetadata(
            recurringRuleId = null,
            paidForDateTime = null,
            loanId = null,
            loanRecordId = null
        )
    }
}
