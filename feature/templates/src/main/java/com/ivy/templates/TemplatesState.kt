package com.ivy.templates

import androidx.compose.runtime.Immutable
import com.ivy.data.model.Category
import com.ivy.data.model.TransactionId
import com.ivy.domain.usecase.template.Template
import com.ivy.legacy.datamodel.Account
import com.ivy.wallet.domain.data.Reorderable
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class TemplatesState(
    /** Null while loading. */
    val templates: ImmutableList<TemplateItem>?,
    val accounts: ImmutableList<Account>,
    val categories: ImmutableList<Category>,
    val baseCurrency: String,
    val reordering: Boolean,
    /** Null when the sheet is closed. */
    val editing: TemplateEdit?,
    val message: TemplatesMessage?,
)

@Suppress("DataClassFunctions") // what the reorder sheet needs
@Immutable
data class TemplateItem(val template: Template) : Reorderable {
    override fun getItemOrderNum(): Double = template.entity.orderNum

    override fun withNewOrderNum(newOrderNum: Double): TemplateItem =
        TemplateItem(template.copy(entity = template.entity.copy(orderNum = newOrderNum)))
}

@Suppress("DataClassDefaultValues", "DataClassTypedIDs")
@Immutable
data class TemplateEdit(
    val template: Template,
    /** Tells two visits to the sheet apart, so the second one does not show what the first typed. */
    val id: UUID = UUID.randomUUID(),
)

sealed interface TemplatesMessage {
    @Suppress("DataClassTypedIDs") // it is typed
    data class Recorded(val template: Template, val id: TransactionId) : TemplatesMessage
    data class NotRecorded(val template: Template) : TemplatesMessage
    data object UndoFailed : TemplatesMessage
}
