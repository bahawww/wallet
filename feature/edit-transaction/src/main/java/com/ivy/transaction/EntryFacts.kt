package com.ivy.transaction

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.kitPressRow
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.kitDay
import java.time.ZoneId

private val RowHeight = 54.dp
private val RowPadding = 9.dp
private val ArrowSize = 18.dp
private val LineGap = 2.dp

/** What "Lainnya" offers: what is rarely added. */
internal enum class MoreChoice(@DrawableRes val icon: Int, @StringRes val label: Int) {
    Fee(R.drawable.kit_bill, R.string.k3_common_fee),
    Category(R.drawable.kit_category, R.string.k3_common_category),
    Repeat(R.drawable.kit_repeat, R.string.k3_entry_repeat),
    Template(R.drawable.kit_template, R.string.k3_common_make_template),
}

/** A fee, a payment of a debt and a planned payment keep what they are. */
internal fun moreChoices(state: EditTransactionViewState, isFee: Boolean): List<MoreChoice> {
    val type = state.transactionType
    val isFree = !isFee && state.detail.loan == null && state.detail.subscription == null
    return listOfNotNull(
        MoreChoice.Fee.takeIf { type == TransactionType.EXPENSE && state.fee == null && !isFee },
        MoreChoice.Category.takeIf { type == TransactionType.TRANSFER && state.category == null },
        MoreChoice.Repeat.takeIf { type != TransactionType.TRANSFER && isFree },
        MoreChoice.Template
    )
}

/** The facts of the transaction, each one a tap away from another. */
@Composable
internal fun DetailRows(
    state: EditTransactionViewState,
    isFee: Boolean,
    actions: DetailActions,
) {
    val isTransfer = state.transactionType == TransactionType.TRANSFER
    Column(Modifier.fillMaxWidth()) {
        if (!isTransfer) CategoryRow(state, actions)
        AccountRows(state, actions)
        if (!state.isScheduled) FeeRow(state, actions)
        DateRow(state, actions)
        DetailRow(
            label = stringResource(R.string.k3_common_note),
            value = state.description?.takeIf { it.isNotBlank() },
            onClick = { actions.open(EntrySheet.Note) }
        )
        val names = state.transactionAssociatedTags.mapNotNull { id -> state.tags.find { it.id == id } }
        DetailRow(
            label = stringResource(R.string.k3_common_tag),
            value = names.joinToString { it.name.value }.ifEmpty { null },
            onClick = { actions.open(EntrySheet.Tags) }
        )
        if (isTransfer && state.category != null) CategoryRow(state, actions)
        LinkRows(state, actions)
        if (!state.isScheduled && moreChoices(state, isFee).isNotEmpty()) {
            MoreRow { actions.open(EntrySheet.More) }
        }
    }
}

@Composable
private fun CategoryRow(state: EditTransactionViewState, actions: DetailActions) {
    DetailRow(
        label = stringResource(R.string.k3_common_category),
        value = state.category?.name?.value,
        empty = stringResource(R.string.k3_common_no_category),
        onClick = { actions.open(EntrySheet.Category) }
    )
}

/** "Akun", or both sides of a transfer and what arrives in another currency. */
@Composable
private fun AccountRows(state: EditTransactionViewState, actions: DetailActions) {
    val isTransfer = state.transactionType == TransactionType.TRANSFER
    val old = stringResource(R.string.k3_common_old_account)
    DetailRow(
        label = stringResource(if (isTransfer) R.string.k3_common_from else R.string.k3_common_account),
        value = state.account?.name,
        empty = old,
        onClick = { actions.open(EntrySheet.Account) }
    )
    if (!isTransfer) return
    DetailRow(
        label = stringResource(R.string.k3_common_to),
        value = state.toAccount?.name,
        empty = old,
        onClick = { actions.open(EntrySheet.Destination) }
    )
    ReceivedRow(state) { actions.open(EntrySheet.Rate) }
}

/** What the destination gets in its own currency, and the rate below. */
@Composable
private fun ReceivedRow(state: EditTransactionViewState, onClick: () -> Unit) {
    val exchange = state.customExchangeRateState
    val currency = exchange.toCurrencyCode
    if (!exchange.showCard || currency == null) return
    val amount = money(exchange.convertedAmount ?: (state.amount * exchange.exchangeRate), currency)
    val quote = quoteOf(state.currency, currency, state.baseCurrency, exchange.exchangeRate)
    val interaction = remember { MutableInteractionSource() }
    val colors = Kit.colors
    Row(
        Modifier
            .fillMaxWidth()
            .kitPressRow(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .heightIn(min = RowHeight)
            .padding(vertical = RowPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = stringResource(R.string.k3_common_received),
            style = Kit.type.body.copy(color = colors.on2)
        )
        Spacer(Modifier.width(KitSize.RowGap))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            BasicText(
                text = amount,
                style = Kit.type.body.copy(color = colors.on, fontFeatureSettings = "calt,tnum")
            )
            rateLine(quote, state.baseCurrency)?.let {
                BasicText(
                    text = it,
                    modifier = Modifier.padding(top = LineGap),
                    style = Kit.type.caption.copy(
                        color = colors.on2,
                        textAlign = TextAlign.End,
                        fontFeatureSettings = "calt,tnum"
                    )
                )
            }
        }
    }
}

/** A transfer always has the row, the others only with a fee. */
@Composable
private fun FeeRow(state: EditTransactionViewState, actions: DetailActions) {
    val fee = state.fee
    if (fee == null && state.transactionType != TransactionType.TRANSFER) return
    DetailRow(
        label = stringResource(R.string.k3_common_fee),
        value = fee?.let { money(it, state.currency) },
        onClick = { actions.open(EntrySheet.Fee) }
    )
}

/** A payment that waits has only a day, one that is past says so. */
@Composable
private fun DateRow(state: EditTransactionViewState, actions: DetailActions) {
    val due = state.dueDate?.takeIf { state.isScheduled }?.atZone(ZoneId.systemDefault())?.toLocalDate()
    val today = kitNow().toLocalDate()
    val isLate = due != null && due < today
    DetailRow(
        label = stringResource(if (isLate) R.string.k3_common_overdue else R.string.k3_common_date),
        value = if (due == null) {
            dateLine(state.dateTime)
        } else {
            kitDay(
                date = due,
                now = today,
                locale = kitLocale(),
                today = stringResource(R.string.k3_common_today),
                yesterday = stringResource(R.string.k3_common_yesterday)
            )
        },
        onClick = { actions.open(EntrySheet.Date) }
    )
}

/** The debt, the subscription and what a fee was paid for. */
@Composable
private fun LinkRows(state: EditTransactionViewState, actions: DetailActions) {
    state.detail.loan?.let { loan ->
        LinkRow(R.string.k3_common_debt, loan) { actions.go(LoanDetailsScreen(loanId = loan.id)) }
    }
    state.detail.subscription?.let { rule ->
        LinkRow(R.string.k3_common_subscription, rule) {
            actions.go(EditPlannedScreen(plannedPaymentRuleId = rule.id, type = rule.type))
        }
    }
    state.detail.feeParent?.let { parent ->
        LinkRow(R.string.k3_transaction_fee_of, parent) {
            actions.go(EditTransactionScreen(initialTransactionId = parent.id, type = parent.type))
        }
    }
}

@Composable
private fun LinkRow(@StringRes label: Int, link: DetailLink, onClick: () -> Unit) {
    DetailRow(
        label = stringResource(label),
        value = link.name ?: stringResource(link.type.nameRes()),
        onClick = onClick
    )
}

@Composable
private fun MoreRow(onClick: () -> Unit) {
    val label = stringResource(R.string.k3_common_more)
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .kitPressRow(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .heightIn(min = RowHeight)
            .padding(vertical = RowPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(text = label, style = Kit.type.body.copy(color = Kit.colors.on2))
        Image(
            painter = painterResource(R.drawable.kit_right),
            contentDescription = null,
            modifier = Modifier.size(ArrowSize),
            colorFilter = ColorFilter.tint(Kit.colors.on4)
        )
    }
}

/** The others with the same name in the month of this one. */
@Composable
internal fun OtherEntries(state: EditTransactionViewState, actions: DetailActions) {
    Column(Modifier.fillMaxWidth()) {
        DayHeader(stringResource(R.string.k3_transaction_others, state.title.orEmpty().trim()))
        state.others.forEach { other ->
            OtherRow(other) {
                actions.go(EditTransactionScreen(initialTransactionId = other.id, type = other.type))
            }
        }
    }
}

@Composable
private fun OtherRow(other: OtherEntry, onClick: () -> Unit) {
    val day = kitDay(
        date = other.dateTime.atZone(ZoneId.systemDefault()).toLocalDate(),
        now = kitNow().toLocalDate(),
        locale = kitLocale(),
        today = stringResource(R.string.k3_common_today),
        yesterday = stringResource(R.string.k3_common_yesterday)
    )
    val amount = when (other.type) {
        TransactionType.EXPENSE -> money(-other.amount, other.currency)
        TransactionType.INCOME -> money(other.amount, other.currency, KitSign.Both, isIncome = true)
        TransactionType.TRANSFER -> money(other.amount, other.currency, KitSign.None)
    }
    val description = stringResource(R.string.k3_common_pair, day, amount)
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .kitPressRow(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .heightIn(min = RowHeight)
            .padding(vertical = RowPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(text = day, style = Kit.type.body.copy(color = Kit.colors.on), modifier = Modifier.weight(1f))
        Spacer(Modifier.width(KitSize.RowGap))
        BasicText(text = amount, style = Kit.type.amount.copy(color = Kit.colors.on))
    }
}
