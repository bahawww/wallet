package com.ivy.transaction

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.legacy.ui.component.edit.AccountSheet
import com.ivy.legacy.ui.component.edit.CategorySheet
import com.ivy.legacy.ui.component.edit.NameSheet
import com.ivy.legacy.ui.component.tags.ShowTagModal
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.component.QuickChip
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModalData
import com.ivy.wallet.ui.theme.modal.edit.DescriptionModal
import java.util.UUID

internal enum class EntrySheet {
    Account, ToAccount, Amount, Category, Delete, Name, Note, Rate, Tags
}

/** One sheet is open at a time. The fee and the forms for an account and a category open over it. */
@Stable
internal class EntrySheets {
    var open: EntrySheet? by mutableStateOf(null)
    var isFeeOpen by mutableStateOf(false)
    var category: CategoryModalData? by mutableStateOf(null)
    var account: AccountModalData? by mutableStateOf(null)

    /** A [sheet] that closes late must not take the next one with it. */
    fun close(sheet: EntrySheet) {
        if (open == sheet) open = null
    }

    fun addAccount(state: EditTransactionViewState) {
        account = AccountModalData(account = null, baseCurrency = state.currency, balance = 0.0)
    }
}

@Composable
internal fun rememberEntrySheets(): EntrySheets = remember { EntrySheets() }

internal fun EditTransactionViewState.tagNames(): List<String> =
    tags.filter { it.id in transactionAssociatedTags }.map { it.name.value }

/** The sheets that a new entry and one that exists have in common. */
@Suppress("LongMethod")
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BoxWithConstraintsScope.CommonSheets(
    state: EditTransactionViewState,
    sheets: EntrySheets,
    onEvent: (EditTransactionViewEvent) -> Unit,
) {
    AccountSheet(
        visible = sheets.open == EntrySheet.ToAccount,
        title = stringResource(R.string.to),
        // Without a destination there is nothing to swap the account with
        accounts = state.accounts.filter { state.toAccount != null || it.id != state.account?.id },
        selected = state.toAccount,
        onSelect = { onEvent(EditTransactionViewEvent.OnToAccountChanged(it)) },
        onAdd = { sheets.addAccount(state) },
        // Money for someone else is not a transfer between own accounts
        onOther = {
            onEvent(EditTransactionViewEvent.OnSetTransactionType(TransactionType.EXPENSE))
        },
        dismiss = { sheets.close(EntrySheet.ToAccount) }
    )
    CategorySheet(
        visible = sheets.open == EntrySheet.Category,
        categories = state.categories,
        selected = state.category,
        onSelect = { onEvent(EditTransactionViewEvent.OnCategoryChanged(it)) },
        onEdit = { sheets.category = CategoryModalData(it) },
        onAdd = { sheets.category = CategoryModalData(null) },
        dismiss = { sheets.close(EntrySheet.Category) }
    )
    NameSheet(
        visible = sheets.open == EntrySheet.Name,
        name = state.title,
        suggestions = state.titleSuggestions,
        onType = { onEvent(EditTransactionViewEvent.SuggestTitles(it)) },
        onSave = { if (it != state.title.orEmpty()) onEvent(EditTransactionViewEvent.OnTitleChanged(it)) },
        dismiss = { sheets.close(EntrySheet.Name) }
    )
    DescriptionModal(
        visible = sheets.open == EntrySheet.Note,
        title = stringResource(R.string.note),
        description = state.description,
        onDescriptionChanged = { onEvent(EditTransactionViewEvent.OnDescriptionChanged(it)) },
        dismiss = { sheets.close(EntrySheet.Note) }
    )
    AmountModal(
        id = remember(state.fee) { UUID.randomUUID() },
        visible = sheets.isFeeOpen,
        currency = state.currency,
        initialAmount = state.fee,
        dismiss = { sheets.isFeeOpen = false },
        isEmptyZero = true,
        label = stringResource(R.string.admin_fee),
        confirmLabel = stringResource(R.string.save),
        Shortcuts = if (state.currency == QuickFeeCurrency) {
            {
                QuickFeeAmounts.forEach { fee ->
                    QuickChip(
                        text = fee.format(QuickFeeCurrency),
                        onClick = {
                            sheets.isFeeOpen = false
                            onEvent(EditTransactionViewEvent.OnFeeChanged(fee))
                        }
                    )
                }
            }
        } else {
            null
        },
        onAmountChanged = { onEvent(EditTransactionViewEvent.OnFeeChanged(it)) }
    )
    AmountModal(
        id = remember(state.customExchangeRateState.exchangeRate) { UUID.randomUUID() },
        visible = sheets.open == EntrySheet.Rate,
        currency = "",
        initialAmount = state.customExchangeRateState.exchangeRate,
        dismiss = { sheets.close(EntrySheet.Rate) },
        decimalCountMax = RateDecimals,
        confirmLabel = stringResource(R.string.save),
        Shortcuts = {
            QuickChip(
                modifier = Modifier.testTag("reset_rate"),
                text = stringResource(R.string.reset_exchange_rate),
                onClick = {
                    sheets.close(EntrySheet.Rate)
                    onEvent(EditTransactionViewEvent.UpdateExchangeRate(null))
                }
            )
        },
        onAmountChanged = {
            if (it > 0) onEvent(EditTransactionViewEvent.UpdateExchangeRate(it))
        }
    )
    ShowTagModal(
        visible = sheets.open == EntrySheet.Tags,
        onDismiss = {
            sheets.close(EntrySheet.Tags)
            // The list of a search must not stay for the next time
            onEvent(EditTransactionViewEvent.TagEvent.OnTagSearch(""))
        },
        allTagList = state.tags,
        selectedTagList = state.transactionAssociatedTags,
        onTagAdd = { onEvent(EditTransactionViewEvent.TagEvent.SaveTag(name = it)) },
        onTagEdit = { old, new -> onEvent(EditTransactionViewEvent.TagEvent.OnTagEdit(old, new)) },
        onTagDelete = { onEvent(EditTransactionViewEvent.TagEvent.OnTagDelete(it)) },
        onTagSelected = { onEvent(EditTransactionViewEvent.TagEvent.OnTagSelect(it)) },
        onTagDeSelected = { onEvent(EditTransactionViewEvent.TagEvent.OnTagDeSelect(it)) },
        onTagSearch = { onEvent(EditTransactionViewEvent.TagEvent.OnTagSearch(it)) }
    )

    CategoryModal(
        modal = sheets.category,
        onCreateCategory = { onEvent(EditTransactionViewEvent.CreateCategory(it)) },
        onEditCategory = { onEvent(EditTransactionViewEvent.EditCategory(it)) },
        dismiss = { sheets.category = null }
    )
    AccountModal(
        modal = sheets.account,
        onCreateAccount = { onEvent(EditTransactionViewEvent.CreateAccount(it)) },
        onEditAccount = { _, _ -> },
        dismiss = { sheets.account = null }
    )
}

/** What Indonesian banks charge for BI-FAST and for an online transfer. */
private val QuickFeeAmounts = listOf(2_500.0, 6_500.0)
private const val QuickFeeCurrency = "IDR"
private const val RateDecimals = 12
