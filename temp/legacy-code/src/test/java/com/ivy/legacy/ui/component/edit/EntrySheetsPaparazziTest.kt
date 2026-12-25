package com.ivy.legacy.ui.component.edit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.ui.component.OptionChip
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import com.ivy.wallet.ui.theme.modal.edit.AmountForm
import java.util.UUID
import org.junit.Test
import org.junit.runner.RunWith

/** The content of the sheets: Paparazzi does not draw the window of a sheet. */
@RunWith(TestParameterInjector::class)
class EntrySheetsPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    @Test
    fun accounts() = sheet {
        val accounts = listOf("BCA", "Dana darurat", "GoPay", "Tunai").map { Account(name = it, color = 0) }
        AccountOptions(
            title = "Ke",
            accounts = accounts,
            selected = accounts[2],
            onSelect = {},
            onAdd = {},
            onOther = {}
        )
    }

    @Test
    fun categories() = sheet {
        val categories = listOf("Makan" to "restaurant", "Belanja" to "shopping", "Tagihan" to "bills")
            .map { (name, icon) ->
                Category(
                    name = NotBlankTrimmedString.unsafe(name),
                    color = ColorInt(0),
                    icon = IconAsset.unsafe(icon),
                    id = CategoryId(UUID.nameUUIDFromBytes(name.toByteArray())),
                    orderNum = 0.0,
                )
            }
        CategoryOptions(
            categories = categories,
            selected = categories.first(),
            onSelect = {},
            onEdit = {},
            onAdd = {}
        )
    }

    @Test
    fun `name and delete`() = sheet {
        NameForm(
            name = TextFieldValue("Warung"),
            suggestions = setOf("Warung Bu Sri", "Warung Tegal", "Warung kopi"),
            onNameChange = {},
            onSuggestion = {},
            onDone = {}
        )
        DeleteQuestion(name = "Warung Bu Sri", description = null)
        Column(Modifier.padding(16.dp)) { ConfirmDelete {} }
        DeleteQuestion(
            name = "Cicilan rumah Bank Tabungan Negara",
            description = "Deleting this planned payment will also delete all associated upcoming payments."
        )
    }

    @Test
    fun amount() = sheet {
        AmountForm(
            entry = rememberAmountEntry(replacesAmount = true),
            amount = 28_000.0,
            currency = "IDR",
            label = "Jumlah",
            header = {
                TypeChoice(
                    type = TransactionType.EXPENSE,
                    types = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER),
                    onTypeChange = {}
                )
            },
            shortcuts = { OptionChip(text = "Add fee", isSelected = false, onClick = {}) },
            spaceAboveAmount = 16.dp
        )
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
