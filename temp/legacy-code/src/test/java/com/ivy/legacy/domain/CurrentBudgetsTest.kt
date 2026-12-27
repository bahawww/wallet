package com.ivy.legacy.domain

import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.IntervalType
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.domain.action.budget.BudgetLevel
import com.ivy.legacy.domain.action.budget.budgetLevel
import com.ivy.legacy.domain.action.budget.totals
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

class CurrentBudgetsTest {
    private suspend fun BudgetsFixture.current() = currentBudgets().budgets.single()

    @Test
    fun `the level starts at 80 percent and is exceeded above the limit`() {
        budgetLevel(spent = 79.99, limit = 100.0) shouldBe null
        budgetLevel(spent = 80.0, limit = 100.0) shouldBe BudgetLevel.NEAR
        budgetLevel(spent = 2.4, limit = 3.0) shouldBe BudgetLevel.NEAR
        budgetLevel(spent = 100.0, limit = 100.0) shouldBe BudgetLevel.NEAR
        budgetLevel(spent = 100.01, limit = 100.0) shouldBe BudgetLevel.EXCEEDED
        budgetLevel(spent = 0.0, limit = 0.0) shouldBe null
    }

    @Test
    fun `a budget for everything is the limit of its period, weeks and months apart`() = runTest {
        val food = UUID.randomUUID()
        val fixture = BudgetsFixture(today = "2027-03-10").prepare()
        with(fixture) {
            budgetDao.save(budgetEntity(amount = 100.0))
            budgetDao.save(budgetEntity(amount = 40.0, categories = listOf(food)))
            budgetDao.save(budgetEntity(amount = 30.0, period = IntervalType.WEEK))
            spend("2027-03-09T10:00", 25.0, food)

            val totals = currentBudgets().totals()

            totals.month!!.limit.toDouble() shouldBe 100.0
            totals.month!!.left.toDouble() shouldBe 75.0
            totals.week!!.left.toDouble() shouldBe 5.0
        }
    }

    @Test
    fun `only expenses of the budget count`() = runTest {
        val food = UUID.randomUUID()
        val transport = UUID.randomUUID()
        val fixture = BudgetsFixture(today = "2027-03-10").prepare()
        with(fixture) {
            budgetDao.save(budgetEntity(categories = listOf(food)))
            repeat(3) { spend("2027-03-05T10:00", 1.1, food) }
            spend("2027-03-05T10:00", 50.0, transport)
            spend("2027-03-05T10:00", 20.0, food, type = TransactionType.INCOME)
            spend("2027-03-05T10:00", 30.0, food, type = TransactionType.TRANSFER)
            spend("2027-02-28T23:59", 60.0, food)
            spend("2027-04-01T00:00", 70.0, food)
            // Planned, not paid yet
            transactionDao.save(
                TransactionEntity(
                    accountId = bank.id,
                    type = TransactionType.EXPENSE,
                    amount = 40.0,
                    categoryId = food,
                    dueDate = Instant.parse("2027-03-05T10:00:00Z"),
                )
            )

            current().spent shouldBe 3.3
            current().period.limit shouldBe 100.0
        }
    }

    @Test
    fun `a week has the days of the locale and the time zone, also when the clocks change`() = runTest {
        // The clocks go forward on Sunday, March 28
        val fixture = BudgetsFixture("2027-03-28", zone = "Europe/Berlin", locale = Locale.GERMANY)
        with(fixture.prepare()) {
            budgetDao.save(budgetEntity(period = IntervalType.WEEK, since = "2027-03-22"))
            spend("2027-03-21T23:59", 1.0)
            spend("2027-03-22T00:00", 10.0)
            spend("2027-03-28T23:59", 20.0)
            spend("2027-03-29T00:00", 40.0)

            current().spent shouldBe 30.0
            current().range shouldBe FromToTimeRange(
                from = Instant.parse("2027-03-21T23:00:00Z"),
                to = Instant.parse("2027-03-28T22:00:00Z").minusNanos(1),
            )

            today = "2027-03-29"
            current().spent shouldBe 40.0
            current().period.carried shouldBe 70.0

            locale = Locale.US
            today = "2027-03-28"
            current().period.start shouldBe LocalDate.parse("2027-03-28")
            current().spent shouldBe 60.0
            // 6 of the 7 days of the week before, without the 10 that were spent
            current().period.carried shouldBe (600.0 / 7 - 10 plusOrMinus 1e-9)
        }
    }

    @Test
    fun `the last hour of a day that is repeated counts`() = runTest {
        // At the end of April 3 the clocks go back from 24:00 to 23:00
        val fixture = BudgetsFixture("2027-04-03", zone = "America/Santiago", locale = Locale.US)
        with(fixture.prepare()) {
            budgetDao.save(budgetEntity(period = IntervalType.WEEK))
            transactionDao.save(
                TransactionEntity(
                    accountId = bank.id,
                    type = TransactionType.EXPENSE,
                    amount = 5.0,
                    dateTime = Instant.parse("2027-04-04T03:30:00Z"),
                )
            )

            current().spent shouldBe 5.0
        }
    }

    @Test
    fun `a late entry changes what is carried over`() = runTest {
        with(BudgetsFixture(today = "2027-03-10").prepare()) {
            budgetDao.save(budgetEntity(since = "2027-01-01"))
            spend("2027-01-10T10:00", 30.0)
            spend("2027-02-10T10:00", 50.0)
            current().period.carried shouldBe 120.0

            spend("2027-01-31T23:59", 25.0)
            current().period.carried shouldBe 95.0
            current().period.limit shouldBe 195.0
            current().spent shouldBe 0.0
        }
    }

    @Test
    fun `two years of weeks are loaded with one query, and a rate too`() = runTest {
        with(BudgetsFixture(today = "2027-03-10").prepare()) {
            budgetDao.save(budgetEntity(period = IntervalType.WEEK, since = "2025-03-03"))
            budgetDao.save(budgetEntity(name = "Month"))
            repeat(105) {
                spend("${LocalDate.parse("2025-03-03").plusWeeks(it.toLong())}T10:00", 45.0, account = euro)
            }

            val (week, month) = currentBudgets().budgets
            // 45 EUR are 90 USD
            week.period.carried shouldBe 1_050.0
            month.spent shouldBe 90.0
            coVerify(exactly = 1) { transactionDao.findAllBetween(any(), any()) }
            coVerify(exactly = 1) { exchangeRatesDao.findByBaseCurrencyAndCurrency(any(), any()) }
        }
    }

    @Test
    fun `an entry of a currency without a rate counts as nothing`() = runTest {
        with(BudgetsFixture(today = "2027-03-10").prepare()) {
            coEvery { exchangeRatesDao.findByBaseCurrencyAndCurrency(any(), any()) } returns null
            budgetDao.save(budgetEntity())
            repeat(3) { spend("2027-03-05T10:00", 5.0, account = euro) }
            spend("2027-03-05T10:00", 7.0)

            current().spent shouldBe 7.0
            coVerify(exactly = 1) { exchangeRatesDao.findByBaseCurrencyAndCurrency(any(), any()) }
        }
    }

    @Test
    fun `without budgets the periods are still known`() = runTest {
        val current = BudgetsFixture(today = "2027-03-10", startDayOfMonth = 25).prepare().currentBudgets()

        current.budgets shouldBe emptyList()
        current.month.from shouldBe Instant.parse("2027-02-25T00:00:00Z")
        current.periodStarts shouldBe
            setOf(LocalDate.parse("2027-02-25"), LocalDate.parse("2027-03-08"))
    }
}
