package com.ivy.budgets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.data.model.IntervalType
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class BudgetScreenPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    @Test
    fun `snapshot budgetScreen composable`() {
        snapshot(theme) {
            BudgetScreenUiTest(theme == PaparazziTheme.Dark)
        }
    }

    @Test
    fun `monthly and weekly budgets`() {
        snapshot(theme) {
            BudgetScreenUiTest(theme == PaparazziTheme.Dark, mixedPeriods = true)
        }
    }

    // Paparazzi does not draw the window of a sheet, so the fields are drawn on their own
    @Test
    fun `period in the sheet`() {
        snapshot(theme) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(modifier = Modifier.padding(vertical = 24.dp)) {
                    BudgetPeriodFields(
                        period = IntervalType.MONTH,
                        rollover = false,
                        onPeriodChange = {},
                        onRolloverChange = {}
                    )
                    Spacer(Modifier.height(24.dp))
                    BudgetPeriodFields(
                        period = IntervalType.WEEK,
                        rollover = true,
                        onPeriodChange = {},
                        onRolloverChange = {}
                    )
                }
            }
        }
    }

    @Test
    fun `no budgets`() {
        snapshot(theme) {
            BudgetScreenUiTest(theme == PaparazziTheme.Dark, empty = true)
        }
    }

    @Test
    fun `small screen with large text`() {
        // 360 dp wide, the narrowest screen that has to work
        paparazzi.unsafeUpdateConfig(
            deviceConfig = DeviceConfig.NEXUS_4.copy(screenWidth = 720, fontScale = 1.3f)
        )
        snapshot(theme) {
            BudgetScreenUiTest(theme == PaparazziTheme.Dark, mixedPeriods = true)
        }
    }
}
