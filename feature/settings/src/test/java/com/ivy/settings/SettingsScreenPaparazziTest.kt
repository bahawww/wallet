package com.ivy.settings

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class SettingsScreenPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    @Test
    fun `snapshot Settings Screen`() {
        snapshot(theme) {
            SettingsUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `snapshot Settings Screen with pure black`() {
        assumeTrue(theme == PaparazziTheme.Dark)
        snapshot(theme) {
            SettingsUiTest(isDark = true, amoledDark = true)
        }
    }

    @Test
    fun `snapshot Settings Screen with the automatic backup on`() {
        snapshot(theme) {
            SettingsUiTest(theme == PaparazziTheme.Dark, firstVisibleItem = 3)
        }
    }

    @Test
    fun `snapshot the lower part of Settings`() {
        snapshot(theme) {
            SettingsUiTest(theme == PaparazziTheme.Dark, firstVisibleItem = 4)
        }
    }

    @Test
    fun `Settings Screen on a small screen with large text`() {
        paparazzi.unsafeUpdateConfig(deviceConfig = smallWithLargeText)
        snapshot(theme) {
            SettingsUiTest(
                isDark = theme == PaparazziTheme.Dark,
                name = "Alexandra Konstantinopolska-Wielkopolska",
            )
        }
    }
}
