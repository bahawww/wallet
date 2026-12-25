package com.ivy.accounts

import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.appContext
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.domain.action.settings.UpdateSettingsAct
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.wallet.domain.action.viewmodel.account.AccountDataAct
import com.ivy.wallet.domain.action.wallet.CalcWalletBalanceAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountsViewModelTest {
    private val dataObserver = DataObserver()
    private val loads = AtomicInteger()
    private var currency = "IDR"
    private var due = DuePayments(payments = persistentListOf(), change = 0.0)
    private var settings =
        SettingsEntity(theme = Theme.LIGHT, currency = "IDR", bufferAmount = 0.0, name = "")
    private lateinit var viewModel: AccountsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        // The default names of the months come from the resources
        appContext = mockk(relaxed = true)
        val baseCurrencyAct = mockk<BaseCurrencyAct>()
        coEvery { baseCurrencyAct(Unit) } answers {
            loads.incrementAndGet()
            currency
        }
        val accountDataAct = mockk<AccountDataAct>()
        coEvery { accountDataAct(any()) } returns persistentListOf()
        val balanceAct = mockk<CalcWalletBalanceAct>()
        coEvery { balanceAct(any()) } returns 1_000.toBigDecimal()
        val duePaymentsAct = mockk<DuePaymentsAct>()
        coEvery { duePaymentsAct(any(), any()) } answers { due }
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } answers { settings }
        val writeSettingsDao = mockk<WriteSettingsDao>()
        coEvery { writeSettingsDao.save(any()) } answers { settings = firstArg() }
        viewModel = AccountsViewModel(
            context = mockk(relaxed = true),
            ivyContext = IvyWalletCtx(),
            calcWalletBalanceAct = balanceAct,
            baseCurrencyAct = baseCurrencyAct,
            accountDataAct = accountDataAct,
            duePaymentsAct = duePaymentsAct,
            hasTrnsAct = mockk { coEvery { this@mockk(Unit) } returns true },
            settingsAct = SettingsAct(settingsDao),
            updateSettingsAct = UpdateSettingsAct(writeSettingsDao),
            accountCreator = mockk(),
            accountRepository = mockk { coEvery { findAll() } returns emptyList() },
            dataObserver = dataObserver,
            exchangeRatesRepository = mockk { every { findAll() } returns emptyFlow() },
            features = mockk(relaxed = true),
            timeProvider = DeviceTimeProvider(),
            timeConverter = TestTimeConverter(),
        )
    }

    @Test
    fun `a change of the accounts reloads the screen`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().baseCurrency shouldBe "IDR" }

            currency = "USD"
            dataObserver.post(DataWriteEvent.AllDataChange)

            eventually(5.seconds) { state().baseCurrency shouldBe "USD" }
        }
    }

    @Test
    fun `a screen that is not shown does not load after all data is deleted`() {
        runBlocking {
            dataObserver.post(DataWriteEvent.AllDataChange)
            delay(300.milliseconds)
        }

        loads.get() shouldBe 0
    }

    @Test
    fun `the planned payments leave the total`() {
        due = DuePayments(payments = previewDuePayments, change = -300.0)

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().duePayments shouldBe previewDuePayments }

            state().totalBalance shouldBe 1_000.0
            state().balanceAfterDuePayments shouldBe 700.0
        }
    }

    @Test
    fun `a new reserve is saved`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(AccountsEvent.SetReserve(250.0))

            state().reserve shouldBe 250.0
            eventually(5.seconds) { settings.bufferAmount shouldBe 250.0 }
        }
    }
}
