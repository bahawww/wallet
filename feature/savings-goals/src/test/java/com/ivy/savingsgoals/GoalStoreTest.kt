package com.ivy.savingsgoals

import androidx.room.InvalidationTracker
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.db.IvyRoomDatabase
import com.ivy.data.db.dao.fake.FakeSavingsGoalDao
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.goal.GoalsUseCase
import com.ivy.wallet.domain.action.account.CalcAccBalanceAct
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import kotlin.coroutines.CoroutineContext

class GoalStoreTest {
    private val dao = FakeSavingsGoalDao()
    private val bank = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe("Bank"),
        asset = AssetCode.unsafe("IDR"),
        color = ColorInt(0),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )
    private val goalsUseCase = mockk<GoalsUseCase>(relaxUnitFun = true)
    private var isBroken = false

    private val store: GoalStore by lazy { store() }

    private fun store(): GoalStore {
        val tracker = mockk<InvalidationTracker> {
            every { createFlow(*anyVararg()) } returns flowOf(emptySet())
        }
        val db = mockk<IvyRoomDatabase> { every { invalidationTracker } returns tracker }
        val accounts = mockk<AccountRepository> { coEvery { findAll() } returns listOf(bank) }
        val balance = mockk<CalcAccBalanceAct> {
            coEvery { this@mockk.invoke(any()) } answers {
                CalcAccBalanceAct.Output(bank, BigDecimal(100))
            }
        }
        val money = mockk<MoneyContextUseCase> {
            coEvery { this@mockk.invoke() } returns MoneyContext(
                today = LocalDate.of(2026, 12, 24),
                base = AssetCode.unsafe("IDR"),
                decimals = 0,
                knownCategories = emptySet(),
                dayOf = { LocalDate.of(2026, 12, 24) },
                toBase = { it.amount.value.toBigDecimal() },
            )
        }
        val prefs = mockk<SharedPrefs>(relaxed = true) {
            every { getString(any(), any()) } returns ""
        }
        return GoalStore(
            db = db,
            goalDao = dao,
            goalWriter = dao,
            goalsUseCase = goalsUseCase,
            moneyContext = money,
            accountRepository = accounts,
            calcAccBalanceAct = balance,
            accountOrder = AccountOrder(prefs),
            sharedPrefs = prefs,
            dispatchers = Immediately,
            appScope = CoroutineScope(Dispatchers.Unconfined),
        )
    }

    private fun goal(name: String, saved: Double?, order: Int) = SavingsGoalEntity(
        name = name,
        amount = 1_000.0,
        accountId = bank.id.value,
        id = UUID.randomUUID(),
        saved = saved,
        orderNum = order,
    )

    private val fail: OnGoalFailed = { error("must be saved") }

    @Test
    fun `a new goal gets the next jar and starts empty`(): Unit = runBlocking {
        dao.save(goal("First", 5.0, 7))
        var isDone = false

        store.add(goal("Second", null, 0), fail) { isDone = true }

        val added = dao.findAll().first { it.name == "Second" }
        added.orderNum shouldBe 8
        added.saved shouldBe 0.0
        isDone shouldBe true
    }

    @Test
    fun `a change starts from what is saved, and a deleted goal comes back as it was`(): Unit =
        runBlocking {
            val first = goal("First", 5.0, 1)
            val second = goal("Second", 6.0, 2)
            dao.saveMany(listOf(first, second))

            store.change(first.id, fail) { it.plus(10.0) }
            store.change(first.id, fail) { it.plus(-1.0) }
            store.delete(second, fail) {}
            dao.findAll().map { it.saved to it.orderNum } shouldBe listOf(14.0 to 1)

            store.restore(second, fail)
            dao.findAll().last() shouldBe second
        }

    @Test
    fun `goals of 2_0 are filled before they are shown`(): Unit = runBlocking {
        val old = goal("Old", null, 0)
        dao.save(old)
        coEvery { goalsUseCase.fillOldGoals() } coAnswers {
            dao.save(old.copy(saved = 3.0, orderNum = 1))
        }

        val shown = store.goals.filterNotNull().first()

        shown.goals.single().saved shouldBe 3.0
        shown.accounts.single().balance shouldBe 100.0
        coVerify(exactly = 1) { goalsUseCase.fillOldGoals() }
    }

    @Test
    fun `a failed change can be tried again`(): Unit = runBlocking {
        val first = goal("First", 5.0, 1)
        dao.save(first)
        var retry: (() -> Unit)? = null

        store.change(first.id, { retry = it }) {
            if (!isBroken) {
                isBroken = true
                error("disk full")
            }
            it.plus(1.0)
        }
        dao.findAll().single().saved shouldBe 5.0

        retry!!.invoke()
        dao.findAll().single().saved shouldBe 6.0
    }

    private object Immediately : DispatchersProvider {
        override val main: CoroutineContext = Dispatchers.Unconfined
        override val io: CoroutineContext = Dispatchers.Unconfined
        override val default: CoroutineContext = Dispatchers.Unconfined
    }
}
