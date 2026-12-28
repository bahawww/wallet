package com.ivy.categories

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList

data class EditCategoryState(
    val isLoading: Boolean,
    /** Null for a new category. */
    val stored: Category?,
    val storedType: TransactionType,
    /** Every other category with the type it shows under. */
    val others: ImmutableList<OtherCategory>,
    /** Its transactions of all time, for the popup of the delete. */
    val transactions: Int,
    val done: EditCategoryDone?,
    val failed: EditCategoryEvent?,
)

@Suppress("DataClassTypedIDs")
data class OtherCategory(
    val id: CategoryId,
    val name: String,
    val type: TransactionType,
)

sealed interface EditCategoryDone {
    @Suppress("DataClassTypedIDs")
    data class Saved(val id: CategoryId) : EditCategoryDone

    @Suppress("DataClassTypedIDs")
    /** There is a category with this name already: nothing was saved. */
    data class Exists(val id: CategoryId, val name: String) : EditCategoryDone
    data class Deleted(val category: Category) : EditCategoryDone
}

sealed interface EditCategoryEvent {
    @Suppress("DataClassTypedIDs")
    /** [categoryId] null = a new category. */
    data class Start(val categoryId: UUID?, val type: TransactionType) : EditCategoryEvent

    /** [icon] null = the icon was not touched. */
    data class Save(val name: String, val icon: String?, val type: TransactionType) : EditCategoryEvent
    data object Delete : EditCategoryEvent

    /** The toast of [EditCategoryDone.Exists] was told: the form of an existing category stays. */
    data object ExistsShown : EditCategoryEvent
    data object FailureShown : EditCategoryEvent
}
