package com.ivy.transaction

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.design.system.rowAmount
import com.ivy.design.system.tabularNumbers
import com.ivy.domain.usecase.template.Template
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.ui.component.edit.AccountSheet
import com.ivy.legacy.ui.component.edit.CategorySheet
import com.ivy.legacy.ui.component.edit.NameSheet
import com.ivy.legacy.ui.component.tags.ShowTagModal
import com.ivy.legacy.ui.component.transaction.label
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconCircle
import com.ivy.ui.component.OptionChip
import com.ivy.ui.component.PrimaryButton
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalTitle
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModalData
import com.ivy.wallet.ui.theme.modal.edit.DescriptionModal
import java.util.UUID

internal enum class EntrySheet {
    Account, ToAccount, Amount, Category, Delete, Discard, Name, Note, Rate, Tags, Templates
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
                    OptionChip(
                        text = fee.format(QuickFeeCurrency),
                        isSelected = false,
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
            OptionChip(
                modifier = Modifier.testTag("reset_rate"),
                text = stringResource(R.string.reset_exchange_rate),
                isSelected = false,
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

/** Fills the entry from a template, or keeps what is entered as one. */
@Composable
internal fun BoxScope.TemplateSheet(
    visible: Boolean,
    templates: List<Template>,
    baseCurrency: String,
    canSave: State<Boolean>,
    onFill: (Template) -> Unit,
    onSave: () -> Unit,
    dismiss: () -> Unit,
) {
    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            PrimaryButton(
                modifier = Modifier.testTag("save_as_template_button"),
                text = stringResource(R.string.save_as_template),
                enabled = canSave.value,
                onClick = {
                    dismiss()
                    onSave()
                }
            )
        }
    ) {
        TemplateOptions(templates, baseCurrency) {
            dismiss()
            onFill(it)
        }
    }
}

@Composable
internal fun TemplateOptions(
    templates: List<Template>,
    baseCurrency: String,
    onSelect: (Template) -> Unit,
) {
    ModalTitle(text = stringResource(R.string.templates))
    if (templates.isEmpty()) {
        Text(
            modifier = Modifier.padding(start = 24.dp, top = 8.dp, end = 24.dp),
            text = stringResource(R.string.no_templates),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, top = 8.dp, end = 12.dp)
    ) {
        templates.forEachIndexed { index, template ->
            GroupedListItem(
                modifier = Modifier.testTag("template_option"),
                index = index,
                count = templates.size,
                onSheet = true,
                onClick = { onSelect(template) },
                leading = {
                    if (template.entity.type == TransactionType.TRANSFER) {
                        IconCircle(R.drawable.ic_custom_transfer)
                    } else {
                        CategoryIcon(iconName = template.category?.icon?.id)
                    }
                },
                trailing = {
                    Text(
                        text = template.entity.amount.format(
                            template.account?.asset?.code ?: baseCurrency
                        ),
                        style = MaterialTheme.typography.rowAmount.tabularNumbers(),
                        maxLines = 1
                    )
                }
            ) {
                Text(
                    text = template.name ?: stringResource(template.entity.type.label()),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
