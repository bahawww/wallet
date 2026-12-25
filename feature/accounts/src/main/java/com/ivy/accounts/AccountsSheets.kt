package com.ivy.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.action
import com.ivy.design.system.active
import com.ivy.design.system.chip
import com.ivy.design.system.growsLess
import com.ivy.design.system.income
import com.ivy.design.system.onActive
import com.ivy.design.system.rowAmount
import com.ivy.design.system.rowTitle
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.ui.component.transaction.TransactionIcon
import com.ivy.legacy.ui.component.transaction.shortDate
import com.ivy.legacy.utils.dateNowLocal
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListItem
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalSave
import com.ivy.wallet.ui.theme.modal.ModalTitle
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import com.ivy.wallet.ui.theme.modal.edit.rememberLastShown
import java.util.UUID
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList

@Composable
internal fun BoxScope.DuePaymentsSheet(
    visible: Boolean,
    payments: ImmutableList<DuePayment>,
    baseCurrency: String,
    dismiss: () -> Unit,
    onPayment: (DuePayment) -> Unit,
) {
    IvyModal(visible = visible, dismiss = dismiss, PrimaryAction = {}) {
        ModalTitle(text = stringResource(R.string.planned_payments))
        DuePaymentsList(payments, baseCurrency, onPayment)
    }
}

@Composable
internal fun DuePaymentsList(
    payments: ImmutableList<DuePayment>,
    baseCurrency: String,
    onPayment: (DuePayment) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)) {
        payments.forEachIndexed { index, payment ->
            DuePaymentRow(
                index = index,
                count = payments.size,
                payment = payment,
                baseCurrency = baseCurrency,
                onClick = { onPayment(payment) }
            )
        }
    }
}

@Composable
private fun DuePaymentRow(
    index: Int,
    count: Int,
    payment: DuePayment,
    baseCurrency: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val today = dateNowLocal()
    val isIncome = payment.type == TransactionType.INCOME
    GroupedListItem(
        index = index,
        count = count,
        onClick = onClick,
        onSheet = true,
        leading = { TransactionIcon(payment.type, payment.category) },
        supporting = {
            Text(
                text = payment.dueDate
                    .format(shortDate(weekday = true, year = payment.dueDate.year != today.year)),
                color = if (payment.dueDate < today) colors.error else colors.onSurfaceVariant
            )
        },
        trailing = {
            val currency = if (payment.currency == baseCurrency) "" else " ${payment.currency}"
            FitAmountText(
                text = (if (isIncome) "+" else Minus) + payment.amount.format(payment.currency) + currency,
                style = MaterialTheme.typography.rowAmount,
                color = if (isIncome) colors.income else colors.onSurface
            )
        }
    ) {
        Text(
            text = payment.title
                ?: payment.category?.name?.value
                ?: stringResource(if (isIncome) R.string.income else R.string.expense),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Immutable
internal data class ReserveSheetData(
    val reserve: Double,
    /** Null when the user hides it. */
    val totalBalance: Double?,
    val options: ImmutableList<Double>,
    val currency: String,
)

@Composable
internal fun BoxWithConstraintsScope.ReserveSheet(
    data: ReserveSheetData?,
    dismiss: () -> Unit,
    onSave: (Double) -> Unit,
) {
    val shown = rememberLastShown(data)
    var reserve by remember(shown) { mutableStateOf(shown?.reserve ?: 0.0) }
    var amountVisible by remember { mutableStateOf(false) }

    IvyModal(
        visible = data != null,
        dismiss = dismiss,
        PrimaryAction = {
            ModalSave(enabled = data != null) {
                onSave(reserve)
                dismiss()
            }
        }
    ) {
        ModalTitle(text = stringResource(R.string.reserve_balance))
        shown?.let {
            ReserveForm(
                data = it,
                reserve = reserve,
                onSelect = { selected -> reserve = selected },
                onOtherAmount = { amountVisible = true }
            )
        }
    }

    AmountModal(
        id = remember(shown, reserve) { UUID.randomUUID() },
        visible = amountVisible,
        currency = shown?.currency.orEmpty(),
        initialAmount = reserve,
        dismiss = { amountVisible = false }
    ) { reserve = it }
}

@Composable
internal fun ReserveForm(
    data: ReserveSheetData,
    reserve: Double,
    onSelect: (Double) -> Unit,
    onOtherAmount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isOther = reserve != 0.0 && reserve !in data.options
    Column(modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 12.dp)) {
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReserveOption(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.reserve_none),
                    selected = reserve == 0.0,
                    onClick = { onSelect(0.0) }
                )
                data.options.forEach { amount ->
                    ReserveOption(
                        modifier = Modifier.weight(1f),
                        text = reserveOptionText(amount, data.currency),
                        selected = reserve == amount,
                        onClick = { onSelect(amount) }
                    )
                }
            }
            ReserveOption(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("amount_balance"),
                text = if (isOther) {
                    amountText(reserve, data.currency)
                } else {
                    stringResource(R.string.reserve_other_amount)
                },
                selected = isOther,
                onClick = onOtherAmount
            )
        }
        data.totalBalance?.let { LeftToUse(left = it - reserve, currency = data.currency) }
    }
}

@Composable
private fun ReserveOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) colors.active else colors.chip)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        FitAmountText(
            text = text,
            style = MaterialTheme.typography.action.growsLess(),
            color = if (selected) colors.onActive else colors.onSurface,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun LeftToUse(left: Double, currency: String) {
    Row(
        modifier = Modifier.padding(start = 4.dp, top = 22.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(if (left < 0) R.string.below_reserve_by else R.string.reserve_left_to_use),
            style = MaterialTheme.typography.rowTitle.copy(fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FitAmountText(
            text = abs(left).format(currency),
            style = MaterialTheme.typography.rowAmount
        )
    }
}
