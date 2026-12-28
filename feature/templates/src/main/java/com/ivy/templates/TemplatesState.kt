package com.ivy.templates

import androidx.compose.runtime.Immutable
import com.ivy.data.model.TransactionId
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.domain.usecase.template.Template
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class TemplatesState(
    /** Null while loading. */
    val templates: ImmutableList<Template>?,
    val message: TemplatesMessage?,
)

sealed interface TemplatesMessage {
    @Suppress("DataClassTypedIDs") // it is typed
    data class Recorded(val template: Template, val id: TransactionId) : TemplatesMessage

    /** The form of a new entry asks for the amount. */
    data class NeedsAmount(val template: Template) : TemplatesMessage
    data class NotRecorded(val template: Template) : TemplatesMessage
    data class Deleted(val template: TransactionTemplateEntity) : TemplatesMessage
    data object Undone : TemplatesMessage
    data object UndoFailed : TemplatesMessage
    data object NotSaved : TemplatesMessage
}
