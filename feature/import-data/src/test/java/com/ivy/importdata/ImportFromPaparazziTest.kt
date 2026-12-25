package com.ivy.importdata

import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.importdata.csvimport.flow.ImportFromUiTest
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class ImportFromPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    @Test
    fun `snapshot ImportFrom`() {
        snapshot(theme) {
            ImportFromUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `small screen with large text`() {
        // 360 dp wide, the narrowest screen that has to work
        paparazzi.unsafeUpdateConfig(
            deviceConfig = DeviceConfig.NEXUS_4.copy(screenWidth = 720, fontScale = 1.3f)
        )
        snapshot(theme) {
            ImportFromUiTest(theme == PaparazziTheme.Dark)
        }
    }
}
