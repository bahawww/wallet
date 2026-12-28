package com.ivy.savingsgoals

import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Test

class MonthlySavingTest {
    private fun perMonth(target: Long, saved: Long, today: String, deadline: String) = monthlySaving(
        target = BigDecimal.valueOf(target),
        saved = BigDecimal.valueOf(saved),
        deadline = LocalDate.parse(deadline),
        today = LocalDate.parse(today),
    )?.toLong()

    @Test
    fun `the rest is spread over the months of the calendar that are left`() {
        perMonth(12_000_000, 0, "2026-01-01", "2027-01-31") shouldBe 1_000_000
        perMonth(6_000_000, 1_200_000, "2026-12-24", "2027-08-31") shouldBe 600_000
    }

    @Test
    fun `the amount is rounded up`() {
        perMonth(1_000_000, 0, "2026-01-01", "2026-04-01") shouldBe 333_334
    }

    @Test
    fun `in the month of the deadline the whole rest is needed`() {
        perMonth(1_000_000, 400_000, "2026-12-31", "2026-12-31") shouldBe 600_000
    }

    @Test
    fun `a reached goal and a passed deadline need nothing per month`() {
        perMonth(1_000_000, 1_000_000, "2026-01-01", "2026-12-31") shouldBe null
        perMonth(1_000_000, 1_500_000, "2026-01-01", "2026-12-31") shouldBe null
        perMonth(1_000_000, 0, "2026-02-01", "2026-01-31") shouldBe null
    }

    @Test
    fun `a negative balance adds to the rest`() {
        perMonth(1_000_000, -200_000, "2026-01-01", "2026-02-01") shouldBe 1_200_000
    }

    @Test
    fun `the end of a short month is one month away`() {
        perMonth(600, 0, "2027-01-31", "2027-02-28") shouldBe 600
        perMonth(600, 0, "2028-01-31", "2028-02-29") shouldBe 600
        perMonth(600, 0, "2027-01-31", "2027-03-01") shouldBe 300
        perMonth(600, 0, "2027-01-31", "2027-03-31") shouldBe 300
        // 11 whole months and some days
        perMonth(1_200, 0, "2028-02-29", "2029-02-28") shouldBe 100
    }
}
