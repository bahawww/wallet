package com.ivy.trends

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.cash.paparazzi.DeviceConfig
import com.android.resources.Density
import com.android.resources.LayoutDirection
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.ui.R
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlinx.collections.immutable.toImmutableList
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val BalanceItem = 3

@RunWith(TestParameterInjector::class)
class TrendsPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    /** The size of the mockup. */
    private val phone = DeviceConfig.PIXEL_6_PRO.copy(
        screenWidth = 824,
        screenHeight = 1784,
        density = Density.XHIGH,
        xdpi = 320,
        ydpi = 320,
        locale = "in"
    )

    @Before
    fun setup() {
        Locale.setDefault(Locale.forLanguageTag("id"))
        hideZeroDecimalsOfIdr = true
        paparazzi.unsafeUpdateConfig(deviceConfig = phone)
    }

    @After
    fun tearDown() {
        Locale.setDefault(Locale.US)
        hideZeroDecimalsOfIdr = false
    }

    /** 360 dp wide. */
    private fun smallPhone() {
        paparazzi.unsafeUpdateConfig(
            deviceConfig = phone.copy(screenWidth = 720, screenHeight = 1560, fontScale = 1.3f)
        )
    }

    @Test
    fun days() {
        snapshot(theme) { Screen(charts()) }
    }

    @Test
    fun `a held day`() {
        snapshot(theme) { Screen(charts(), heldDay = 11) }
    }

    @Test
    fun `the first day held`() {
        snapshot(theme) { Screen(charts(), heldDay = 0) }
    }

    @Test
    fun `a month that is over`() {
        val november = spending(YearMonth.of(2026, 11), List(30) { 80_000.0 + it * 37 % 11 * 30_000 })
        snapshot(theme) {
            Screen(charts(spending = november), period = TimePeriod(month = Month(11, "November"), year = 2026))
        }
    }

    @Test
    fun `six months`() {
        snapshot(theme) { Screen(charts(), item = BalanceItem) }
    }

    @Test
    fun `a held month`() {
        snapshot(theme) { Screen(charts(), item = BalanceItem, heldMonth = 2) }
    }

    @Test
    fun `twelve months`() {
        snapshot(theme) { Screen(charts(TrendsRange.TwelveMonths), TrendsRange.TwelveMonths, item = BalanceItem) }
    }

    @Test
    fun `all months of many years`() {
        snapshot(theme) {
            Screen(charts(TrendsRange.All, years = true), TrendsRange.All, item = BalanceItem, heldMonth = 50)
        }
    }

    @Test
    fun `the first month of use`() {
        val history = History(
            months = months().map {
                if (it.month.monthValue == 12) it else it.copy(income = 0.0, expense = 0.0, balance = 0.0)
            },
            firstWithData = 11
        )
        snapshot(theme) { Screen(charts(history = history), item = BalanceItem) }
    }

    @Test
    fun `hidden amounts`() {
        snapshot(theme) { Screen(charts(hide = true), item = BalanceItem) }
    }

    @Test
    fun empty() {
        snapshot(theme) { Screen(TrendsContent.Empty("IDR")) }
    }

    @Test
    fun `days on a small screen with large text`() {
        smallPhone()
        snapshot(theme) { Screen(charts()) }
    }

    @Test
    fun `twelve months on a small screen with large text`() {
        smallPhone()
        snapshot(theme) { Screen(charts(TrendsRange.TwelveMonths), TrendsRange.TwelveMonths, item = BalanceItem + 1) }
    }

    @Test
    fun `right to left`() {
        paparazzi.unsafeUpdateConfig(
            deviceConfig = phone.copy(locale = "ar", layoutDirection = LayoutDirection.RTL)
        )
        snapshot(theme) { Screen(charts(), heldDay = 11) }
    }

    @Composable
    private fun Screen(
        content: TrendsContent,
        range: TrendsRange = TrendsRange.SixMonths,
        period: TimePeriod = TimePeriod(month = Month(12, "Desember"), year = 2026),
        item: Int = 0,
        heldDay: Int? = null,
        heldMonth: Int? = null,
    ) {
        IvyWalletPreview(if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT) {
            TrendsUi(
                state = TrendsState(period, range, content),
                pages = {
                    val names = listOf(R.string.categories, R.string.trends, R.string.reports)
                    ConnectedChoice(
                        options = names,
                        selected = R.string.trends,
                        onSelect = {},
                        label = { stringResource(it) }
                    )
                },
                onEvent = {},
                listState = rememberLazyListState(initialFirstVisibleItemIndex = item),
                heldDay = heldDay,
                heldMonth = heldMonth
            )
        }
    }

    private fun charts(
        range: TrendsRange = TrendsRange.SixMonths,
        spending: Spending = spending(YearMonth.of(2026, 12), DecemberDays),
        years: Boolean = false,
        hide: Boolean = false,
        history: History = History(if (years) manyYears() else months(), firstWithData = 0),
    ) = TrendsContent.Charts(
        spending = spending.toChart(),
        months = history.toChart(range, hideIncome = hide),
        currency = "IDR",
        hideBalance = hide,
    )

    private fun spending(month: YearMonth, amounts: List<Double>) = Spending(
        from = month.atDay(1),
        to = month.atEndOfMonth(),
        today = LocalDate.of(2026, 12, 24),
        total = amounts.sum(),
        days = amounts.mapIndexed { index, amount ->
            month.atDay(index + 1).let { DaySpending(it, it, amount) }
        }.toImmutableList(),
        count = month.lengthOfMonth()
    )

    private fun months(): List<MonthTrend> = MonthsOf2026.mapIndexed { index, (income, expense, balance) ->
        monthTrend(YearMonth.of(2026, index + 1), income, expense, balance)
    }

    private fun manyYears(): List<MonthTrend> {
        var balance = -20_000_000.0
        return List(100) { index ->
            val income = 5_000_000.0 + index * 40_000 + index % 5 * 300_000
            val expense = 4_300_000.0 + index * 36_000 + index % 7 * 450_000
            balance += income - expense
            monthTrend(YearMonth.of(2026, 12).minusMonths(99L - index), income, expense, balance)
        }
    }

    private fun monthTrend(month: YearMonth, income: Double, expense: Double, balance: Double) =
        MonthTrend(month, month.atDay(1), month.atEndOfMonth(), income, expense, balance)
}

private val DecemberDays = listOf(
    144_000, 46_000, 98_000, 100_000, 171_000, 261_000, 77_000, 145_000, 43_000, 378_000, 89_500, 503_000,
    331_000, 90_100, 409_000, 268_000, 49_000, 136_000, 153_000, 460_500, 32_000, 144_000, 86_400, 45_500
).map { it.toDouble() }

/** Income, expenses and the balance at the end of each month. */
private val MonthsOf2026 = listOf(
    Triple(5_500_000.0, 5_200_000.0, 760_000.0),
    Triple(5_500_000.0, 5_300_000.0, 960_000.0),
    Triple(5_500_000.0, 5_150_000.0, 1_310_000.0),
    Triple(5_500_000.0, 5_200_000.0, 1_610_000.0),
    Triple(5_500_000.0, 5_000_000.0, 2_110_000.0),
    Triple(5_500_000.0, 5_100_000.0, 2_510_000.0),
    Triple(6_000_000.0, 5_350_000.0, 3_160_000.0),
    Triple(6_000_000.0, 4_900_000.0, 4_260_000.0),
    Triple(6_000_000.0, 5_700_000.0, 4_560_000.0),
    Triple(6_000_000.0, 5_100_000.0, 5_460_000.0),
    Triple(6_000_000.0, 4_750_000.0, 6_710_000.0),
    Triple(10_000_000.0, 4_260_000.0, 12_450_000.0),
)
