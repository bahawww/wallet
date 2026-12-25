package com.ivy.transactions

import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class TransactionsPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    @Before
    fun setup() {
        // The strings and the numbers of the design
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        hideZeroDecimalsOfIdr = true
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6_PRO.copy(locale = "in"))
    }

    @After
    fun reset() {
        Locale.setDefault(Locale.US)
        hideZeroDecimalsOfIdr = false
    }

    @Test
    fun `snapshot Transactions Screen`() {
        snapshot(theme) {
            TransactionsUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `snapshot new account`() {
        snapshot(theme) {
            NewAccountUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `snapshot bar on a small screen`() {
        smallScreen()
        snapshot(theme) {
            TransactionsBarUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `snapshot category`() {
        snapshot(theme) {
            CategoryTransactionsUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `snapshot long texts on a small screen`() {
        smallScreen()
        snapshot(theme) {
            LongEmptyAccountUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `snapshot actions that do not fit next to each other`() {
        smallScreen(locale = "vi")
        snapshot(theme) {
            NewAccountUiTest(theme == PaparazziTheme.Dark)
        }
    }

    private fun smallScreen(locale: String = "in") = paparazzi.unsafeUpdateConfig(
        DeviceConfig.NEXUS_4.copy(
            screenWidth = 720,
            screenHeight = 2000,
            fontScale = 1.3f,
            locale = locale
        )
    )
}
