package com.ivy.accounts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.design.system.sheet
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.ui.R
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import com.ivy.wallet.ui.theme.modal.ModalTitle
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class AccountsScreenPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    private val isDark = theme == PaparazziTheme.Dark

    @Before
    fun setup() {
        // The strings and the numbers of the design
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        hideZeroDecimalsOfIdr = true
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6_PRO.copy(locale = "in"))
    }

    @After
    fun reset() {
        Locale.setDefault(Locale.US)
        hideZeroDecimalsOfIdr = false
    }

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
        ModalTitle(text = stringResource(R.string.planned_payments))
        DuePaymentsList(payments = previewDuePayments, baseCurrency = "IDR", onPayment = {})
    }

    @Test
    fun `sheet of the reserve`() = sheet {
        ModalTitle(text = stringResource(R.string.reserve_balance))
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
            ModalTitle(text = stringResource(R.string.reserve_balance))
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
        DeviceConfig.NEXUS_4.copy(
            screenWidth = 720,
            screenHeight = 2400,
            fontScale = 1.3f,
            locale = "in"
        )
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
