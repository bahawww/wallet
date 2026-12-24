package com.ivy.templates

import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Category
import com.ivy.data.model.TransactionId
import com.ivy.domain.usecase.template.Template
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.domain.deprecated.logic.model.CreateCategoryData
import java.util.UUID

@Suppress("DataClassTypedIDs") // the ids of the stored template
sealed interface TemplatesEvent {
    data class Record(val template: Template) : TemplatesEvent
    data class Undo(val id: TransactionId) : TemplatesEvent
    data class MessageShown(val message: TemplatesMessage) : TemplatesEvent
    data class Edit(val template: Template) : TemplatesEvent
    data object Dismiss : TemplatesEvent
    data class Save(val template: TransactionTemplateEntity) : TemplatesEvent
    data class Delete(val id: UUID) : TemplatesEvent
    data class SetReordering(val reordering: Boolean) : TemplatesEvent
    data class Reorder(val templates: List<TemplateItem>) : TemplatesEvent
    data class CreateAccount(val data: CreateAccountData) : TemplatesEvent
    data class CreateCategory(val data: CreateCategoryData) : TemplatesEvent
    data class EditCategory(val category: Category) : TemplatesEvent
}
