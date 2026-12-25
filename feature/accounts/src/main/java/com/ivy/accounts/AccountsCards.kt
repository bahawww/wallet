package com.ivy.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.partOfTotal
import com.ivy.design.system.rowAmount
import com.ivy.design.system.rowDetail
import com.ivy.design.system.rowTitle
import com.ivy.design.system.rowValue
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.ui.component.AccountIcon
import com.ivy.legacy.ui.component.PartOfTotal
import com.ivy.legacy.ui.component.listItemMotion
import com.ivy.legacy.ui.component.partsOfTotal
import com.ivy.legacy.ui.component.stripOf
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.IconCircleSize
import com.ivy.ui.component.PartsStrip
import com.ivy.ui.component.WalletCard
import com.ivy.ui.component.cardBackground
import com.ivy.ui.component.rowDivider
import java.util.UUID
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap

@Immutable
internal data class AccountGroups(
    val inTotal: ImmutableList<AccountData>,
    val excluded: ImmutableList<AccountData>,
    /** Empty when there is nothing to divide. */
    val parts: ImmutableList<PartOfTotal>,
    /** The place in the [parts] of every account that is visible in the strip. */
    val partOf: ImmutableMap<UUID, Int>,
)

internal fun accountGroups(accounts: List<AccountData>, baseCurrency: String): AccountGroups {
    val (inTotal, excluded) = accounts.partition { it.account.includeInBalance }
    val parts = partsOfTotal(accounts, baseCurrency)
        .takeIf { parts -> parts.count { it.amount > 0 } > 1 }
        ?: persistentListOf()
    return AccountGroups(
        inTotal = inTotal.toImmutableList(),
        excluded = excluded.toImmutableList(),
        parts = parts,
        partOf = parts
            .flatMapIndexed { index, part ->
                part.accounts.filter { part.amount > 0 }.map { it to index }
            }
            .toMap()
            .toImmutableMap()
    )
}

/** What of the total balance is spoken for. A row without an action is not there. */
@Composable
internal fun FreeBalanceCard(
    state: AccountsState,
    onDuePayments: (() -> Unit)?,
    onReserve: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    WalletCard(modifier) {
        onDuePayments?.let {
            FreeBalanceRow(
                label = stringResource(R.string.after_planned_payments),
                amount = amountText(state.balanceAfterDuePayments, state.baseCurrency),
                onClick = it
            )
        }
        onReserve?.let {
            FreeBalanceRow(
                modifier = if (onDuePayments != null) Modifier.rowDivider(CardPadding) else Modifier,
                label = stringResource(R.string.reserve_balance),
                amount = amountText(state.reserve, state.baseCurrency).takeIf { state.reserve > 0 },
                onClick = it
            )
        }
    }
}

@Composable
private fun FreeBalanceRow(
    label: String,
    amount: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typography = MaterialTheme.typography
    val amountContent = @Composable {
        FitAmountText(
            text = amount ?: stringResource(R.string.reserve_none),
            style = if (amount != null) typography.rowAmount else typography.rowValue
        )
    }
    val isLong = isLong(amount.orEmpty())
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 58.dp)
            .padding(start = CardPadding, top = 10.dp, end = 12.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = typography.rowValue)
            if (isLong) amountContent()
        }
        if (!isLong) amountContent()
        Icon(
            modifier = Modifier.size(20.dp),
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** One card with the accounts of the total balance, and one with the others. */
internal fun LazyListScope.accounts(
    groups: AccountGroups,
    baseCurrency: String,
    onClick: (AccountData) -> Unit,
) {
    val hasStrip = groups.parts.isNotEmpty()
    if (hasStrip) {
        item(key = "strip") {
            PartsStrip(
                modifier = Modifier
                    .cardBackground(index = 0, count = groups.inTotal.size + 1)
                    .padding(start = CardPadding, top = 18.dp, end = CardPadding, bottom = 8.dp),
                parts = stripOf(groups.parts)
            )
        }
    }
    val rowsAbove = if (hasStrip) 1 else 0
    accountRows(
        accounts = groups.inTotal,
        rowsAbove = rowsAbove,
        partOf = groups.partOf.takeIf { hasStrip },
        baseCurrency = baseCurrency,
        onClick = onClick
    )
    if (groups.excluded.isNotEmpty()) {
        item(key = "excluded") { GroupTitle(text = stringResource(R.string.not_in_total_balance)) }
        accountRows(
            accounts = groups.excluded,
            rowsAbove = 0,
            partOf = null,
            baseCurrency = baseCurrency,
            onClick = onClick
        )
    }
}

/** The rows below a strip have dots: [partOf] is null when there is none. */
private fun LazyListScope.accountRows(
    accounts: ImmutableList<AccountData>,
    rowsAbove: Int,
    partOf: ImmutableMap<UUID, Int>?,
    baseCurrency: String,
    onClick: (AccountData) -> Unit,
) {
    itemsIndexed(
        items = accounts,
        key = { _, data -> data.account.id.value },
        contentType = { _, _ -> "account" }
    ) { index, data ->
        AccountRow(
            modifier = listItemMotion()
                .cardBackground(index = index + rowsAbove, count = accounts.size + rowsAbove)
                .then(if (index > 0) Modifier.rowDivider(NameStart) else Modifier),
            data = data,
            baseCurrency = baseCurrency,
            dotColor = partOf?.let { parts ->
                parts[data.account.id.value]
                    ?.let { MaterialTheme.colorScheme.partOfTotal(it) }
                    ?: Color.Transparent
            },
            onClick = { onClick(data) }
        )
    }
}

/** The dot says which part of the strip the account is. */
@Composable
private fun AccountRow(
    data: AccountData,
    baseCurrency: String,
    dotColor: Color?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val account = data.account
    val currency = account.asset.code
    val balance = if (currency == baseCurrency) {
        amountText(data.balance, currency)
    } else {
        "${amountText(data.balance, currency)} $currency"
    }
    val inBaseCurrency = data.balanceBaseCurrency
        ?.takeIf { currency != baseCurrency }
        ?.let { amountText(it, baseCurrency) }
    val isLong = isLong(balance) || isLong(inBaseCurrency.orEmpty())
    val balanceContent = @Composable {
        Balance(balance, inBaseCurrency, if (isLong) Alignment.Start else Alignment.End)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 66.dp)
            .padding(start = IconStart, top = 11.dp, end = CardPadding, bottom = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(IconGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccountIcon(iconName = account.icon?.id)
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(DotGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                dotColor?.let {
                    Spacer(
                        Modifier
                            .size(DotSize)
                            .background(color = it, shape = CircleShape)
                    )
                }
                Text(
                    text = account.name.value,
                    style = MaterialTheme.typography.rowTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isLong) {
                Box(Modifier.padding(start = if (dotColor != null) DotSize + DotGap else 0.dp)) {
                    balanceContent()
                }
            }
        }
        if (!isLong) balanceContent()
    }
}

@Composable
private fun Balance(balance: String, inBaseCurrency: String?, alignment: Alignment.Horizontal) {
    Column(horizontalAlignment = alignment) {
        FitAmountText(text = balance, style = MaterialTheme.typography.rowAmount)
        inBaseCurrency?.let {
            FitAmountText(
                modifier = Modifier.testTag("baseCurrencyEquivalent"),
                text = it,
                style = MaterialTheme.typography.rowDetail,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** A long amount goes below the text of its row, or it leaves no space for the text. */
@Composable
private fun isLong(amount: String): Boolean =
    amount.length * LocalDensity.current.fontScale > MaxCharsAtEnd

internal fun amountText(amount: Double, currency: String): String =
    (if (amount < 0) Minus else "") + abs(amount).format(currency)

private const val MaxCharsAtEnd = 16
private val CardPadding = 16.dp
private val IconStart = 14.dp
private val IconGap = 14.dp
private val DotSize = 8.dp
private val DotGap = 8.dp
private val NameStart = IconStart + IconCircleSize + IconGap
