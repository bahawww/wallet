package com.ivy.settings

import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class MoreTabPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    @Test
    fun `snapshot More tab`() {
        snapshot(theme) {
            MoreTabUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `More tab on a small screen with large text`() {
        paparazzi.unsafeUpdateConfig(deviceConfig = smallWithLargeText)
        snapshot(theme) {
            MoreTabUiTest(theme == PaparazziTheme.Dark)
        }
    }
}

/** 360 dp wide, the narrowest screen that has to work. */
internal val smallWithLargeText = DeviceConfig.NEXUS_4.copy(screenWidth = 720, fontScale = 1.3f)
