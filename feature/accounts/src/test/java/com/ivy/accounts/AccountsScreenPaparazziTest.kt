package com.ivy.accounts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.design.system.sheet
import com.ivy.legacy.IvyWalletPreview
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import com.ivy.wallet.ui.theme.modal.ModalTitle
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class AccountsScreenPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    private val isDark = theme == PaparazziTheme.Dark

    @Test
    fun accounts() = snapshot(theme) { AccountsUiTest(isDark) }

    @Test
    fun `before the first transaction`() = snapshot(theme) { NewAccountsUiTest(isDark) }

    @Test
    fun `long texts on a small screen`() {
        smallScreen()
        snapshot(theme) { LongAccountsUiTest(isDark) }
    }

    @Test
    fun `sheet of the planned payments`() = sheet {
        ModalTitle(text = "Planned payments")
        DuePaymentsList(payments = previewDuePayments, baseCurrency = "IDR", onPayment = {})
    }

    @Test
    fun `sheet of the reserve`() = sheet {
        ModalTitle(text = "Reserve balance")
        ReserveForm(
            data = reserve(total = 12_450_000.0, currency = "IDR"),
            reserve = 1_000_000.0,
            onSelect = {},
            onOtherAmount = {}
        )
    }

    @Test
    fun `another reserve than the choices on a small screen`() {
        smallScreen()
        sheet {
            ModalTitle(text = "Reserve balance")
            ReserveForm(
                data = reserve(total = 9_999_999.0, currency = "USD"),
                reserve = 12_345_678.9,
                onSelect = {},
                onOtherAmount = {}
            )
        }
    }

    private fun reserve(total: Double, currency: String) = ReserveSheetData(
        reserve = 0.0,
        totalBalance = total,
        options = reserveOptions(total, currency),
        currency = currency
    )

    private fun smallScreen() = paparazzi.unsafeUpdateConfig(
        deviceConfig = DeviceConfig.NEXUS_4.copy(screenWidth = 720, fontScale = 1.3f)
    )

    /** Its content only: Paparazzi does not draw the window of a sheet. */
    private fun sheet(content: @Composable () -> Unit) = snapshot(theme) {
        IvyWalletPreview(theme = if (isDark) Theme.DARK else Theme.LIGHT) {
            Surface(color = MaterialTheme.colorScheme.sheet) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp)
                ) { content() }
            }
        }
    }
}
