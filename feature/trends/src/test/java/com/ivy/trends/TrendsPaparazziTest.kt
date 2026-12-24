package com.ivy.trends

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.legacy.IvyWalletPreview
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

@RunWith(TestParameterInjector::class)
class TrendsPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    @Test
    fun `six months`() {
        snapshot(theme) { Screen(chart()) }
    }

    @Test
    fun `all months`() {
        snapshot(theme) { Screen(chart(count = 24), TrendsRange.All) }
    }

    @Test
    fun `data in one month`() {
        snapshot(theme) { Screen(chart(withData = 1)) }
    }

    @Test
    fun empty() {
        snapshot(theme) { Screen(TrendsContent.Empty) }
    }

    @Test
    fun `hidden balance`() {
        snapshot(theme) { Screen(chart(hideBalance = true)) }
    }

    @Test
    fun `hidden income`() {
        snapshot(theme) { Screen(chart(hideIncome = true)) }
    }

    @Test
    fun `twelve months on a small screen with large text`() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.NEXUS_4.copy(fontScale = 1.3f))
        snapshot(theme) { Screen(chart(count = 12), TrendsRange.TwelveMonths) }
    }

    @Composable
    private fun Screen(content: TrendsContent, range: TrendsRange = TrendsRange.SixMonths) {
        IvyWalletPreview(if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT) {
            TrendsUi(state = TrendsState(range, content), onEvent = {})
        }
    }

    private fun chart(
        count: Int = 6,
        withData: Int = count,
        hideBalance: Boolean = false,
        hideIncome: Boolean = false,
    ) = TrendsContent.Chart(
        months = months(count, withData),
        selected = count - 1,
        averageExpense = 6_450_000.0,
        currency = "IDR",
        hideBalance = hideBalance,
        hideIncome = hideIncome,
    )

    private fun months(count: Int, withData: Int): ImmutableList<MonthTrend> {
        var balance = 0.0
        return List(count) { index ->
            val month = YearMonth.of(2026, 12).minusMonths((count - 1 - index).toLong())
            val data = index >= count - withData
            val income = if (data) 9_000_000.0 + index % 3 * 1_500_000 else 0.0
            val expense = if (data) 5_000_000.0 + index % 4 * 1_200_000 else 0.0
            balance += income - expense
            MonthTrend(month, month.atDay(1), month.atEndOfMonth(), income, expense, balance)
        }.toImmutableList()
    }
}
