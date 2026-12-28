package com.ivy.templates

import com.ivy.data.model.TransactionId
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.domain.usecase.template.Template

@Suppress("DataClassTypedIDs") // the ids of the stored template
sealed interface TemplatesEvent {
    data class Record(val template: Template) : TemplatesEvent
    data class Undo(val id: TransactionId) : TemplatesEvent
    data class MessageShown(val message: TemplatesMessage) : TemplatesEvent
    data class Delete(val template: TransactionTemplateEntity) : TemplatesEvent
    data class Restore(val template: TransactionTemplateEntity) : TemplatesEvent
    data class Move(val from: Int, val to: Int) : TemplatesEvent
}
