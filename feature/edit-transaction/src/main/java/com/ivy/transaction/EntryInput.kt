package com.ivy.transaction

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.design.utils.hideKeyboard
import com.ivy.legacy.ui.component.edit.AccountRow
import com.ivy.legacy.ui.component.edit.AccountSheet
import com.ivy.legacy.ui.component.edit.AmountEntry
import com.ivy.legacy.ui.component.edit.CategoryChoice
import com.ivy.legacy.ui.component.edit.CategoryRow
import com.ivy.legacy.ui.component.edit.DateRow
import com.ivy.legacy.ui.component.edit.EntryAmount
import com.ivy.legacy.ui.component.edit.EntryInputFrame
import com.ivy.legacy.ui.component.edit.EntryRow
import com.ivy.legacy.ui.component.edit.ExchangeRateRow
import com.ivy.legacy.ui.component.edit.FeeRow
import com.ivy.legacy.ui.component.edit.NameRow
import com.ivy.legacy.ui.component.edit.NoteRow
import com.ivy.legacy.ui.component.edit.PlanRow
import com.ivy.legacy.ui.component.edit.TagsRow
import com.ivy.legacy.ui.component.edit.TransferChoice
import com.ivy.legacy.ui.component.edit.rememberAmountEntry
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.BarIconButton
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModalData

/**
 * A new transaction. Nothing of it is saved before "Save".
 *
 * @param type and [amount] can be changed while the entry still loads.
 * @param currency decides about the keys, so it has to be known before the entry has loaded.
 * @param state null while the entry loads.
 */
@Suppress("LongMethod")
@Composable
internal fun BoxWithConstraintsScope.EntryInput(
    screen: EditTransactionScreen,
    type: TransactionType,
    amount: Double,
    currency: String,
    state: EditTransactionViewState?,
    onEvent: (EditTransactionViewEvent) -> Unit,
    sheets: EntrySheets = rememberEntrySheets(),
    entry: AmountEntry = rememberAmountEntry(),
) {
    val nav = navigation()
    val view = LocalView.current
    val isTransfer = type == TransactionType.TRANSFER

    val isUnsaved by remember(entry, state?.hasUnsavedInput) {
        derivedStateOf {
            state?.hasUnsavedInput == true || (entry.draft != null && entry.value(0.0) > 0)
        }
    }
    // A screen that closes must not take the back press of the one below
    BackHandler(enabled = isUnsaved && nav.currentScreen == screen) {
        sheets.open = EntrySheet.Discard
    }

    EntryInputFrame(
        title = stringResource(R.string.new_transaction),
        type = type,
        types = EntryTypes,
        amount = EntryAmount(
            entry = entry,
            amount = amount,
            currency = currency,
            canSave = state != null,
            saveTestTag = "modal_add",
            onSave = {
                if (isTransfer && state?.toAccount == null) {
                    sheets.open = EntrySheet.ToAccount
                } else {
                    view.hideKeyboard()
                    onEvent(EditTransactionViewEvent.OnAmountChanged(entry.value(amount)))
                    onEvent(EditTransactionViewEvent.Save)
                }
            },
            shownCurrency = state?.foreignCurrency
        ),
        rows = inputRows(
            type = type,
            state = state,
            enteredAmount = { entry.value(amount) },
            sheets = sheets,
            onChangeDate = { onEvent(EditTransactionViewEvent.OnChangeDate) },
            onPlan = {
                nav.leaveEntry()
                nav.navigateTo(
                    EditPlannedScreen(
                        plannedPaymentRuleId = null,
                        type = type,
                        amount = entry.value(amount),
                        accountId = state?.account?.id,
                        categoryId = state?.category?.id?.value,
                        title = state?.title,
                        description = state?.description,
                    )
                )
            }
        ),
        onBack = { if (isUnsaved) sheets.open = EntrySheet.Discard else nav.leaveEntry() },
        onTypeChange = { onEvent(EditTransactionViewEvent.OnSetTransactionType(it)) },
        actions = {
            BarIconButton(
                modifier = Modifier.testTag("templates_button"),
                icon = R.drawable.ic_line_bookmark,
                contentDescription = stringResource(R.string.templates),
                enabled = state != null,
                onClick = { sheets.open = EntrySheet.Templates }
            )
        }
    ) {
        if (isTransfer) {
            TransferChoice(
                from = state?.account,
                to = state?.toAccount,
                isKnown = state != null,
                onFrom = { sheets.open = EntrySheet.Account },
                onTo = { sheets.open = EntrySheet.ToAccount }
            )
        } else {
            CategoryChoice(
                categories = state?.categories.orEmpty(),
                selected = state?.category,
                isKnown = state != null,
                onSelect = { onEvent(EditTransactionViewEvent.OnCategoryChanged(it)) },
                onEdit = { sheets.category = CategoryModalData(it) },
                onAdd = { sheets.category = CategoryModalData(null) }
            )
        }
    }

    if (state == null) return
    AccountSheet(
        visible = sheets.open == EntrySheet.Account,
        title = stringResource(if (isTransfer) R.string.from else R.string.account),
        accounts = state.accounts,
        selected = state.account,
        onSelect = { onEvent(EditTransactionViewEvent.OnAccountChanged(it)) },
        onAdd = { sheets.addAccount(state) },
        dismiss = { sheets.close(EntrySheet.Account) }
    )
    TemplateSheet(
        visible = sheets.open == EntrySheet.Templates,
        templates = state.templates,
        baseCurrency = state.baseCurrency,
        canSave = remember(entry, amount) { derivedStateOf { entry.value(amount) > 0 } },
        onFill = {
            onEvent(EditTransactionViewEvent.FillFromTemplate(it))
            entry.reset()
        },
        onSave = { onEvent(EditTransactionViewEvent.SaveAsTemplate(entry.value(amount))) },
        dismiss = { sheets.close(EntrySheet.Templates) }
    )
    CommonSheets(state = state, sheets = sheets, onEvent = onEvent)
    DeleteModal(
        visible = sheets.open == EntrySheet.Discard,
        title = stringResource(R.string.discard_entry_title),
        description = stringResource(R.string.discard_entry_description),
        buttonText = stringResource(R.string.discard),
        dismiss = { sheets.close(EntrySheet.Discard) }
    ) {
        sheets.close(EntrySheet.Discard)
        nav.leaveEntry()
    }
}

/** A transfer has its accounts above the rows, so the fee takes the place of the account. */
@Suppress("LongMethod")
private fun inputRows(
    type: TransactionType,
    state: EditTransactionViewState?,
    enteredAmount: () -> Double,
    sheets: EntrySheets,
    onChangeDate: () -> Unit,
    onPlan: () -> Unit,
): List<EntryRow> = buildList {
    val isTransfer = type == TransactionType.TRANSFER
    val feeRow: EntryRow = { index, count ->
        FeeRow(
            index = index,
            count = count,
            fee = state?.fee,
            currency = state?.currency.orEmpty(),
            onClick = { sheets.isFeeOpen = true }
        )
    }
    if (isTransfer) {
        add(feeRow)
    } else {
        add { index, count ->
            AccountRow(
                index = index,
                count = count,
                account = state?.account,
                isKnown = state != null,
                onClick = { sheets.open = EntrySheet.Account }
            )
        }
    }
    if (isTransfer && state?.customExchangeRateState?.showCard == true) {
        add { index, count ->
            ExchangeRateRow(
                index = index,
                count = count,
                fromCurrency = state.currency,
                toCurrency = state.customExchangeRateState.toCurrencyCode ?: state.currency,
                rate = state.customExchangeRateState.exchangeRate,
                amount = enteredAmount,
                onClick = { sheets.open = EntrySheet.Rate }
            )
        }
    }
    add { index, count ->
        NameRow(index, count, state?.title, onClick = { sheets.open = EntrySheet.Name })
    }
    add { index, count -> DateRow(index, count, state?.dateTime, onClick = onChangeDate) }
    add { index, count ->
        NoteRow(index, count, state?.description, onClick = { sheets.open = EntrySheet.Note })
    }
    add { index, count ->
        TagsRow(index, count, state?.tagNames().orEmpty(), onClick = { sheets.open = EntrySheet.Tags })
    }
    when (type) {
        TransactionType.EXPENSE -> add(feeRow)
        TransactionType.TRANSFER -> add { index, count ->
            CategoryRow(index, count, state?.category, onClick = { sheets.open = EntrySheet.Category })
        }

        TransactionType.INCOME -> Unit
    }
    if (!isTransfer && state?.dateTime == null) {
        add { index, count -> PlanRow(index, count, onClick = onPlan) }
    }
}
