package com.ivy.legacy.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.design.l0_system.Blue2
import com.ivy.design.l0_system.Green
import com.ivy.design.l0_system.Orange
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.ui.theme.components.CurrencyPicker
import com.ivy.wallet.ui.theme.components.ReorderList
import com.ivy.wallet.ui.theme.modal.BufferForm
import com.ivy.wallet.ui.theme.modal.DayGrid
import com.ivy.wallet.ui.theme.modal.ModalTitle
import com.ivy.wallet.ui.theme.modal.edit.AccountForm
import com.ivy.wallet.ui.theme.modal.edit.CategoryForm
import org.junit.Test
import org.junit.runner.RunWith

/** The content of the sheets: Paparazzi does not draw the window of a sheet. */
@RunWith(TestParameterInjector::class)
class SheetsPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    @Test
    fun category() = sheet {
        CategoryForm(
            title = "Edit category",
            name = TextFieldValue("Groceries"),
            color = Green,
            icon = "groceries",
            autoFocusKeyboard = false,
            onNameChange = {},
            onColorChange = {},
            onIconChange = {},
            onShowAllIcons = {}
        )
    }

    @Test
    fun account() = sheet {
        AccountForm(
            title = "Edit account",
            name = TextFieldValue("Bank"),
            color = Blue2,
            icon = "bank",
            currencyCode = "IDR",
            balance = 9_999_999_999_999.0,
            includeInBalance = true,
            autoFocusKeyboard = false,
            onNameChange = {},
            onColorChange = {},
            onIconChange = {},
            onIncludeInBalanceChange = {},
            onCurrencyClick = {},
            onBalanceClick = {},
            onShowAllIcons = {}
        )
    }

    @Test
    fun currency() = sheet {
        ModalTitle(text = "Select currency")
        CurrencyPicker(
            selected = requireNotNull(IvyCurrency.fromCode("IDR")),
            onSelect = {},
            rowColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }

    @Test
    fun `start day and savings goal`() = sheet {
        ModalTitle(text = "Select start date of month")
        DayGrid(selectedDay = 25, onSelect = {})
        ModalTitle(text = "Savings goal")
        BufferForm(
            buffer = 1_000_000.0,
            balance = 4_250_000.0,
            currency = "IDR",
            hideBalance = false,
            onAmountClick = {}
        )
    }

    @Test
    fun reorder() = sheet {
        ModalTitle(text = "Reorder")
        ReorderList(
            items = listOf("Groceries", "Transport", "A very long category name for a row")
                .withIndex().toList(),
            onMove = { _, _ -> }
        ) { _, name ->
            CategoryIcon(iconName = "groceries", color = Orange)
            Text(modifier = Modifier.padding(start = 16.dp), text = name)
        }
    }

    private fun sheet(content: @Composable ColumnScope.() -> Unit) = snapshot(theme) {
        IvyWalletPreview(
            theme = if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT
        ) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 64.dp),
                    content = content
                )
            }
        }
    }
}
