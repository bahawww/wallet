package com.ivy.budgets

import androidx.room.InvalidationTracker
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.budgets.model.PeriodBudget
import com.ivy.data.db.IvyRoomDatabase
import com.ivy.data.db.dao.fake.FakeBudgetDao
import com.ivy.data.db.dao.write.WriteBudgetDao
import com.ivy.data.db.entity.BudgetEntity
import com.ivy.data.model.IntervalType
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.domain.action.budget.BudgetPeriod
import com.ivy.legacy.domain.action.budget.BudgetSpent
import com.ivy.legacy.domain.action.budget.CurrentBudgets
import com.ivy.legacy.domain.action.budget.CurrentBudgetsAct
import com.ivy.legacy.domain.deprecated.logic.BudgetCreator
import com.ivy.ui.testing.kit.KitClock
import com.ivy.ui.testing.runAsyncTest
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetViewModelTest {
    private val month = range("2027-03-01", "2027-04-01")
    private val week = range("2027-03-08", "2027-03-14")
    private var budgets = emptyList<BudgetSpent>()
    private val budgetDao = FakeBudgetDao()
    private var failures = 0
    private val budgetCreator = mockk<BudgetCreator>(relaxed = true)

    /** Fails as often as [failures] says before it saves. */
    private val writer = object : WriteBudgetDao by budgetDao {
        override suspend fun saveMany(values: List<BudgetEntity>) {
            if (failures > 0) {
                failures--
                error("disk full")
            }
            budgetDao.saveMany(values)
        }
    }

    @Before
    fun setup() {
        Dispatchers.setMain(Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun store(): BudgetStore {
        val tracker = mockk<InvalidationTracker> {
            every { createFlow(*anyVararg()) } returns flowOf(emptySet())
        }
        val db = mockk<IvyRoomDatabase> { every { invalidationTracker } returns tracker }
        val currentBudgetsAct = mockk<CurrentBudgetsAct>()
        coEvery { currentBudgetsAct.invoke() } answers {
            CurrentBudgets(
                budgets = budgets,
                month = month,
                week = week,
                periodStarts = emptySet(),
                baseCurrency = "IDR",
                accounts = persistentListOf(),
            )
        }
        return BudgetStore(
            db = db,
            currentBudgetsAct = currentBudgetsAct,
            budgetCreator = budgetCreator,
            budgetWriter = writer,
            exchangeRatesDao = mockk(relaxed = true),
            dispatchers = object : DispatchersProvider {
                override val main = Dispatchers.Unconfined
                override val io = Dispatchers.Unconfined
                override val default = Dispatchers.Unconfined
            },
            appScope = CoroutineScope(Dispatchers.Unconfined),
        )
    }

    private fun viewModel(store: BudgetStore = store()): BudgetViewModel = BudgetViewModel(
        store = store,
        sharedPrefs = mockk(relaxed = true),
        ivyContext = mockk(relaxed = true),
        categoryRepository = mockk { coEvery { findAll() } returns emptyList() },
        timeConverter = StandardTimeConverter(KitClock),
    )

    private fun range(from: String, until: String) = FromToTimeRange(
        from = Instant.parse("${from}T00:00:00Z"),
        to = Instant.parse("${until}T00:00:00Z").minusNanos(1),
    )

    private fun budget(
        period: IntervalType,
        amount: Double,
        spent: Double,
        carried: Double = 0.0,
        order: Double = 0.0,
        rolloverSince: Long? = null,
    ) = BudgetSpent(
        budget = Budget(
            name = "Food",
            amount = amount,
            categoryIdsSerialized = UUID.randomUUID().toString(),
            accountIdsSerialized = null,
            orderId = order,
            period = period,
            rolloverSince = rolloverSince,
            rolloverBase = 0.0,
        ),
        spent = spent,
        period = BudgetPeriod(LocalDate.MIN, LocalDate.MAX, amount + carried, carried),
        range = if (period == IntervalType.WEEK) week else month,
    )

    @Test
    fun `weekly and monthly budgets are not added up`() {
        budgets = listOf(
            budget(IntervalType.WEEK, 50.0, spent = 20.0),
            budget(IntervalType.MONTH, 600.0, spent = 100.0, carried = 120.0),
            budget(IntervalType.WEEK, 30.0, spent = 5.0),
            budget(IntervalType.MONTH, 200.0, spent = 50.0),
        )

        viewModel().runAsyncTest { state ->
            eventually(5.seconds) { state().groups.size shouldBe 2 }
            val (monthly, weekly) = state().groups
            monthly.total shouldBe PeriodBudget(limit = 920.0, spent = 150.0)
            monthly.budgets.first().carried shouldBe 120.0
            weekly.total shouldBe PeriodBudget(limit = 80.0, spent = 25.0)
        }
    }

    @Test
    fun `the screen has the dates of the week`() {
        budgets = listOf(budget(IntervalType.WEEK, 50.0, spent = 20.0))

        viewModel().runAsyncTest { state ->
            eventually(5.seconds) {
                state().week shouldBe (LocalDate.of(2027, 3, 8) to LocalDate.of(2027, 3, 14))
            }
        }
    }

    @Test
    fun `an order that cannot be saved is told and can be tried again`() {
        budgets = listOf(
            budget(IntervalType.WEEK, 10.0, spent = 0.0, order = 0.0, rolloverSince = 20_000),
            budget(IntervalType.MONTH, 20.0, spent = 0.0, order = 1.0),
        )
        val (first, second) = budgets.map { it.budget.id }
        val store = store()
        var retry: (() -> Unit)? = null
        failures = 1

        viewModel(store).runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            store.reorder(listOf(second, first)) { retry = it }
            eventually(5.seconds) { (retry != null) shouldBe true }
            budgetDao.findAll() shouldBe emptyList()

            retry?.invoke()
            eventually(5.seconds) {
                budgetDao.findAll().sortedBy { it.orderId }.map { it.id } shouldBe
                    listOf(second, first)
            }
            // A new order keeps the period and what is carried
            val weekly = budgetDao.findAll().single { it.id == first }
            weekly.period shouldBe IntervalType.WEEK
            weekly.rolloverSince shouldBe 20_000
        }
    }

    @Test
    fun `a change that fails is told`() {
        val changed = budget(IntervalType.MONTH, 50.0, spent = 20.0).budget
        coEvery { budgetCreator.editBudget(changed, true) } throws IllegalStateException("disk full")
        var isTold = false

        store().edit(changed, rollover = true) { isTold = true }

        isTold shouldBe true
    }
}
