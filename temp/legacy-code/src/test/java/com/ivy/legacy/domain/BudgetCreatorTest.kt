package com.ivy.legacy.domain

import com.ivy.data.model.IntervalType
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.domain.deprecated.logic.BudgetCreator
import com.ivy.wallet.domain.deprecated.logic.model.CreateBudgetData
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

class BudgetCreatorTest {
    private val fixture = BudgetsFixture(today = "2027-03-10")
    private val creator = BudgetCreator(
        budgetDao = fixture.budgetDao,
        budgetWriter = fixture.budgetDao,
        currentBudgetsAct = fixture.currentBudgets,
    )

    private suspend fun saved() = fixture.budgetDao.findAll().single().toLegacyDomain()

    private fun day(date: String) = LocalDate.parse(date).toEpochDay()

    /** 100 a month since January with 30 and 50 spent, so 120 are carried into March. */
    private suspend fun carrying120(): Budget = with(fixture.prepare()) {
        spend("2027-01-10T10:00", 30.0)
        spend("2027-02-10T10:00", 50.0)
        budgetDao.save(budgetEntity(since = "2027-01-01"))
        saved()
    }

    private fun data(period: IntervalType, rollover: Boolean) = CreateBudgetData(
        name = " Food ",
        amount = 100.0,
        categoryIdsSerialized = "",
        accountIdsSerialized = "",
        period = period,
        rollover = rollover,
    )

    @Test
    fun `a new budget carries over from its current period`() = runTest {
        creator.createBudget(data(IntervalType.WEEK, rollover = true))

        saved().name shouldBe "Food"
        saved().period shouldBe IntervalType.WEEK
        saved().rolloverSince shouldBe day("2027-03-08")
        saved().rolloverBase shouldBe 0.0
    }

    @Test
    fun `a new budget without rollover has none`() = runTest {
        creator.createBudget(data(IntervalType.MONTH, rollover = false))

        saved().rolloverSince shouldBe null
    }

    @Test
    fun `turning it on invents no history`() = runTest {
        fixture.prepare().budgetDao.save(budgetEntity())

        creator.editBudget(saved(), rollover = true)

        saved().rolloverSince shouldBe day("2027-03-01")
        saved().rolloverBase shouldBe 0.0
        fixture.currentBudgets.currentPeriod(saved()).carried shouldBe 0.0
    }

    @Test
    fun `turning it off and on starts again`() = runTest {
        creator.editBudget(carrying120(), rollover = false)
        saved().rolloverSince shouldBe null

        creator.editBudget(saved(), rollover = true)
        fixture.currentBudgets.currentPeriod(saved()).carried shouldBe 0.0
    }

    @Test
    fun `a new name changes nothing else`() = runTest {
        val budget = carrying120()

        // The sheet writes no categories as an empty text
        creator.editBudget(budget.copy(name = "Meals", categoryIdsSerialized = ""), rollover = true)

        saved().name shouldBe "Meals"
        saved().rolloverSince shouldBe day("2027-01-01")
        saved().rolloverBase shouldBe 0.0
    }

    @Test
    fun `a new amount, category or account does not rewrite the past`() = runTest {
        val budget = carrying120()
        val other = UUID.randomUUID().toString()

        listOf(
            budget.copy(amount = 500.0),
            budget.copy(categoryIdsSerialized = other),
            budget.copy(accountIdsSerialized = other),
        ).forEach { edited ->
            fixture.budgetDao.save(budget.toEntity())
            creator.editBudget(edited, rollover = true)

            saved().rolloverSince shouldBe day("2027-03-01")
            saved().rolloverBase shouldBe 120.0
            fixture.currentBudgets.currentPeriod(saved()).limit shouldBe edited.amount + 120.0
        }
    }

    @Test
    fun `another period starts again from zero`() = runTest {
        creator.editBudget(carrying120().copy(period = IntervalType.WEEK), rollover = true)

        saved().rolloverSince shouldBe day("2027-03-08")
        saved().rolloverBase shouldBe 0.0

        creator.editBudget(saved().copy(period = IntervalType.MONTH), rollover = true)
        saved().rolloverSince shouldBe day("2027-03-01")
        saved().rolloverBase shouldBe 0.0
    }

    @Test
    fun `an edit after a new start of the month keeps the rest`() = runTest {
        val budget = carrying120()
        fixture.startDayOfMonth = 25
        val before = fixture.currentBudgets.currentPeriod(budget)

        creator.editBudget(budget.copy(amount = 200.0), rollover = true)

        val after = fixture.currentBudgets.currentPeriod(saved())
        after.start shouldBe before.start
        after.carried shouldBe before.carried
    }
}
