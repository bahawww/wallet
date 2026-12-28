package com.ivy.piechart

import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import java.util.UUID

/** Without a [name] it is what has no category. */
internal fun categoryAmount(
    name: String?,
    amount: Double,
): CategoryAmount = CategoryAmount(
    category = name?.let {
        Category(
            name = NotBlankTrimmedString.unsafe(it),
            color = ColorInt(0),
            icon = null,
            id = CategoryId(UUID.nameUUIDFromBytes(it.toByteArray())),
            orderNum = 0.0,
        )
    },
    amount = amount,
    isCategoryUnspecified = name == null
)
