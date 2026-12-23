package com.ivy.planned.list

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class PlannedPaymentsPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    @Test
    fun `snapshot planned payments`() {
        snapshot(theme) {
            PlannedPaymentsUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `snapshot empty`() {
        snapshot(theme) {
            PlannedPaymentsEmptyUiTest(theme == PaparazziTheme.Dark)
        }
    }
}
