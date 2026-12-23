package com.ivy.legacy.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.IntervalType
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.legacy.IvyWalletPreview
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import com.ivy.wallet.ui.theme.modal.RecurringRuleFields
import com.ivy.wallet.ui.theme.modal.edit.CategoryGrid
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.util.UUID

@RunWith(TestParameterInjector::class)
class EditSheetsPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    @Test
    fun `recurrence and categories`() {
        val categories = List(9) {
            Category(
                name = NotBlankTrimmedString.unsafe("Category $it"),
                color = ColorInt(if (it % 2 == 0) 0xFF12B886.toInt() else 0xFF3D5AFE.toInt()),
                icon = null,
                id = CategoryId(UUID(0, it.toLong())),
                orderNum = 0.0,
            )
        }
        snapshot(theme) {
            IvyWalletPreview(if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(verticalArrangement = Arrangement.spacedBy(48.dp)) {
                        RecurringRuleFields(
                            startDate = LocalDateTime.of(2027, 1, 5, 12, 0),
                            oneTime = false,
                            intervalN = "2",
                            intervalType = IntervalType.WEEK,
                            onOneTimeChange = {},
                            onPickDate = {},
                            onIntervalNChange = {},
                            onIntervalTypeChange = {}
                        )
                        CategoryGrid(
                            categories = categories,
                            selected = categories[1],
                            onSelect = {},
                            onEdit = {},
                            onAdd = {}
                        )
                    }
                }
            }
        }
    }
}
