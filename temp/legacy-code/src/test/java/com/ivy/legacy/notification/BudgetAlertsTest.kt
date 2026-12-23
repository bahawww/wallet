package com.ivy.legacy.notification

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.IvyRoomDatabase
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Budget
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class BudgetAlertsTest {
    private val january = LocalDate.parse("2027-01-01")
    private val budget = Budget(
        name = "Food",
        amount = 100.0,
        categoryIdsSerialized = null,
        accountIdsSerialized = null,
        orderId = 0.0,
    )

    private fun check(
        spent: Double,
        seen: Set<String>?,
        limit: Double = 100.0,
        period: LocalDate = january,
    ) = decideBudgetAlerts(listOf(BudgetSpent(budget.copy(amount = limit), spent)), period, seen)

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
    fun `the first expense after a restore in the onboarding is announced`() = runTest {
        var onboarded = false
        var seen: String? = null
        var budgets = emptyList<BudgetSpent>()
        val db = mockk<IvyRoomDatabase> {
            every { invalidationTracker.createFlow("transactions", "budgets") } returns flow {
                emit(emptySet())
                delay(5_000)
                budgets = listOf(BudgetSpent(budget, 70.0))
                emit(setOf("budgets"))
                delay(5_000)
                onboarded = true
                budgets = listOf(BudgetSpent(budget, 85.0))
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
            timeProvider = mockk { every { getZoneId() } returns ZoneId.of("UTC") },
            features = mockk {
                every { hideZeroDecimalsOfIdr } returns mockk { coEvery { isEnabled(any()) } returns false }
            },
        ).watch()

        verify(exactly = 1) { notificationService.notifyMoney(any(), any(), any(), any(), any(), any()) }
    }

    private fun currentBudgets(budgets: List<BudgetSpent>) = CurrentBudgets(
        budgets = budgets,
        range = FromToTimeRange(from = Instant.EPOCH, to = null),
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
        val timeProvider = mockk<TimeProvider> {
            every { getZoneId() } returns ZoneId.of("UTC")
        }

        BudgetAlerts(
            context = mockk(),
            db = db,
            currentBudgetsAct = currentBudgets,
            notificationService = mockk(),
            sharedPrefs = sharedPrefs,
            appStarter = mockk(),
            timeProvider = timeProvider,
            features = mockk(),
        ).watch()

        coVerify(exactly = 2) { currentBudgets.invoke() }
        verify(exactly = 1) { sharedPrefs.putString(SharedPrefs.BUDGET_ALERTS_SEEN, "") }
    }
}
