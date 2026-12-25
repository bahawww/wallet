package com.ivy.savingsgoals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.fake.FakeSavingsGoalDao
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.legacy.utils.format
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.CalcAccBalanceAct
import com.ivy.wallet.domain.action.viewmodel.home.ShouldHideBalanceAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SavingsGoalsViewModelTest {
    private val dao = FakeSavingsGoalDao()
    private val bank = account("Bank")
    private val wallet = account("Wallet")
    private val bitcoin = account("Bitcoin", currency = "BTC")
    private val dataObserver = DataObserver()
    private var bankBalance = "250"
    private var hideBalance = false
    private var today = LocalDate.of(2026, 1, 1)
    private lateinit var viewModel: SavingsGoalsViewModel

    @Before
    fun setup() {
        // The viewModel opens its scope when it is created. Without this it can take the Android
        // main looper that a screenshot test left behind, where nothing ever runs
        Dispatchers.setMain(Dispatchers.Unconfined)
        val accountRepository = mockk<AccountRepository>()
        coEvery { accountRepository.findAll() } returns listOf(bank, wallet, bitcoin)
        val balanceAct = mockk<CalcAccBalanceAct>()
        coEvery { balanceAct(any()) } answers {
            val account = firstArg<CalcAccBalanceAct.Input>().account
            val balance = when (account) {
                bank -> bankBalance
                wallet -> "40"
                else -> "0"
            }
            CalcAccBalanceAct.Output(account, BigDecimal(balance))
        }
        val hideBalanceAct = mockk<ShouldHideBalanceAct>()
        coEvery { hideBalanceAct(Unit) } answers { hideBalance }
        val timeProvider = mockk<TimeProvider>()
        every { timeProvider.localDateNow() } answers { today }
        viewModel = SavingsGoalsViewModel(
            goalDao = dao,
            goalWriter = dao,
            accountRepository = accountRepository,
            calcAccBalanceAct = balanceAct,
            shouldHideBalanceAct = hideBalanceAct,
            baseCurrencyAct = mockk { coEvery { this@mockk.invoke(Unit) } returns "IDR" },
            accountCreator = mockk(),
            timeProvider = timeProvider,
            dataObserver = dataObserver,
        )
    }

    @Test
    fun `the saved amount is the balance of the account`() {
        val deadline = LocalDate.of(2026, 3, 1)
        runBlocking { dao.save(goal(bank, deadline.toEpochDay())) }

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                val item = requireNotNull(state().goals).single()
                item.saved shouldBe 250.0
                item.currency shouldBe "IDR"
                item.deadline shouldBe deadline
                item.perMonth shouldBe 375.0
            }
        }
    }

    @Test
    fun `a goal that moves to another account leaves none behind`() {
        runBlocking { dao.save(goal(bank)) }

        viewModel.runLoadedTest { state ->
            viewModel.onEvent(SavingsGoalsEvent.Save(bank.id.value, goal(wallet)))

            eventually(5.seconds) {
                state().goals?.map { it.accountId } shouldBe listOf(wallet.id.value)
            }
            dao.findAll().map { it.accountId } shouldBe listOf(wallet.id.value)
        }
    }

    @Test
    fun `saving a goal twice on the same account keeps it`() {
        runBlocking { dao.save(goal(bank)) }

        viewModel.runLoadedTest { state ->
            val edited = goal(bank).copy(amount = 2_000.0)
            viewModel.onEvent(SavingsGoalsEvent.Save(bank.id.value, edited))
            viewModel.onEvent(SavingsGoalsEvent.Save(bank.id.value, edited))

            eventually(5.seconds) { state().goals?.single()?.target shouldBe 2_000.0 }
        }
    }

    @Test
    fun `a goal keeps the color and the icon it was saved with`() {
        val goal = goal(bank).copy(color = GoalPalette[4], icon = "travel")

        viewModel.runLoadedTest { state ->
            viewModel.onEvent(SavingsGoalsEvent.Save(previousAccountId = null, goal = goal))

            eventually(5.seconds) {
                val item = requireNotNull(state().goals).single()
                item.color shouldBe GoalPalette[4]
                item.icon shouldBe "travel"
            }
            dao.findAll() shouldBe listOf(goal)
        }
    }

    @Test
    fun `a goal without a color gets one that no other goal uses`() {
        runBlocking {
            dao.save(goal(bank).copy(name = "A"))
            dao.save(goal(wallet).copy(name = "B", color = GoalPalette[0]))
            // Not shown, so its color is free
            dao.save(goal(account("Gone")).copy(name = "C", color = GoalPalette[1]))
        }

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().goals?.map { it.color } shouldBe listOf(GoalPalette[1], GoalPalette[0])
            }
        }
    }

    @Test
    fun `a goal keeps the color it got when another goal is deleted`() {
        runBlocking {
            dao.save(goal(bank).copy(name = "A"))
            dao.save(goal(wallet).copy(name = "B"))
        }

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().goals?.map { it.color } shouldBe listOf(GoalPalette[0], GoalPalette[1])
            }

            viewModel.onEvent(SavingsGoalsEvent.Delete(bank.id.value))

            eventually(5.seconds) {
                state().goals?.map { it.color } shouldBe listOf(GoalPalette[1])
            }
        }
    }

    @Test
    fun `a goal of an account that is gone is not shown`() {
        runBlocking { dao.save(goal(account("Gone"))) }

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().goals?.size shouldBe 0 }
        }
    }

    @Test
    fun `a crypto goal is not rounded up to a whole coin`() {
        val deadline = LocalDate.of(2027, 1, 1).toEpochDay()
        runBlocking { dao.save(goal(bitcoin, deadline).copy(amount = 1.0)) }

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().goals?.single()?.perMonth shouldBe 0.08333334 }
        }
        // The smallest amount that can come out is not shown as zero
        0.00000001.format("BTC").last() shouldBe '1'
    }

    @Test
    fun `a goal is judged by today again when the app is resumed`() {
        runBlocking { dao.save(goal(bank, LocalDate.of(2026, 3, 1).toEpochDay())) }

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().goals?.single()?.perMonth shouldBe 375.0 }

            today = LocalDate.of(2026, 3, 2)
            viewModel.onEvent(SavingsGoalsEvent.Resume)

            eventually(5.seconds) {
                val item = requireNotNull(state().goals).single()
                item.perMonth shouldBe null
            }
        }
    }

    @Test
    fun `old balances are not shown when the screen is opened again`() {
        runBlocking { dao.save(goal(bank)) }
        val screens = Screens(viewModel)

        screens.runAsyncTest { state ->
            eventually(5.seconds) { state()?.goals?.single()?.saved shouldBe 250.0 }
            screens.first = false
            state()
            // An account is saved on another screen
            dataObserver.post(DataWriteEvent.SaveAccounts(emptyList()))
            delay(500.milliseconds) // room for a load that must not happen
            bankBalance = "900"
            hideBalance = true
            screens.shown.clear()
            screens.second = true

            eventually(5.seconds) { state()?.goals?.single()?.saved shouldBe 900.0 }
            screens.shown.filter { it.goals != null }.forEach {
                it.goals?.single()?.saved shouldBe 900.0
                it.hideBalance shouldBe true
            }
        }
    }

    @Test
    fun `a screen that leaves late does not empty the one that came back`() {
        runBlocking { dao.save(goal(bank)) }
        val screens = Screens(viewModel)

        screens.runAsyncTest { state ->
            eventually(5.seconds) { state()?.goals?.single()?.saved shouldBe 250.0 }
            screens.second = true
            state()
            screens.first = false
            state()?.goals?.size shouldBe 1

            bankBalance = "900"
            dataObserver.post(DataWriteEvent.SaveAccounts(emptyList()))

            eventually(5.seconds) { state()?.goals?.single()?.saved shouldBe 900.0 }
        }
    }

    /** The screen as it comes and goes, twice at once while one opening replaces another. */
    private class Screens(
        private val viewModel: SavingsGoalsViewModel,
    ) : ComposeViewModel<SavingsGoalsState?, Unit>() {
        var first by mutableStateOf(true)
        var second by mutableStateOf(false)
        val shown = CopyOnWriteArrayList<SavingsGoalsState>()

        @Composable
        override fun uiState(): SavingsGoalsState? {
            var state: SavingsGoalsState? = null
            if (first) state = viewModel.uiState()
            if (second) state = viewModel.uiState()
            state?.let(shown::add)
            return state
        }

        override fun onEvent(event: Unit): Unit = Unit
    }

    /**
     * A slow start of the first load could otherwise end during the test. On a phone it cannot
     * overwrite a later one, because both end on the main thread.
     */
    private fun SavingsGoalsViewModel.runLoadedTest(
        test: suspend (state: () -> SavingsGoalsState) -> Unit
    ) = runAsyncTest { state ->
        eventually(5.seconds) { state().goals shouldNotBe null }
        test(state)
    }

    private fun goal(account: Account, deadline: Long? = null) = SavingsGoalEntity(
        name = "Holiday",
        amount = 1_000.0,
        deadlineEpochDay = deadline,
        accountId = account.id.value,
    )

    private fun account(name: String, currency: String = "IDR") = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe(currency),
        color = ColorInt(0),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )
}
