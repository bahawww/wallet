package com.ivy.templates

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.domain.usecase.template.Template
import com.ivy.legacy.ui.kit.categoryTile
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.R
import com.ivy.ui.kit.model.TileUi

/** Tile of a template: transfer, no category, else the category ("kopi" in Makan has its own). */
internal fun templateTile(type: TransactionType, category: Category?, name: String?): TileUi = when {
    type == TransactionType.TRANSFER -> TileUi.Icon(R.drawable.kit_cat_transfer)
    category == null -> TileUi.Icon(R.drawable.kit_cat_question)
    else -> categoryTile(category.toUi(type).icon, name)
}

internal fun Template.tile(): TileUi = templateTile(entity.type, category, name)

@Composable
internal fun typeName(type: TransactionType): String = stringResource(
    when (type) {
        TransactionType.EXPENSE -> R.string.k3_common_expense
        TransactionType.INCOME -> R.string.k3_common_income
        TransactionType.TRANSFER -> R.string.k3_common_transfer
    }
)

@Composable
internal fun Template.displayName(): String = name ?: typeName(entity.type)
