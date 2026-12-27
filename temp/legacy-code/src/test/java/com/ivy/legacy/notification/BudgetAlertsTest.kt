package com.ivy.legacy.notification

import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.db.IvyRoomDatabase
import com.ivy.data.model.IntervalType
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.domain.action.budget.BudgetPeriod
import com.ivy.legacy.domain.action.budget.BudgetSpent
import com.ivy.legacy.domain.action.budget.CurrentBudgets
import com.ivy.legacy.domain.action.budget.CurrentBudgetsAct
import com.ivy.wallet.android.notification.NotificationService
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

class BudgetAlertsTest {
    private val january = LocalDate.parse("2027-01-01")
    private val budget = Budget(
        name = "Food",
        amount = 100.0,
        categoryIdsSerialized = null,
        accountIdsSerialized = null,
        orderId = 0.0,
        period = IntervalType.MONTH,
        rolloverSince = null,
        rolloverBase = 0.0,
    )

    private fun check(
        spent: Double,
        seen: Set<String>?,
        limit: Double = 100.0,
        period: LocalDate = january,
    ) = decideBudgetAlerts(listOf(spent(spent, limit, start = period)), setOf(period), seen)

    private fun spent(
        spent: Double,
        amount: Double = 100.0,
        carried: Double = 0.0,
        start: LocalDate = january,
        budget: Budget = this.budget,
    ) = BudgetSpent(
        budget = budget.copy(amount = amount),
        spent = spent,
        period = BudgetPeriod(start, start.plusMonths(1), limit = amount + carried, carried = carried),
        range = FromToTimeRange(from = null, to = null),
    )

    @Test
    fun `the first check only records`() {
        val first = check(120.0, seen = null)

        first.notify shouldBe emptyList()
        check(120.0, first.seen).notify shouldBe emptyList()
    }

    @Test
    fun `each level is announced once per period`() {
        val near = check(85.0, emptySet())
        val stillNear = check(90.0, near.seen)
        val exceeded = check(120.0, stillNear.seen)
        val stillExceeded = check(130.0, exceeded.seen)
        val nextPeriod = check(120.0, stillExceeded.seen, period = january.plusMonths(1))

        listOf(near, stillNear, exceeded, stillExceeded, nextPeriod).map { it.notify.size } shouldBe
            listOf(1, 0, 1, 0, 1)
        nextPeriod.seen.none { it.startsWith("$january") } shouldBe true
    }

    @Test
    fun `a budget that drops below its limit again stays quiet`() {
        val exceeded = check(120.0, emptySet())
        val near = check(90.0, exceeded.seen)

        exceeded.notify.size shouldBe 1
        near.notify shouldBe emptyList()
        check(120.0, near.seen).notify shouldBe emptyList()
    }

    @Test
    fun `a raised limit is announced again`() {
        val exceeded = check(120.0, emptySet())

        exceeded.notify.size shouldBe 1
        check(170.0, exceeded.seen, limit = 200.0).notify.size shouldBe 1
    }

    @Test
    fun `a budget of zero is never announced`() {
        check(5.0, emptySet(), limit = 0.0).notify shouldBe emptyList()
    }

    @Test
    fun `the limit includes what is carried over`() {
        fun notified(spent: Double) = decideBudgetAlerts(
            budgets = listOf(spent(spent, carried = 50.0)),
            periodStarts = setOf(january),
            seen = emptySet(),
        ).notify.size

        listOf(119.0, 120.0).map(::notified) shouldBe listOf(0, 1)
    }

    @Test
    fun `a late entry that changes the carried rest does not repeat an alert`() {
        fun check(spent: Double, carried: Double, seen: Set<String>) = decideBudgetAlerts(
            budgets = listOf(spent(spent, carried = carried)),
            periodStarts = setOf(january),
            seen = seen,
        )
        val near = check(130.0, carried = 50.0, seen = emptySet())
        val stillNear = check(130.0, carried = 45.0, seen = near.seen)
        val exceeded = check(130.0, carried = 20.0, seen = stillNear.seen)

        listOf(near, stillNear, exceeded).map { it.notify.size } shouldBe listOf(1, 0, 1)
    }

    @Test
    fun `weekly and monthly budgets are remembered side by side`() {
        val weekly = budget.copy(id = UUID.randomUUID(), period = IntervalType.WEEK)
        val week = LocalDate.parse("2027-01-04")
        fun check(weekSpent: Double, week: LocalDate, seen: Set<String>) = decideBudgetAlerts(
            budgets = listOf(spent(120.0), spent(weekSpent, start = week, budget = weekly)),
            periodStarts = setOf(january, week),
            seen = seen,
        )
        val first = check(120.0, week, emptySet())
        val again = check(130.0, week, first.seen)
        val nextWeek = check(10.0, week.plusWeeks(1), again.seen)
        val nextWeekExceeded = check(110.0, week.plusWeeks(1), nextWeek.seen)

        listOf(first, again, nextWeek, nextWeekExceeded).map { it.notify.size } shouldBe
            listOf(2, 0, 0, 1)
        nextWeek.seen.none { it.startsWith("$week") } shouldBe true
        nextWeek.seen.any { it.startsWith("$january") } shouldBe true
    }

    @Test
    fun `what the version before stored still counts`() {
        val stored = setOf("2027-01-01/${budget.id}/100.0/EXCEEDED", "2027-01-01/${budget.id}/100.0/NEAR")

        val decision = decideBudgetAlerts(
            budgets = listOf(spent(120.0)),
            periodStarts = setOf(january, LocalDate.parse("2027-01-11")),
            seen = stored,
        )

        decision.notify shouldBe emptyList()
        decision.seen shouldBe stored
    }

    @Test
    fun `the first expense after a restore in the onboarding is announced`() = runTest {
        var onboarded = false
        var seen: String? = null
        var budgets = emptyList<BudgetSpent>()
        val db = mockk<IvyRoomDatabase> {
            every { invalidationTracker.createFlow("transactions", "budgets") } returns flow {
                emit(emptySet())
                delay(5_000)
                budgets = listOf(spent(70.0))
                emit(setOf("budgets"))
                delay(5_000)
                onboarded = true
                budgets = listOf(spent(85.0))
                emit(setOf("transactions"))
            }
        }
        val sharedPrefs = mockk<SharedPrefs> {
            every { getBoolean(any(), any()) } returns true
            every { getBoolean(SharedPrefs.ONBOARDING_COMPLETED, false) } answers { onboarded }
            every { getString(SharedPrefs.BUDGET_ALERTS_SEEN, null) } answers { seen }
            every { putString(SharedPrefs.BUDGET_ALERTS_SEEN, any()) } answers { seen = secondArg() }
        }
        val notificationService = mockk<NotificationService>(relaxed = true)

        BudgetAlerts(
            context = mockk(relaxed = true),
            db = db,
            currentBudgetsAct = mockk {
                coEvery { this@mockk.invoke() } answers { currentBudgets(budgets) }
            },
            notificationService = notificationService,
            sharedPrefs = sharedPrefs,
            appStarter = mockk(relaxed = true),
            features = mockk {
                every { hideZeroDecimalsOfIdr } returns mockk { coEvery { isEnabled(any()) } returns false }
            },
        ).watch()

        verify(exactly = 1) { notificationService.notifyMoney(any(), any(), any(), any(), any(), any()) }
    }

    private class Alert(val notified: Int, val seen: String)

    /** One check of a budget that is over, with [switches] stored. */
    private suspend fun alertWith(vararg switches: Pair<String, Boolean>): Alert {
        val stored = mapOf(SharedPrefs.ONBOARDING_COMPLETED to true, *switches)
        var seen = ""
        var notified = 0
        val sharedPrefs = mockk<SharedPrefs> {
            every { getBoolean(any(), any()) } answers { stored[firstArg()] ?: secondArg() }
            every { getString(SharedPrefs.BUDGET_ALERTS_SEEN, null) } answers { seen }
            every { putString(SharedPrefs.BUDGET_ALERTS_SEEN, any()) } answers { seen = secondArg() }
        }

        BudgetAlerts(
            context = mockk(relaxed = true),
            db = mockk {
                every { invalidationTracker.createFlow("transactions", "budgets") } returns flow {
                    emit(emptySet())
                }
            },
            currentBudgetsAct = mockk {
                coEvery { this@mockk.invoke() } returns currentBudgets(listOf(spent(120.0)))
            },
            notificationService = mockk {
                every { notifyMoney(any(), any(), any(), any(), any(), any()) } answers { notified++ }
            },
            sharedPrefs = sharedPrefs,
            appStarter = mockk(relaxed = true),
            features = mockk {
                every { hideZeroDecimalsOfIdr } returns mockk { coEvery { isEnabled(any()) } returns false }
            },
        ).watch()

        return Alert(notified, seen)
    }

    @Test
    fun `before the upgrade the one switch of 2_0 stands for the budgets`() = runTest {
        alertWith(
            SharedPrefs.SHOW_NOTIFICATIONS to true,
            SharedPrefs.NOTIF_BUDGET to false,
        ).notified shouldBe 1
        alertWith(
            SharedPrefs.SHOW_NOTIFICATIONS to false,
            SharedPrefs.NOTIF_BUDGET to true,
        ).notified shouldBe 0
    }

    @Test
    fun `with the budget switch off nothing is shown, but the level is recorded`() = runTest {
        val alert = alertWith(
            SharedPrefs.WALLET3_READY to true,
            SharedPrefs.SHOW_NOTIFICATIONS to true,
            SharedPrefs.NOTIF_BUDGET to false,
        )

        alert.notified shouldBe 0
        alert.seen.contains("EXCEEDED") shouldBe true
    }

    @Test
    fun `with the budget switch on the budget is announced`() = runTest {
        alertWith(
            SharedPrefs.WALLET3_READY to true,
            SharedPrefs.SHOW_NOTIFICATIONS to false,
            SharedPrefs.NOTIF_BUDGET to true,
        ).notified shouldBe 1
    }

    private fun currentBudgets(budgets: List<BudgetSpent>) = CurrentBudgets(
        budgets = budgets,
        month = FromToTimeRange(from = null, to = null),
        week = FromToTimeRange(from = null, to = null),
        periodStarts = setOf(january),
        baseCurrency = "USD",
        accounts = persistentListOf(),
    )

    @Test
    fun `a failed check or a broken database does not stop the app`() = runTest {
        val db = mockk<IvyRoomDatabase> {
            every { invalidationTracker.createFlow("transactions", "budgets") } returns flow {
                emit(emptySet())
                delay(5_000)
                emit(setOf("transactions"))
                delay(5_000)
                error("database closed")
            }
        }
        val sharedPrefs = mockk<SharedPrefs>(relaxUnitFun = true) {
            every { getBoolean(any(), any()) } returns true
            every { getString(SharedPrefs.BUDGET_ALERTS_SEEN, null) } returns null
        }
        val currentBudgets = mockk<CurrentBudgetsAct> {
            coEvery { this@mockk.invoke() } throws IllegalStateException("no settings") andThen
                currentBudgets(emptyList())
        }

        BudgetAlerts(
            context = mockk(),
            db = db,
            currentBudgetsAct = currentBudgets,
            notificationService = mockk(),
            sharedPrefs = sharedPrefs,
            appStarter = mockk(),
            features = mockk(),
        ).watch()

        coVerify(exactly = 2) { currentBudgets.invoke() }
        verify(exactly = 1) { sharedPrefs.putString(SharedPrefs.BUDGET_ALERTS_SEEN, "") }
    }
}
