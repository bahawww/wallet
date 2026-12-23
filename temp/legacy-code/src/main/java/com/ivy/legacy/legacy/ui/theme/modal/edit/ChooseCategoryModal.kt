package com.ivy.wallet.ui.theme.modal.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.ui.component.edit.ActionTile
import com.ivy.legacy.ui.component.edit.CategoryTile
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalTitle
import java.util.UUID

/** All categories at once, for when the strip of the edit screen is too long to scroll. */
@Composable
fun BoxWithConstraintsScope.ChooseCategoryModal(
    visible: Boolean,
    initialCategory: Category?,
    categories: List<Category>,
    showCategoryModal: (Category?) -> Unit,
    onCategoryChanged: (Category?) -> Unit,
    dismiss: () -> Unit
) {
    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {},
        scrollState = null
    ) {
        ModalTitle(text = stringResource(R.string.choose_category))
        Spacer(Modifier.height(16.dp))
        CategoryGrid(
            categories = categories,
            selected = initialCategory,
            onSelect = {
                onCategoryChanged(it)
                if (it != null) dismiss()
            },
            onEdit = showCategoryModal,
            onAdd = { showCategoryModal(null) }
        )
    }
}

@Composable
internal fun CategoryGrid(
    categories: List<Category>,
    selected: Category?,
    onSelect: (Category?) -> Unit,
    onEdit: (Category) -> Unit,
    onAdd: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(80.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(categories, key = { it.id.value }) { category ->
            CategoryTile(
                category = category,
                isSelected = category.id == selected?.id,
                onClick = { onSelect(category.takeIf { it.id != selected?.id }) },
                onLongClick = { onEdit(category) }
            )
        }
        item(key = "add") {
            ActionTile(
                label = stringResource(R.string.add_new),
                icon = R.drawable.ic_plus,
                onClick = onAdd
            )
        }
    }
}

@Preview
@Composable
private fun PreviewChooseCategoryModal() {
    IvyWalletPreview {
        val categories = mutableListOf(
            Category(
                name = NotBlankTrimmedString.unsafe("Test"),
                color = ColorInt(Color.Blue.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            ),
            Category(
                name = NotBlankTrimmedString.unsafe("Second"),
                color = ColorInt(Color.Magenta.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            ),
            Category(
                name = NotBlankTrimmedString.unsafe("Third"),
                color = ColorInt(Color.Cyan.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            ),
        )

        ChooseCategoryModal(
            visible = true,
            initialCategory = categories.first(),
            categories = categories,
            showCategoryModal = { },
            onCategoryChanged = { }
        ) {
        }
    }
}
