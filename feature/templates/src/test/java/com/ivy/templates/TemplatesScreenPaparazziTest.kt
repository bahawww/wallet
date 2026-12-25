package com.ivy.templates

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class TemplatesScreenPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {
    private val dark get() = theme == PaparazziTheme.Dark

    @Test
    fun `no templates`() {
        snapshot(theme) { TemplatesScreenUiTest(dark, empty = true) }
    }

    @Test
    fun templates() {
        snapshot(theme) { TemplatesScreenUiTest(dark) }
    }

    @Test
    fun `templates on a small screen with large text`() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.NEXUS_4.copy(screenWidth = 720, fontScale = 1.3f))
        snapshot(theme) { TemplatesScreenUiTest(dark) }
    }

    // Paparazzi does not draw the window of a sheet, so the content is drawn on its own
    @Test
    fun form() {
        val bank = Account(name = "BCA", color = 0xFF2456A6.toInt(), currency = "IDR")
        val wise = Account(name = "Wise", color = 0xFF2E7D32.toInt(), currency = "USD")
        val draft = TemplateDraft(
            entity = TransactionTemplateEntity(
                title = "Kirim uang",
                type = TransactionType.TRANSFER,
                amount = 1_000_000.0,
                accountId = bank.id,
                toAccountId = wise.id,
                toAmount = 61.0,
                id = UUID.randomUUID(),
            ),
            account = bank,
            toAccount = wise,
            category = null,
        )
        snapshot(theme) {
            IvyWalletPreview(if (dark) Theme.DARK else Theme.LIGHT) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TemplateForm(
                            draft = draft,
                            accounts = persistentListOf(bank, wise),
                            currency = "IDR",
                            toCurrency = "USD",
                            onChange = {},
                            onAddAccount = {},
                            onAmountClick = {},
                            onReceivedClick = {},
                            onCategoryClick = {},
                            onDelete = {}
                        )
                    }
                }
            }
        }
    }
}
