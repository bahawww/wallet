package com.ivy.transactions

import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class TransactionsPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    @Test
    fun `snapshot Transactions Screen`() {
        snapshot(theme) {
            TransactionsUiTest(theme == PaparazziTheme.Dark)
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
        paparazzi.unsafeUpdateConfig(
            deviceConfig = DeviceConfig.NEXUS_4.copy(fontScale = 1.3f)
        )
        snapshot(theme) {
            LongEmptyAccountUiTest(theme == PaparazziTheme.Dark)
        }
    }
}
