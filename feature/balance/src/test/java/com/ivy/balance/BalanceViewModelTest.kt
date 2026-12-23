package com.ivy.balance

import android.content.Context
import com.ivy.base.legacy.appContext
import com.ivy.legacy.IvyWalletCtx
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.wallet.CalcWalletBalanceAct
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import java.math.BigDecimal
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.junit.Before
import org.junit.Test

class BalanceViewModelTest {
    private val baseCurrencyAct = mockk<BaseCurrencyAct>()
    private lateinit var viewModel: BalanceViewModel

    @Before
    fun setup() {
        appContext = mockk<Context>(relaxed = true)
        coEvery { baseCurrencyAct(Unit) } returns "USD"
        val balanceAct = mockk<CalcWalletBalanceAct>()
        coEvery { balanceAct(any()) } returns BigDecimal.ZERO
        val plannedPaymentsLogic = mockk<PlannedPaymentsLogic>()
        coEvery { plannedPaymentsLogic.plannedPaymentsAmountFor(any()) } returns 10.0
        viewModel = BalanceViewModel(
            plannedPaymentsLogic = plannedPaymentsLogic,
            ivyContext = IvyWalletCtx(),
            baseCurrencyAct = baseCurrencyAct,
            calcWalletBalanceAct = balanceAct,
            timeProvider = mockk(relaxed = true),
            timeConverter = mockk(relaxed = true),
        )
    }

    @Test
    fun `moving to another month does not multiply the planned amount`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().plannedPaymentsAmount shouldBe 10.0 }
            val start = state().period
            viewModel.onEvent(BalanceEvent.OnNextMonth)

            eventually(5.seconds) { (state().period == start) shouldBe false }
            delay(300)
            state().plannedPaymentsAmount shouldBe 10.0
        }
    }

    @Test
    fun `two quick taps on next month move two months`() {
        coEvery { baseCurrencyAct(Unit) } coAnswers {
            delay(200)
            "USD"
        }
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().plannedPaymentsAmount shouldBe 10.0 }
            val start = requireNotNull(state().period.month).monthValue

            viewModel.onEvent(BalanceEvent.OnNextMonth)
            viewModel.onEvent(BalanceEvent.OnNextMonth)

            eventually(5.seconds) {
                state().plannedPaymentsAmount shouldBe 10.0
                state().period.month?.monthValue shouldBe (start + 1) % 12 + 1
            }
        }
    }
}
