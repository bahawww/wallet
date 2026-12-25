package com.ivy.legacy.ui.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.ivy.design.system.PartsOfTotal
import com.ivy.design.system.partOfTotal
import com.ivy.legacy.data.model.AccountData
import com.ivy.ui.component.StripPart
import com.ivy.ui.component.visibleShares
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** A part of the total balance. Its place in the list says which tone it has. */
@Immutable
data class PartOfTotal(
    /** One account, or all that are too small for a part of their own */
    val accounts: ImmutableList<UUID>,
    /** Null for the accounts that share a part */
    val name: String?,
    /** In the base currency */
    val amount: Double,
)

/**
 * The accounts in the total from large to small. With more than four, the smallest share the last
 * part, so that the tones stay apart and the list fits.
 */
fun partsOfTotal(accounts: List<AccountData>, baseCurrency: String): ImmutableList<PartOfTotal> {
    val parts = accounts
        .filter { it.account.includeInBalance }
        .mapNotNull { data ->
            // Without an exchange rate the balance can't be compared with the others
            val balance = data.balanceBaseCurrency
                ?: data.balance.takeIf { data.account.asset.code == baseCurrency }
            balance?.let {
                PartOfTotal(
                    accounts = listOf(data.account.id.value).toImmutableList(),
                    name = data.account.name.value,
                    amount = it
                )
            }
        }
        .sortedByDescending { it.amount }
    if (parts.size <= PartsOfTotal) return parts.toImmutableList()

    val rest = parts.drop(PartsOfTotal - 1)
    return parts.take(PartsOfTotal - 1)
        .plus(
            PartOfTotal(
                accounts = rest.flatMap { it.accounts }.toImmutableList(),
                name = null,
                amount = rest.sumOf { it.amount }
            )
        )
        .toImmutableList()
}

/** The parts with their tones, for a strip. */
@Composable
fun stripOf(parts: ImmutableList<PartOfTotal>): ImmutableList<StripPart> {
    val colors = MaterialTheme.colorScheme
    return remember(parts, colors) {
        val shares = visibleShares(parts.map { it.amount })
        parts.mapIndexed { index, part ->
            StripPart(
                key = if (part.name == null) RestKey else part.accounts.first().toString(),
                share = shares[index],
                color = colors.partOfTotal(index)
            )
        }.toImmutableList()
    }
}

private const val RestKey = "rest"
