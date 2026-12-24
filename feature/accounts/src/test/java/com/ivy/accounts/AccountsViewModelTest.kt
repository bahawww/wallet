package com.ivy.accounts

import com.ivy.base.legacy.appContext
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.legacy.IvyWalletCtx
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.viewmodel.account.AccountDataAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.wallet.CalcWalletBalanceAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class AccountsViewModelTest {
    private val dataObserver = DataObserver()
    private val loads = AtomicInteger()
    private var currency = "IDR"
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
        coEvery { balanceAct(any()) } returns BigDecimal.ZERO
        viewModel = AccountsViewModel(
            context = mockk(relaxed = true),
            ivyContext = IvyWalletCtx(),
            sharedPrefs = mockk(relaxed = true),
            calcWalletBalanceAct = balanceAct,
            baseCurrencyAct = baseCurrencyAct,
            accountDataAct = accountDataAct,
            accountRepository = mockk { coEvery { findAll() } returns emptyList() },
            dataObserver = dataObserver,
            exchangeRatesRepository = mockk { every { findAll() } returns emptyFlow() },
            features = mockk(relaxed = true),
            timeProvider = DeviceTimeProvider(),
            timeConverter = TestTimeConverter(),
        )
    }

    @Test
    fun `a change of the accounts reloads the tab`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().baseCurrency shouldBe "IDR" }

            currency = "USD"
            dataObserver.post(DataWriteEvent.AllDataChange)

            eventually(5.seconds) { state().baseCurrency shouldBe "USD" }
        }
    }

    @Test
    fun `a tab that is not shown does not load after all data is deleted`() {
        runBlocking {
            dataObserver.post(DataWriteEvent.AllDataChange)
            delay(300.milliseconds)
        }

        loads.get() shouldBe 0
    }

    @Test
    fun `the accounts are loaded once before the tab is shown`() {
        runBlocking {
            viewModel.preload()
            viewModel.preload()
            eventually(5.seconds) { loads.get() shouldBe 1 }
            delay(300.milliseconds)
        }

        loads.get() shouldBe 1
    }
}
