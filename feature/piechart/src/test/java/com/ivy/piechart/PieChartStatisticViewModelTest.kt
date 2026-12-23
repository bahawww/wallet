package com.ivy.piechart

import android.content.Context
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.legacy.IvyWalletCtx
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.piechart.action.PieChartAct
import com.ivy.ui.testing.runAsyncTest
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import org.junit.Test

class PieChartStatisticViewModelTest {
    private val accountId = UUID.randomUUID()

    @Test
    fun `two quick taps on next month move two months`() {
        viewModel().run {
            runAsyncTest { state ->
                onEvent(PieChartStatisticEvent.OnStart(PieChartStatisticScreen(TransactionType.EXPENSE)))
                eventually(5.seconds) { state().totalAmount shouldBe 1.0 }
                val start = requireNotNull(state().period.month).monthValue

                onEvent(PieChartStatisticEvent.OnSelectNextMonth)
                delay(100)
                onEvent(PieChartStatisticEvent.OnSelectNextMonth)
                delay(1200)

                state().period.month?.monthValue shouldBe (start + 1) % 12 + 1
            }
        }
    }

    @Test
    fun `a chart without an account filter knows the accounts that it is of`() {
        viewModel().run {
            runAsyncTest { state ->
                onEvent(PieChartStatisticEvent.OnStart(PieChartStatisticScreen(TransactionType.EXPENSE)))

                eventually(5.seconds) { state().accountIdFilterList shouldBe listOf(accountId) }
            }
        }
    }

    private fun viewModel(): PieChartStatisticViewModel {
        appContext = mockk<Context>(relaxed = true)
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(
            theme = Theme.AUTO,
            currency = "USD",
            bufferAmount = 0.0,
            name = ""
        )
        val pieChartAct = mockk<PieChartAct>()
        coEvery { pieChartAct(any()) } coAnswers {
            delay(500)
            PieChartAct.Output(1.0, persistentListOf(), persistentListOf(accountId))
        }
        return PieChartStatisticViewModel(
            settingsDao = settingsDao,
            ivyContext = IvyWalletCtx(),
            pieChartAct = pieChartAct,
            timeProvider = mockk(relaxed = true),
            timeConverter = mockk(relaxed = true),
        )
    }
}
