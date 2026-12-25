package com.ivy.wallet.ui.theme.modal.edit

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import arrow.core.raise.either
import com.ivy.data.model.Category
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.l0_system.Green
import com.ivy.domain.legacy.ui.IvyColorPicker
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.utils.isNotNullOrBlank
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.ui.R
import com.ivy.wallet.domain.deprecated.logic.model.CreateCategoryData
import com.ivy.wallet.ui.theme.modal.ChooseIconModal
import com.ivy.wallet.ui.theme.modal.InlineIconPicker
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalAddSave
import com.ivy.wallet.ui.theme.modal.ModalDelete
import com.ivy.wallet.ui.theme.modal.ModalTitle
import java.util.UUID

data class CategoryModalData(
    val category: Category?,
    val id: UUID = UUID.randomUUID(),
    val autoFocusKeyboard: Boolean = true,
)

@Composable
fun BoxWithConstraintsScope.CategoryModal(
    modal: CategoryModalData?,
    onCreateCategory: (CreateCategoryData) -> Unit,
    onEditCategory: (Category) -> Unit,
    onDelete: (() -> Unit)? = null,
    dismiss: () -> Unit,
) {
    val shown = rememberLastShown(modal)
    val initialCategory = shown?.category
    var name by remember(shown) {
        mutableStateOf(selectEndTextFieldValue(initialCategory?.name?.value))
    }
    var color by remember(shown) {
        mutableStateOf(initialCategory?.color?.let { Color(it.value) } ?: Green)
    }
    var icon by remember(shown) {
        mutableStateOf(initialCategory?.icon?.id)
    }
    var chooseIconModalVisible by remember(shown) {
        mutableStateOf(false)
    }

    IvyModal(
        visible = modal != null,
        dismiss = dismiss,
        SecondaryActions = onDelete?.let {
            {
                ModalDelete {
                    dismiss()
                    it()
                }
            }
        },
        PrimaryAction = {
            ModalAddSave(
                item = initialCategory,
                enabled = modal != null && name.text.isNotNullOrBlank()
            ) {
                if (initialCategory != null) {
                    val updatedCategory = either {
                        initialCategory.copy(
                            name = NotBlankTrimmedString.from(name.text.trim()).bind(),
                            color = ColorInt(color.toArgb()),
                            icon = icon?.let(IconAsset::unsafe)
                        )
                    }.getOrNull()

                    if (updatedCategory != null) {
                        onEditCategory(updatedCategory)
                    }
                } else {
                    onCreateCategory(
                        CreateCategoryData(
                            name = name.text.trim(),
                            color = color,
                            icon = icon
                        )
                    )
                }

                dismiss()
            }
        }
    ) {
        CategoryForm(
            title = stringResource(
                if (initialCategory != null) R.string.edit_category else R.string.create_category
            ),
            name = name,
            color = color,
            icon = icon,
            autoFocusKeyboard = shown?.autoFocusKeyboard ?: true,
            onNameChange = { name = it },
            onColorChange = { color = it },
            onIconChange = { icon = it },
            onShowAllIcons = { chooseIconModalVisible = true }
        )
    }

    ChooseIconModal(
        visible = chooseIconModalVisible,
        initialIcon = icon ?: "category",
        color = color,
        dismiss = { chooseIconModalVisible = false }
    ) {
        icon = it
    }
}

@Composable
internal fun ColumnScope.CategoryForm(
    title: String,
    name: TextFieldValue,
    color: Color,
    icon: String?,
    autoFocusKeyboard: Boolean,
    onNameChange: (TextFieldValue) -> Unit,
    onColorChange: (Color) -> Unit,
    onIconChange: (String) -> Unit,
    onShowAllIcons: () -> Unit
) {
    ModalTitle(text = title)
    ItemPreviewAndName(
        hint = stringResource(R.string.category_name),
        defaultIcon = R.drawable.ic_custom_category,
        color = color,
        icon = icon,
        autoFocusKeyboard = autoFocusKeyboard,
        name = name,
        onNameChange = onNameChange,
        onIconClick = onShowAllIcons
    )
    Spacer(Modifier.height(12.dp))
    InlineIconPicker(
        selectedIcon = icon ?: "category",
        color = color,
        onIconSelected = onIconChange,
        onShowAll = onShowAllIcons
    )
    Spacer(Modifier.height(24.dp))
    IvyColorPicker(
        selectedColor = color,
        onColorSelected = onColorChange
    )
    Spacer(Modifier.height(16.dp))
}

@Preview
@Composable
private fun PreviewCategoryModal() {
    IvyWalletPreview {
        CategoryModal(
            modal = CategoryModalData(null),
            onCreateCategory = { },
            onEditCategory = { }
        ) {
        }
    }
}
