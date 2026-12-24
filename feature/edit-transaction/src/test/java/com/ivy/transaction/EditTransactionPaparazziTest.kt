package com.ivy.transaction

import app.cash.paparazzi.DeviceConfig
import com.android.resources.ScreenOrientation
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class EditTransactionPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    private val appTheme = if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT

    @Test
    fun `new expense`() {
        snapshot(theme) {
            EditTransactionScreenUiTest(appTheme)
        }
    }

    @Test
    fun `new expense with fee`() {
        snapshot(theme) {
            EditTransactionScreenUiTest(appTheme, amount = 50_000.0, fee = 2_500.0)
        }
    }

    @Test
    fun `new transfer`() {
        snapshot(theme) {
            EditTransactionScreenUiTest(appTheme, TransactionType.TRANSFER)
        }
    }

    @Test
    fun `edit transfer`() {
        snapshot(theme) {
            EditTransactionScreenUiTest(appTheme, TransactionType.TRANSFER, isNew = false)
        }
    }

    @Test
    fun `edit transfer with fee`() {
        snapshot(theme) {
            EditTransactionScreenUiTest(
                theme = appTheme,
                type = TransactionType.TRANSFER,
                isNew = false,
                amount = 500_000.0,
                fee = 2_500.0
            )
        }
    }

    @Test
    fun `edit fee`() {
        snapshot(theme) {
            EditTransactionScreenUiTest(
                theme = appTheme,
                isNew = false,
                amount = 2_500.0,
                isFee = true
            )
        }
    }

    @Test
    fun `edit income`() {
        snapshot(theme) {
            EditTransactionScreenUiTest(appTheme, TransactionType.INCOME, isNew = false)
        }
    }

    @Test
    fun `new expense on a small screen with large text`() {
        paparazzi.unsafeUpdateConfig(SMALL.copy(fontScale = 1.3f))
        snapshot(theme) {
            EditTransactionScreenUiTest(appTheme)
        }
    }

    /** 360 x 720 dp. The keypad covers a part of the date here: both need 745 dp. */
    @Test
    fun `new expense on a short screen`() {
        paparazzi.unsafeUpdateConfig(SMALL.copy(screenHeight = 2160))
        snapshot(theme) {
            EditTransactionScreenUiTest(appTheme)
        }
    }

    /** 360 x 760 dp, close to the lowest screen that shows the date above the keypad. */
    @Test
    fun `new expense on a compact screen`() {
        paparazzi.unsafeUpdateConfig(SMALL.copy(screenHeight = 2280))
        snapshot(theme) {
            EditTransactionScreenUiTest(appTheme)
        }
    }

    @Test
    fun `new expense in landscape`() {
        paparazzi.unsafeUpdateConfig(
            SMALL.copy(
                screenWidth = SMALL.screenHeight,
                screenHeight = SMALL.screenWidth,
                orientation = ScreenOrientation.LANDSCAPE
            )
        )
        snapshot(theme) {
            EditTransactionScreenUiTest(appTheme)
        }
    }

    private companion object {
        /** 360 x 640 dp */
        val SMALL = DeviceConfig.NEXUS_5.copy(screenWidth = 1080, screenHeight = 1920)
    }
}
