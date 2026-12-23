package com.ivy.planned

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.planned.edit.EditPlannedScreenUiTest
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class EditPlannedPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    private val appTheme = if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT

    @Test
    fun `new planned payment`() {
        snapshot(theme) { EditPlannedScreenUiTest(appTheme, isNew = true) }
    }

    @Test
    fun `edit planned payment`() {
        snapshot(theme) { EditPlannedScreenUiTest(appTheme, isNew = false) }
    }
}
