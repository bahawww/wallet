package com.ivy.accounts

import com.ivy.base.model.TransactionType
import com.ivy.data.model.IntervalType
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.UUID

/** "Beres kalau" of layar/saldo.md. */
class BalanceForecastTest {
    private val fixture = BalanceForecastFixture

    @Test
    fun `every month starts with what is left of the one before`() {
        val months = fixture.months()

        months.map { it.end.toLong() }.take(13) shouldBe listOf(
            12_650_000L, 20_962_000L, 29_559_000L, 38_156_000L, 46_753_000L, 55_350_000L,
            63_947_000L, 72_544_000L, 81_141_000L, 89_738_000L, 98_335_000L, 106_932_000L,
            115_353_000L,
        )
        months.size shouldBe ForecastMonths
        months.first().out shouldBe 550_000.0
        months.first().incoming shouldBe 750_000.0
        months[1].before shouldBe 12_650_000.0
        months[1].out shouldBe 1_688_000.0
        months[1].incoming shouldBe 10_000_000.0
    }

    @Test
    fun `this month has the overdue apart, sorted by their date`() {
        val first = fixture.months().first()

        first.late.map { it.name } shouldBe listOf("Iuran RT")
        first.bills.map { it.name } shouldBe
            listOf("YouTube", "ChatGPT", "Canva", "Gym", "Freelance")
        first.bills.first().account shouldBe "GoPay"
        first.bills.first().due shouldBe LocalDate.of(2026, 12, 26)
    }

    @Test
    fun `a daily schedule counts in every month, also after the 72 saved days`() {
        val rule = daily()
        // As the generator saves them: 72 days from today on
        val saved = (0L until 72L).map { day ->
            fixture.unpaid(
                name = "Parkir",
                accountId = rule.accountId,
                categoryId = requireNotNull(rule.categoryId),
                amount = rule.amount,
                due = requireNotNull(rule.startDate).plusSeconds(day * SecondsOfDay),
                ruleId = rule.id,
                isIncome = false,
            )
        }

        val months = fixture.months(
            payments = fixture.payments(fixture.act(rules = listOf(rule), transactions = saved))
        )

        months.forEachIndexed { index, month ->
            val days = if (index == 0) {
                // From 24 December
                8
            } else {
                month.month.lengthOfMonth()
            }
            month.out shouldBe days * 10_000.0
        }
        months.last().month shouldBe YearMonth.of(2028, 12)
    }

    @Test
    fun `a skipped day does not come back`() {
        val rule = daily()
        val skipped = requireNotNull(rule.startDate).plusSeconds(40 * SecondsOfDay)

        val act = fixture.act(rules = listOf(rule), transactions = emptyList(), skipped = listOf(skipped))
        val days = fixture.payments(act).map { it.dueDate }

        (LocalDate.of(2027, 2, 2) in days) shouldBe false
        (LocalDate.of(2027, 2, 3) in days) shouldBe true
    }

    @Test
    fun `the bills of an account outside the total are gone from the list and the number`() {
        val gopay = KitFixtureDomain.accountId("gopay")
        val accounts = fixture.accounts().map {
            if (it.id == gopay) it.copy(includeInBalance = false) else it
        }

        val payments = fixture.payments(fixture.act(accounts = accounts))
        val first = fixture.months(payments = payments).first()

        first.bills.filter { it.name == "YouTube" }.shouldBeEmpty()
        first.out shouldBe 491_000.0
        first.end shouldBe 12_709_000.0
    }

    @Test
    fun `the first month takes what is overdue from earlier months`() {
        val old = fixture.unpaid(
            name = "Arisan",
            accountId = KitFixtureDomain.accountId("bca"),
            categoryId = KitFixtureDomain.categoryId("tagihan"),
            amount = 100_000.0,
            due = LocalDate.of(2026, 8, 2).atTime(LocalTime.NOON).atZone(KitFixture.Zone).toInstant(),
            ruleId = null,
            isIncome = false,
        )

        val months = fixture.months(
            payments = fixture.payments(fixture.act(rules = emptyList(), transactions = listOf(old)))
        )

        months.first().late.map { it.name } shouldBe listOf("Arisan")
        months.first().end shouldBe fixture.Total - 100_000.0
        months[1].end shouldBe months.first().end
    }

    private fun daily() = PlannedPaymentRule(
        id = UUID.randomUUID(),
        startDate = KitFixture.Today.atTime(LocalTime.NOON).atZone(KitFixture.Zone).toInstant(),
        intervalN = 1,
        intervalType = IntervalType.DAY,
        oneTime = false,
        type = TransactionType.EXPENSE,
        accountId = KitFixtureDomain.accountId("tunai"),
        amount = 10_000.0,
        categoryId = KitFixtureDomain.categoryId("transport"),
        title = "Parkir",
    )

    private companion object {
        const val SecondsOfDay = 86_400L
    }
}
