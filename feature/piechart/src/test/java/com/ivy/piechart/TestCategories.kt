package com.ivy.piechart

import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import java.util.UUID

/** Without a [name] it is what has no category. */
internal fun categoryAmount(
    name: String?,
    amount: Double,
    color: Long = 0xFF808080,
    icon: String? = null,
    orderNum: Double = 0.0,
): CategoryAmount = CategoryAmount(
    category = name?.let {
        Category(
            name = NotBlankTrimmedString.unsafe(it),
            color = ColorInt(color.toInt()),
            icon = icon?.let(IconAsset::unsafe),
            id = CategoryId(UUID.nameUUIDFromBytes(it.toByteArray())),
            orderNum = orderNum,
        )
    },
    amount = amount,
    isCategoryUnspecified = name == null
)
