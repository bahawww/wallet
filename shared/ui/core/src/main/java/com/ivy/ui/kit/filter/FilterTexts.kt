@file:Suppress("DataClassTypedIDs")

package com.ivy.ui.kit.filter

import android.content.res.Resources
import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.domain.money.TransactionFilter
import com.ivy.ui.R
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitSymbol
import java.math.BigDecimal
import java.util.Locale
import java.util.UUID

/** What a chip stands for ([FilterChip.key]). [without] takes it off a filter. */
@Immutable
sealed interface FilterChipKey {
    data class OfType(val type: TransactionType) : FilterChipKey
    data class InCategory(val id: UUID?) : FilterChipKey
    data class InAccount(val id: UUID) : FilterChipKey
    data object MinAmount : FilterChipKey
    data object MaxAmount : FilterChipKey
    data class Word(val text: String, val isExcluded: Boolean) : FilterChipKey
    data class Tag(val id: UUID, val isExcluded: Boolean) : FilterChipKey

    /** "Transfer dihitung". Not a part of the filter: the page switches it off itself. */
    data object CountedTransfers : FilterChipKey
}

/**
 * The draft as it is used and counted: a part with everything of [choices] chosen limits nothing, no amount below 1 is
 * a limit, and "from 100 to 50" is "from 50 to 100".
 */
fun TransactionFilter.tidied(choices: FilterChoices): TransactionFilter {
    val everyCategory: List<UUID?> = choices.categories.map { it.id } + null
    val everyAccount = choices.accounts.map { it.id }
    val (min, max) = orderedLimits()
    return copy(
        types = if (types.containsAll(TransactionType.entries)) emptySet() else types,
        categories = if (categories.containsAll(everyCategory)) emptySet() else categories,
        accounts = if (everyAccount.isNotEmpty() && accounts.containsAll(everyAccount)) emptySet() else accounts,
        minAmount = min,
        maxAmount = max,
    )
}

/** Without what the chip with [key] stands for. */
@Suppress("CyclomaticComplexMethod")
fun TransactionFilter.without(key: FilterChipKey): TransactionFilter = when (key) {
    is FilterChipKey.OfType -> copy(types = types - key.type)
    is FilterChipKey.InCategory -> copy(categories = categories.filterTo(mutableSetOf()) { it != key.id })
    is FilterChipKey.InAccount -> copy(accounts = accounts - key.id)
    FilterChipKey.MinAmount -> copy(minAmount = null, maxAmount = orderedLimits().second)
    FilterChipKey.MaxAmount -> copy(minAmount = orderedLimits().first, maxAmount = null)
    is FilterChipKey.Word -> if (key.isExcluded) {
        copy(withoutWords = withoutWords - key.text)
    } else {
        copy(words = words - key.text)
    }

    is FilterChipKey.Tag -> if (key.isExcluded) {
        copy(withoutTags = withoutTags - key.id)
    } else {
        copy(tags = tags - key.id)
    }

    FilterChipKey.CountedTransfers -> this
}

/** The types in the order the sheet and the chips show them. */
internal val TypeOrder = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)

/** A limit of the amount as it is written: "50.000", with the symbol for another currency than rupiah. */
fun filterAmount(value: BigDecimal, currency: String, locale: Locale): String =
    limitSymbol(currency) + kitAmount(value.toDouble(), currency, locale)

internal fun limitSymbol(currency: String): String = if (currency == "IDR") "" else kitSymbol(currency)

/**
 * The chips of an applied filter, in the order of the sheet; the period is none of them. [amount] writes a limit:
 * [filterAmount], or six dots while Hide saldo is on. [countsTransfers] only of Laporan.
 */
fun filterChips(
    resources: Resources,
    filter: TransactionFilter,
    choices: FilterChoices,
    countsTransfers: Boolean,
    amount: (BigDecimal) -> String,
): List<FilterChip> {
    val used = filter.tidied(choices)
    return typeChips(resources, used) +
        itemChips(resources, used, choices) +
        limitChips(resources, used, amount) +
        wordChips(resources, used) +
        tagChips(resources, used, choices) +
        listOfNotNull(
            FilterChip(
                resources.getString(R.string.k3_filter_transfers_counted),
                FilterChipKey.CountedTransfers,
            ).takeIf { countsTransfers && used.hasTransfers() }
        )
}

/** Whether transfers come through, so "Hitung transfer" has something to count. */
internal fun TransactionFilter.hasTransfers(): Boolean = types.isEmpty() || TransactionType.TRANSFER in types

internal fun TransactionType.filterName(): Int = when (this) {
    TransactionType.EXPENSE -> R.string.k3_common_expense
    TransactionType.INCOME -> R.string.k3_common_income
    TransactionType.TRANSFER -> R.string.k3_common_transfer
}

/** The row "Jumlah", null = no limit. */
internal fun amountWords(
    resources: Resources,
    filter: TransactionFilter,
    amount: (BigDecimal) -> String,
): String? {
    val min = filter.minAmount.asLimit()
    val max = filter.maxAmount.asLimit()
    return when {
        min != null && max != null -> resources.getString(R.string.k3_filter_between, amount(min), amount(max))
        min != null -> resources.getString(R.string.k3_filter_from, amount(min))
        max != null -> resources.getString(R.string.k3_filter_until, amount(max))
        else -> null
    }
}

/** The row "Kata": "kopi, warung, tanpa kantor", null = none. */
internal fun wordWords(resources: Resources, filter: TransactionFilter): String? =
    (filter.words + filter.withoutWords.map { resources.getString(R.string.k3_filter_without_inline, it) })
        .joinToString()
        .ifEmpty { null }

/** The row "Tag": "#Kuliah, tanpa #Kerja", null = none. */
internal fun tagRowWords(resources: Resources, filter: TransactionFilter, choices: FilterChoices): String? {
    val wanted = filter.tags.map { tagWords(resources, it, choices) }
    val unwanted = filter.withoutTags.map {
        resources.getString(R.string.k3_filter_without_inline, tagWords(resources, it, choices))
    }
    return (wanted + unwanted).joinToString().ifEmpty { null }
}

/** "#Kuliah"; a deleted tag stays in the filter as "Tag dihapus". */
private fun tagWords(resources: Resources, id: UUID, choices: FilterChoices): String =
    choices.tags.firstOrNull { it.id == id }
        ?.let { resources.getString(R.string.k3_filter_tag, it.name) }
        ?: resources.getString(R.string.k3_filter_tag_deleted)

/** Categories as the sheet shows them: the ones of the expenses first. */
internal fun FilterChoices.categoryChoices(): List<Pair<UUID?, String?>> =
    categories.sortedBy { it.type != TransactionType.EXPENSE }.map { it.id to it.name } + (null to null)

private fun BigDecimal?.asLimit(): BigDecimal? = this?.takeIf { it.signum() > 0 }

private fun TransactionFilter.orderedLimits(): Pair<BigDecimal?, BigDecimal?> {
    val min = minAmount.asLimit()
    val max = maxAmount.asLimit()
    return if (min != null && max != null && min > max) max to min else min to max
}

private fun typeChips(resources: Resources, filter: TransactionFilter): List<FilterChip> =
    TypeOrder.filter { it in filter.types }.map {
        FilterChip(resources.getString(it.filterName()), FilterChipKey.OfType(it))
    }

private fun itemChips(
    resources: Resources,
    filter: TransactionFilter,
    choices: FilterChoices,
): List<FilterChip> {
    val categories = choices.categoryChoices().filter { it.first in filter.categories }.map { (id, name) ->
        FilterChip(
            name ?: resources.getString(R.string.k3_common_no_category),
            FilterChipKey.InCategory(id),
        )
    }
    val accounts = choices.accounts.filter { it.id in filter.accounts }.map {
        FilterChip(it.name, FilterChipKey.InAccount(it.id))
    }
    return categories + accounts
}

private fun limitChips(
    resources: Resources,
    filter: TransactionFilter,
    amount: (BigDecimal) -> String,
): List<FilterChip> = listOfNotNull(
    filter.minAmount?.let {
        FilterChip(resources.getString(R.string.k3_filter_from, amount(it)), FilterChipKey.MinAmount)
    },
    filter.maxAmount?.let {
        FilterChip(resources.getString(R.string.k3_filter_until, amount(it)), FilterChipKey.MaxAmount)
    },
)

private fun wordChips(resources: Resources, filter: TransactionFilter): List<FilterChip> =
    filter.words.map { FilterChip(it, FilterChipKey.Word(it, isExcluded = false)) } +
        filter.withoutWords.map {
            FilterChip(
                resources.getString(R.string.k3_filter_without, it),
                FilterChipKey.Word(it, isExcluded = true),
            )
        }

private fun tagChips(
    resources: Resources,
    filter: TransactionFilter,
    choices: FilterChoices,
): List<FilterChip> =
    filter.tags.map {
        FilterChip(tagWords(resources, it, choices), FilterChipKey.Tag(it, isExcluded = false))
    } + filter.withoutTags.map {
        FilterChip(
            resources.getString(R.string.k3_filter_without, tagWords(resources, it, choices)),
            FilterChipKey.Tag(it, isExcluded = true),
        )
    }
