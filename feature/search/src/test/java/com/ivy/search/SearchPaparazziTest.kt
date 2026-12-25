package com.ivy.search

import app.cash.paparazzi.DeviceConfig
import com.android.resources.Density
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
class SearchPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    @Before
    fun setup() {
        Locale.setDefault(Locale("in", "ID"))
        paparazzi.unsafeUpdateConfig(Phone)
        hideZeroDecimalsOfIdr = true
    }

    @After
    fun tearDown() {
        hideZeroDecimalsOfIdr = false
    }

    @Test
    fun `snapshot Search Screen`() {
        snapshot(theme) {
            SearchUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `snapshot results`() {
        snapshot(theme) {
            SearchResultsUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `snapshot no match`() {
        snapshot(theme) {
            SearchNoMatchUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `snapshot results on a small screen`() {
        paparazzi.unsafeUpdateConfig(
            Phone.copy(screenWidth = 720, screenHeight = 1560, fontScale = 1.3f)
        )
        snapshot(theme) {
            SearchResultsUiTest(theme == PaparazziTheme.Dark)
        }
    }

    private companion object {
        /** The size of the mockup. */
        val Phone = DeviceConfig.PIXEL_6_PRO.copy(
            screenWidth = 824,
            screenHeight = 1784,
            density = Density.XHIGH,
            xdpi = 320,
            ydpi = 320,
            locale = "in",
            softButtons = false
        )
    }
}
