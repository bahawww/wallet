package com.ivy.savingsgoals

import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.fake.FakeSavingsGoalDao
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.CalcAccBalanceAct
import com.ivy.wallet.domain.action.viewmodel.home.ShouldHideBalanceAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SavingsGoalsViewModelTest {
    private val dao = FakeSavingsGoalDao()
    private val bank = account("Bank")
    private val wallet = account("Wallet")
    private lateinit var viewModel: SavingsGoalsViewModel

    @Before
    fun setup() {
        // The viewModel opens its scope when it is created. Without this it can take the Android
        // main looper that a screenshot test left behind, where nothing ever runs
        Dispatchers.setMain(Dispatchers.Unconfined)
        val accountRepository = mockk<AccountRepository>()
        coEvery { accountRepository.findAll() } returns listOf(bank, wallet)
        val balanceAct = mockk<CalcAccBalanceAct>()
        coEvery { balanceAct(any()) } answers {
            val account = firstArg<CalcAccBalanceAct.Input>().account
            CalcAccBalanceAct.Output(account, BigDecimal(if (account == bank) "250" else "40"))
        }
        val hideBalanceAct = mockk<ShouldHideBalanceAct>()
        coEvery { hideBalanceAct(Unit) } returns false
        val timeProvider = mockk<TimeProvider>()
        every { timeProvider.localDateNow() } returns LocalDate.of(2026, 1, 1)
        viewModel = SavingsGoalsViewModel(
            goalDao = dao,
            goalWriter = dao,
            accountRepository = accountRepository,
            calcAccBalanceAct = balanceAct,
            shouldHideBalanceAct = hideBalanceAct,
            baseCurrencyAct = mockk { coEvery { this@mockk.invoke(Unit) } returns "IDR" },
            accountCreator = mockk(),
            timeProvider = timeProvider,
            dataObserver = DataObserver(),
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

        viewModel.runAsyncTest { state ->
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

        viewModel.runAsyncTest { state ->
            val edited = goal(bank).copy(amount = 2_000.0)
            viewModel.onEvent(SavingsGoalsEvent.Save(bank.id.value, edited))
            viewModel.onEvent(SavingsGoalsEvent.Save(bank.id.value, edited))

            eventually(5.seconds) { state().goals?.single()?.target shouldBe 2_000.0 }
        }
    }

    @Test
    fun `a goal of an account that is gone is not shown`() {
        runBlocking { dao.save(goal(account("Gone"))) }

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().goals?.size shouldBe 0 }
        }
    }

    private fun goal(account: Account, deadline: Long? = null) = SavingsGoalEntity(
        name = "Holiday",
        amount = 1_000.0,
        deadlineEpochDay = deadline,
        accountId = account.id.value,
    )

    private fun account(name: String) = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe("IDR"),
        color = ColorInt(0),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )
}
