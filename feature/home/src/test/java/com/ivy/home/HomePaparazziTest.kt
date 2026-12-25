package com.ivy.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.appContext
import com.ivy.design.api.LocalTimeProvider
import com.ivy.home.customerjourney.CustomerJourneyCardsProvider
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.utils.dateNowLocal
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class HomePaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    @Before
    fun setup() {
        // The names of the months come from it
        appContext = paparazzi.context
        hideZeroDecimalsOfIdr = true
        mockkStatic(DateFunctions)
        every { dateNowLocal() } returns HomeFixture.Today
    }

    @After
    fun tearDown() {
        hideZeroDecimalsOfIdr = false
        unmockkStatic(DateFunctions)
    }

    @Test
    fun month() = home(HomeFixture.home())

    @Test
    fun `day that is read on the chart`() = home(HomeFixture.home(), heldPoint = 14)

    @Test
    fun empty() = home(HomeFixture.emptyHome())

    @Test
    fun `many accounts`() = home(HomeFixture.home(accounts = HomeFixture.sixAccounts()))

    @Test
    fun `long amounts`() = home(HomeFixture.longAmounts())

    @Test
    fun `small screen with large text`() {
        useSmallScreen()
        home(HomeFixture.home())
    }

    @Test
    fun `empty on a small screen with large text`() {
        useSmallScreen()
        home(HomeFixture.emptyHome())
    }

    @Test
    fun `overdue payment`() = home(HomeFixture.home(overdue = HomeFixture.Overdue))

    @Test
    fun `hidden balance and tip`() = home(
        HomeFixture.home().copy(
            hideBalance = true,
            customerJourneyCard = CustomerJourneyCardsProvider.PlannedPaymentCard
        )
    )

    @Test
    fun `scrolled until the total is in the bar`() = home(HomeFixture.home(), scrolledDp = 150)

    @Test
    fun `total in the bar of a small screen with large text`() {
        useSmallScreen()
        home(HomeFixture.longAmounts(), scrolledDp = 150)
    }

    @Test
    fun `scrolled past the panel`() = home(HomeFixture.home(), scrolledDp = 460)

    private fun home(state: HomeState, heldPoint: Int? = null, scrolledDp: Int = 0) {
        val listState = LazyListState(firstVisibleItemScrollOffset = (scrolledDp * PixelsPerDp).toInt())
        snapshot(theme) {
            IvyWalletPreview(theme = if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT) {
                CompositionLocalProvider(LocalTimeProvider provides HomeFixture.Clock) {
                    HomeUi(uiState = state, onEvent = {}, listState = listState, heldPoint = heldPoint)
                }
            }
        }
    }

    /** 360 dp wide */
    private fun useSmallScreen() = paparazzi.unsafeUpdateConfig(
        deviceConfig = DeviceConfig.PIXEL_6_PRO.copy(screenWidth = 1260, fontScale = 1.3f)
    )

    private companion object {
        const val DateFunctions = "com.ivy.legacy.utils.DateExtKt"
        const val PixelsPerDp = 3.5f
    }
}
