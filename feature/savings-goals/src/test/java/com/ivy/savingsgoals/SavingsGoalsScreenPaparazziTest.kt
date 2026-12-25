package com.ivy.savingsgoals

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.TextFieldValue
import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import java.time.LocalDate
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class SavingsGoalsScreenPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    private val dark get() = theme == PaparazziTheme.Dark

    @Test
    fun `no goals`() {
        snapshot(theme) { SavingsGoalsScreenUiTest(dark, empty = true) }
    }

    @Test
    fun goals() {
        snapshot(theme) { SavingsGoalsScreenUiTest(dark) }
    }

    @Test
    fun `hidden balance`() {
        snapshot(theme) { SavingsGoalsScreenUiTest(dark, hideBalance = true) }
    }

    @Test
    fun `goals on a small screen with large text`() {
        smallScreen()
        snapshot(theme) { SavingsGoalsScreenUiTest(dark) }
    }

    // Paparazzi does not draw the window of a sheet, so the content is drawn on its own
    @Test
    fun form() {
        snapshot(theme) { Form() }
    }

    @Test
    fun `form on a small screen with large text`() {
        smallScreen()
        snapshot(theme) { Form() }
    }

    private fun smallScreen() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.NEXUS_4.copy(screenWidth = 720, fontScale = 1.3f))
    }

    @Composable
    private fun Form() {
        val account = Account(name = "Bank", color = 0xFF2456A6.toInt(), currency = "IDR")
        IvyWalletPreview(if (dark) Theme.DARK else Theme.LIGHT) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                // It scrolls in the sheet too
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    SavingsGoalForm(
                        name = TextFieldValue("New house"),
                        color = Color(GoalPalette[6]),
                        icon = "house",
                        accounts = persistentListOf(account),
                        account = account,
                        amount = 12_000_000.0,
                        currency = "IDR",
                        deadline = LocalDate.of(2099, 12, 31),
                        onNameChange = {},
                        onIconClick = {},
                        onColorChange = {},
                        onAccountChange = {},
                        onAddAccount = {},
                        onAmountClick = {},
                        onDeadlineChange = {},
                        onDelete = {}
                    )
                }
            }
        }
    }
}
