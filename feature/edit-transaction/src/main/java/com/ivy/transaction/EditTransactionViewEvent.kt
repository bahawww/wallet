package com.ivy.transaction

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.domain.usecase.template.Template
import com.ivy.legacy.data.EditTransactionDisplayLoan
import com.ivy.legacy.datamodel.Account
import com.ivy.wallet.domain.data.CustomExchangeRateState
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.domain.deprecated.logic.model.CreateCategoryData
import com.ivy.navigation.Picked
import java.time.Instant
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet

@Immutable
data class EditTransactionViewState(
    val isLoading: Boolean,
    val transactionType: TransactionType,
    val title: String?,
    val titleSuggestions: ImmutableSet<String>,
    val currency: String,
    val baseCurrency: String,
    val description: String?,
    val dateTime: Instant?,
    val dueDate: Instant?,
    val accounts: ImmutableList<Account>,
    val categories: ImmutableList<Category>,
    val account: Account?,
    val toAccount: Account?,
    val category: Category?,
    val amount: Double,
    val fee: Double?,
    val canHaveFee: Boolean,
    /** A new entry is not as it opened anymore: leaving it would lose something. */
    val hasUnsavedInput: Boolean,
    /** Other transactions with the same name, newest first */
    val others: ImmutableList<OtherEntry>,
    val templates: ImmutableList<Template>,
    val displayLoanHelper: EditTransactionDisplayLoan,
    val backgroundProcessingStarted: Boolean,
    val customExchangeRateState: CustomExchangeRateState,
    val tags: ImmutableList<Tag>,
    val transactionAssociatedTags: ImmutableList<TagId>,
    val entry: NewEntryData,
)

@Immutable
data class OtherEntry(
    val id: UUID,
    val type: TransactionType,
    val amount: Double,
    val currency: String,
    val dateTime: Instant,
)

sealed interface EditTransactionViewEvent {
    data class OnAmountChanged(val newAmount: Double) : EditTransactionViewEvent

    /** 0 removes the fee. */
    data class OnFeeChanged(val newFee: Double) : EditTransactionViewEvent
    data class OnTitleChanged(val newTitle: String?) : EditTransactionViewEvent

    /** Names that go with the [title] while it is typed. It does not change the entry. */
    data class SuggestTitles(val title: String?) : EditTransactionViewEvent
    data class OnDescriptionChanged(val newDescription: String?) : EditTransactionViewEvent
    data class OnCategoryChanged(val newCategory: Category?) : EditTransactionViewEvent
    data class OnAccountChanged(val newAccount: Account) : EditTransactionViewEvent
    data class OnToAccountChanged(val newAccount: Account) : EditTransactionViewEvent
    data object OnChangeDate : EditTransactionViewEvent
    data class OnSetTransactionType(val newTransactionType: TransactionType) :
        EditTransactionViewEvent

    data object OnPayPlannedPayment : EditTransactionViewEvent
    data object Delete : EditTransactionViewEvent

    /** Opens a new entry with the same values and saves nothing. */
    data object Duplicate : EditTransactionViewEvent

    data class FillFromTemplate(val template: Template) : EditTransactionViewEvent

    /** Neither saves nor closes the entry. The [amount] can still be in the keypad. */
    data class SaveAsTemplate(val amount: Double, val onResult: (TemplateResult) -> Unit) :
        EditTransactionViewEvent

    /** Saves a new entry and closes it. [onSaved] comes before it closes, [onFailed] leaves it open. */
    data class SaveEntry(val onSaved: () -> Unit, val onFailed: () -> Unit) : EditTransactionViewEvent

    /** Date and time at once. */
    data class OnDateTimeChanged(val dateTime: LocalDateTime) : EditTransactionViewEvent

    /** The screen is back: what it can choose from may have changed. [picked] goes to the [side]. */
    data class Refresh(val picked: Picked?, val side: AccountSide) : EditTransactionViewEvent

    /** A transfer to a person is an expense without a category. */
    data object OnSomeoneElse : EditTransactionViewEvent
    data class CreateCategory(val data: CreateCategoryData) : EditTransactionViewEvent
    data class EditCategory(val updatedCategory: Category) : EditTransactionViewEvent
    data class CreateAccount(val data: CreateAccountData) : EditTransactionViewEvent
    data object Save : EditTransactionViewEvent
    data class UpdateExchangeRate(val exRate: Double?) : EditTransactionViewEvent

    sealed interface TagEvent : EditTransactionViewEvent {
        data class SaveTag(val name: String) : TagEvent
        data class OnTagSelect(val selectedTag: Tag) : TagEvent
        data class OnTagDeSelect(val selectedTag: Tag) : TagEvent
        data class OnTagDelete(val selectedTag: Tag) : TagEvent
        data class OnTagSearch(val query: String) : TagEvent
        data class OnTagEdit(val oldTag: Tag, val newTag: Tag) : TagEvent

        /** A new tag of the open TagSheet. It is on the entry only with [SetTags]. */
        data class CreateTag(val name: String) : TagEvent

        /** What the TagSheet was saved with, [newName] is still in its field. */
        data class SetTags(val ids: Set<TagId>, val newName: String?) : TagEvent

        /** To the name of another tag: the two become one. */
        data class RenameTag(val tag: TagId, val name: String) : TagEvent
    }
}
