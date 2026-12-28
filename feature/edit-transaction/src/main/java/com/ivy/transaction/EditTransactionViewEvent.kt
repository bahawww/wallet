package com.ivy.transaction

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.domain.usecase.template.Template
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.domain.undo.UndoToken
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
    val customExchangeRateState: CustomExchangeRateState,
    val tags: ImmutableList<Tag>,
    val transactionAssociatedTags: ImmutableList<TagId>,
    val entry: NewEntryData,
    val detail: DetailData,
)

/** What only the page of a transaction that exists shows. */
@Immutable
data class DetailData(
    /** It is deleted: the page closes. */
    val isGone: Boolean,
    /** The person of the debt that this transaction belongs to. */
    val loan: DetailLink?,
    val subscription: DetailLink?,
    /** Of an admin fee: what it was paid for. */
    val feeParent: DetailLink?,
    /** A destination that waits for its rate, because there is none for today. */
    val rateAsk: Account?,
    val notice: DetailNotice?,
    /** A debt that waits for "Pindah" to an account of another currency. */
    val loanMove: LoanMoveAsk?,
    /** The whole debt is being counted again. */
    val isLoanMoving: Boolean,
) {
    companion object {
        val Empty = DetailData(
            isGone = false,
            loan = null,
            subscription = null,
            feeParent = null,
            rateAsk = null,
            notice = null,
            loanMove = null,
            isLoanMoving = false,
        )
    }
}

/** A row that opens another page. [name] null = the name of the [type]. */
@Suppress("DataClassTypedIDs") // the id of a page, of three kinds
@Immutable
data class DetailLink(
    val id: UUID,
    val name: String?,
    val type: TransactionType,
)

/**
 * "Pindah ke GoPay?" for the debt of this transaction. [isRecord] = the transaction is that of a record,
 * else of the loan itself. [amount] of [currency] becomes [newAmount] of the currency of [account].
 */
@Immutable
data class LoanMoveAsk(
    val account: Account,
    val name: String,
    val isRecord: Boolean,
    val amount: Double,
    val currency: String,
    val newAmount: Double,
)

/** Said once. The [serial] tells two of a kind apart. */
@Immutable
data class DetailNotice(
    val isSaveFailed: Boolean,
    val serial: Int,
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
    data class OnSetTransactionType(val newTransactionType: TransactionType) :
        EditTransactionViewEvent

    /** "Catat bayar": the planned payment is paid today and the page closes. */
    data class PayPlanned(val onPaid: (UndoToken) -> Unit) : EditTransactionViewEvent
    data class SkipPlanned(val onSkipped: (UndoToken) -> Unit) : EditTransactionViewEvent
    data class Delete(val onDeleted: (UndoToken) -> Unit) : EditTransactionViewEvent

    /** "Batalin" of a delete, a payment or a skip. */
    data class Undo(val token: UndoToken, val onFailed: () -> Unit) : EditTransactionViewEvent

    /** Opens a new entry with the same values and saves nothing. */
    data object Duplicate : EditTransactionViewEvent

    /** What exists becomes a transfer to the [destination]. */
    data class ToTransfer(val destination: Account) : EditTransactionViewEvent

    /** The rate for [DetailData.rateAsk], null when its sheet was closed. */
    data class OnDestinationRate(val rate: Double?) : EditTransactionViewEvent

    /** "Coba lagi" of a change that could not be saved. */
    data object RetrySave : EditTransactionViewEvent
    data object OnMoveLoan : EditTransactionViewEvent
    data object OnKeepLoanAccount : EditTransactionViewEvent
    data object NoticeShown : EditTransactionViewEvent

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
