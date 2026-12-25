package com.ivy.transaction

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.system.screenTitle
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.edit.AccountRow
import com.ivy.legacy.ui.component.edit.AccountSheet
import com.ivy.legacy.ui.component.edit.CategoryRow
import com.ivy.legacy.ui.component.edit.CopyEntryButton
import com.ivy.legacy.ui.component.edit.DateRow
import com.ivy.legacy.ui.component.edit.DayAmountRow
import com.ivy.legacy.ui.component.edit.DayRow
import com.ivy.legacy.ui.component.edit.DeleteEntryButton
import com.ivy.legacy.ui.component.edit.DeleteSheet
import com.ivy.legacy.ui.component.edit.EntryRow
import com.ivy.legacy.ui.component.edit.EntryRows
import com.ivy.legacy.ui.component.edit.ExchangeRateRow
import com.ivy.legacy.ui.component.edit.FeeRow
import com.ivy.legacy.ui.component.edit.NoteRow
import com.ivy.legacy.ui.component.edit.TagsRow
import com.ivy.legacy.ui.component.edit.TypeChoice
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.ui.component.transaction.label
import com.ivy.legacy.utils.format
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.BackButton
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.PrimaryButton
import com.ivy.ui.component.QuickChip
import com.ivy.ui.component.TopBar
import com.ivy.ui.component.TopBarGap
import com.ivy.ui.component.TopBarTitle
import com.ivy.ui.component.isPast
import com.ivy.ui.component.rememberScrolledDistance
import com.ivy.ui.motion.backdropSource
import com.ivy.ui.motion.rememberBackdrop
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.ProgressModal
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import java.util.UUID

private val SideSpace = 16.dp
private const val AppearMillis = 160

/**
 * A transaction that exists. Every change is saved at once.
 *
 * @param state null while the transaction loads.
 */
@Suppress("LongMethod")
@Composable
internal fun BoxWithConstraintsScope.EntryDetail(
    screen: EditTransactionScreen,
    state: EditTransactionViewState?,
    onEvent: (EditTransactionViewEvent) -> Unit,
    sheets: EntrySheets = rememberEntrySheets(),
) {
    val nav = navigation()
    val type = state?.transactionType ?: screen.type
    val name = state?.title?.takeIf { it.isNotBlank() }
        ?: state?.category?.name?.value
        ?: stringResource(type.label())

    // All of it appears at once, because a fee or a rate has a row of its own
    val alpha = animateFloatAsState(if (state == null) 0f else 1f, tween(AppearMillis), label = "detail")
    DetailFrame(
        title = if (state == null) "" else name,
        alpha = { alpha.value },
        onTitle = { if (state != null) sheets.open = EntrySheet.Name },
        onBack = nav::leaveEntry,
        onCopy = { onEvent(EditTransactionViewEvent.Duplicate) },
        onDelete = { if (state != null) sheets.open = EntrySheet.Delete },
        bottomBar = {
            if (state?.dueDate != null) {
                PrimaryButton(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = SideSpace, vertical = 12.dp)
                        .fillMaxWidth()
                        .testTag("modal_check"),
                    text = stringResource(
                        if (type == TransactionType.EXPENSE) R.string.pay else R.string.get
                    ),
                    onClick = { onEvent(EditTransactionViewEvent.OnPayPlannedPayment) }
                )
            }
        }
    ) {
        NumberHeader(
            modifier = Modifier
                .padding(start = SideSpace, top = 8.dp, end = SideSpace)
                .testTag("edit_amount_balance_row")
                .clip(RoundedCornerShape(16.dp))
                .clickable(
                    enabled = state != null,
                    onClickLabel = stringResource(R.string.edit),
                    role = Role.Button
                ) { sheets.open = EntrySheet.Amount },
            label = stringResource(type.label()),
            number = state?.let { it.amount.format(it.currency) } ?: " ",
            currency = state?.foreignCurrency
        )
        EntryRows(
            modifier = Modifier.padding(start = SideSpace, top = 20.dp, end = SideSpace),
            rows = detailRows(
                type = type,
                state = state,
                sheets = sheets,
                onChangeDate = { onEvent(EditTransactionViewEvent.OnChangeDate) }
            )
        )
        state?.displayLoanHelper?.loanCaption?.let { caption ->
            Text(
                modifier = Modifier.padding(start = 24.dp, top = 12.dp, end = 24.dp),
                text = caption,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (state != null && state.others.isNotEmpty()) {
            OtherEntries(state) {
                nav.navigateTo(EditTransactionScreen(initialTransactionId = it.id, type = it.type))
            }
        }
    }

    if (state == null) return
    AmountSheet(
        state = state,
        types = if (state.displayLoanHelper.isLoanRecord || screen.isFee) emptyList() else EntryTypes,
        sheets = sheets,
        onEvent = onEvent
    )
    DetailAccountSheets(state, sheets, onEvent)
    CommonSheets(state = state, sheets = sheets, onEvent = onEvent)
    DeleteSheet(
        visible = sheets.open == EntrySheet.Delete,
        name = name,
        // The name can be the one of a category, which stays
        description = "${stringResource(type.label())} · ${state.amount.format(state.currency)} ${state.currency}",
        onDelete = { onEvent(EditTransactionViewEvent.Delete) },
        dismiss = { sheets.close(EntrySheet.Delete) }
    )
    ProgressModal(
        title = stringResource(R.string.confirm_account_change),
        description = stringResource(R.string.confirm_account_loan_change),
        visible = state.backgroundProcessingStarted
    )
}

/** Like every other screen, but the title can be tapped. */
@Composable
private fun DetailFrame(
    title: String,
    alpha: () -> Float,
    onTitle: () -> Unit,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    bottomBar: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val backdrop = rememberBackdrop()
    val scrolled = rememberScrolledDistance()
    Scaffold(
        modifier = Modifier.nestedScroll(scrolled),
        topBar = {
            TopBar(backdrop = backdrop, isScrolled = scrolled.isPast()) {
                BackButton(onClick = onBack)
                TopBarTitle(
                    modifier = Modifier
                        .testTag("entry_title")
                        .graphicsLayer { this.alpha = alpha() }
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = stringResource(R.string.edit), onClick = onTitle)
                        .heightIn(min = 48.dp)
                        .wrapContentHeight(Alignment.CenterVertically),
                    text = title,
                    style = MaterialTheme.typography.screenTitle
                )
                CopyEntryButton(onCopy)
                DeleteEntryButton(onDelete)
            }
        },
        bottomBar = bottomBar
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .backdropSource(backdrop)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .graphicsLayer { this.alpha = alpha() }
                    .padding(innerPadding)
                    .padding(top = TopBarGap, bottom = 24.dp)
            ) {
                content()
            }
        }
    }
}

@Suppress("LongMethod")
private fun detailRows(
    type: TransactionType,
    state: EditTransactionViewState?,
    sheets: EntrySheets,
    onChangeDate: () -> Unit,
): List<EntryRow> = buildList {
    val isTransfer = type == TransactionType.TRANSFER
    val isKnown = state != null
    val categoryRow: EntryRow = { index, count ->
        CategoryRow(
            index = index,
            count = count,
            category = state?.category,
            isKnown = isKnown,
            onClick = { sheets.open = EntrySheet.Category }
        )
    }
    if (!isTransfer) add(categoryRow)
    add { index, count ->
        AccountRow(
            index = index,
            count = count,
            account = state?.account,
            label = stringResource(if (isTransfer) R.string.from else R.string.account),
            isKnown = isKnown,
            onClick = { sheets.open = EntrySheet.Account }
        )
    }
    if (isTransfer) {
        add { index, count ->
            AccountRow(
                index = index,
                count = count,
                account = state?.toAccount,
                label = stringResource(R.string.to),
                isKnown = isKnown,
                onClick = { sheets.open = EntrySheet.ToAccount }
            )
        }
        if (state?.customExchangeRateState?.showCard == true) {
            add { index, count ->
                ExchangeRateRow(
                    index = index,
                    count = count,
                    fromCurrency = state.currency,
                    toCurrency = state.customExchangeRateState.toCurrencyCode ?: state.currency,
                    rate = state.customExchangeRateState.exchangeRate,
                    amount = { state.amount },
                    onClick = { sheets.open = EntrySheet.Rate }
                )
            }
        }
    }
    state?.fee?.let { fee ->
        add { index, count ->
            FeeRow(index, count, fee, state.currency, onClick = { sheets.isFeeOpen = true })
        }
    }
    val dueDate = state?.dueDate
    if (dueDate != null && state.dateTime == null) {
        add { index, count ->
            val day = with(LocalTimeConverter.current) { dueDate.toLocalDate() }
            DayRow(index, count, day, onClick = onChangeDate)
        }
    } else {
        add { index, count ->
            DateRow(index, count, state?.dateTime, isKnown = isKnown, onClick = onChangeDate)
        }
    }
    add { index, count ->
        NoteRow(
            index = index,
            count = count,
            note = state?.description,
            isKnown = isKnown,
            onClick = { sheets.open = EntrySheet.Note }
        )
    }
    add { index, count ->
        TagsRow(
            index = index,
            count = count,
            tags = state?.tagNames().orEmpty(),
            isKnown = isKnown,
            onClick = { sheets.open = EntrySheet.Tags }
        )
    }
    if (isTransfer && state?.category != null) add(categoryRow)
}

@Composable
private fun OtherEntries(state: EditTransactionViewState, onOpen: (OtherEntry) -> Unit) {
    val timeConverter = LocalTimeConverter.current
    Column(modifier = Modifier.padding(horizontal = SideSpace)) {
        GroupTitle(text = stringResource(R.string.others_named, state.title?.trim().orEmpty()))
        state.others.forEachIndexed { index, other ->
            DayAmountRow(
                modifier = Modifier.testTag("other_entry"),
                index = index,
                count = state.others.size,
                date = with(timeConverter) { other.dateTime.toLocalDate() },
                amount = other.shownAmount(state.baseCurrency),
                onClick = { onOpen(other) }
            )
        }
    }
}

private fun OtherEntry.shownAmount(baseCurrency: String): String {
    val sign = when (type) {
        TransactionType.EXPENSE -> Minus
        TransactionType.INCOME -> "+"
        TransactionType.TRANSFER -> ""
    }
    val currencyName = if (currency == baseCurrency) "" else " $currency"
    return "$sign${amount.format(currency)}$currencyName"
}

/** The amount, and what is rarely changed: the type and a fee that is not there yet. */
@Composable
private fun BoxWithConstraintsScope.AmountSheet(
    state: EditTransactionViewState,
    types: List<TransactionType>,
    sheets: EntrySheets,
    onEvent: (EditTransactionViewEvent) -> Unit,
) {
    val isOpen = sheets.open == EntrySheet.Amount
    val id = remember(state.amount) { UUID.randomUUID() }
    var type by remember(state.transactionType, isOpen) { mutableStateOf(state.transactionType) }
    AmountModal(
        id = id,
        visible = isOpen,
        currency = state.currency,
        initialAmount = state.amount,
        dismiss = { sheets.close(EntrySheet.Amount) },
        mustBePositive = true,
        confirmLabel = stringResource(R.string.save),
        Header = if (types.isEmpty()) {
            null
        } else {
            { TypeChoice(type = type, types = types, onTypeChange = { type = it }) }
        },
        amountSpacerTop = 16.dp,
        Shortcuts = if (state.canHaveFee && state.fee == null) {
            {
                QuickChip(
                    modifier = Modifier.testTag("add_fee"),
                    text = stringResource(R.string.add_admin_fee),
                    onClick = { sheets.isFeeOpen = true }
                )
            }
        } else {
            null
        },
        onAmountChanged = { amount ->
            if (type != state.transactionType) {
                onEvent(EditTransactionViewEvent.OnSetTransactionType(type))
            }
            if (amount != state.amount) onEvent(EditTransactionViewEvent.OnAmountChanged(amount))
            if (type == TransactionType.TRANSFER && state.toAccount == null) {
                sheets.open = EntrySheet.ToAccount
            }
        }
    )
}

@Composable
private fun BoxWithConstraintsScope.DetailAccountSheets(
    state: EditTransactionViewState,
    sheets: EntrySheets,
    onEvent: (EditTransactionViewEvent) -> Unit,
) {
    var loanAccount: Account? by remember { mutableStateOf(null) }
    AccountSheet(
        visible = sheets.open == EntrySheet.Account,
        title = stringResource(
            if (state.transactionType == TransactionType.TRANSFER) R.string.from else R.string.account
        ),
        accounts = state.accounts,
        selected = state.account,
        onSelect = {
            if (state.displayLoanHelper.isLoan && state.account?.currency != it.currency) {
                loanAccount = it
            } else {
                onEvent(EditTransactionViewEvent.OnAccountChanged(it))
            }
        },
        onAdd = { sheets.addAccount(state) },
        dismiss = { sheets.close(EntrySheet.Account) }
    )
    DeleteModal(
        visible = loanAccount != null,
        title = stringResource(R.string.confirm_account_change),
        description = stringResource(R.string.confirm_account_change_description),
        buttonText = stringResource(R.string.confirm),
        iconStart = R.drawable.ic_agreed,
        dismiss = { loanAccount = null }
    ) {
        loanAccount?.let { onEvent(EditTransactionViewEvent.OnAccountChanged(it)) }
        loanAccount = null
    }
}
