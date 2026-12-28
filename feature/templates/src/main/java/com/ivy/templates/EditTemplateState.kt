package com.ivy.templates

import androidx.compose.runtime.Immutable
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.Category
import kotlinx.collections.immutable.ImmutableList
import java.util.UUID

@Immutable
data class EditTemplateState(
    /** What the form starts with. Null while loading. */
    val initial: TransactionTemplateEntity?,
    val accounts: ImmutableList<Account>,
    val expenseCategories: ImmutableList<Category>,
    val incomeCategories: ImmutableList<Category>,
    /** For a transfer. */
    val categories: ImmutableList<Category>,
    val message: EditTemplateMessage?,
)

sealed interface EditTemplateMessage {
    data object Saved : EditTemplateMessage
    data object Exists : EditTemplateMessage

    @Suppress("DataClassTypedIDs") // of the form, not of a row
    data class Failed(val template: TransactionTemplateEntity) : EditTemplateMessage
    data class Deleted(val template: TransactionTemplateEntity) : EditTemplateMessage
    data object DeleteFailed : EditTemplateMessage
}

@Suppress("DataClassTypedIDs") // the ids of the stored rows
sealed interface EditTemplateEvent {
    /** Sent each time the page comes into sight: an account or a category can be new. */
    data class Load(val templateId: UUID?, val fromTransactionId: UUID?) : EditTemplateEvent
    data class Save(val template: TransactionTemplateEntity, val isNew: Boolean) : EditTemplateEvent
    data class Delete(val template: TransactionTemplateEntity) : EditTemplateEvent
    data class Restore(val template: TransactionTemplateEntity) : EditTemplateEvent
    data class MessageShown(val message: EditTemplateMessage) : EditTemplateEvent
}
