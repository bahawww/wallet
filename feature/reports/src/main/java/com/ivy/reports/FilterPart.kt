package com.ivy.reports

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.TagId
import com.ivy.legacy.datamodel.Account

/** One thing that limits a report. It is a chip, and a tap on the chip removes it. */
@Immutable
sealed interface FilterPart {
    data class OfType(val type: TransactionType) : FilterPart
    data class InCategory(val category: Category) : FilterPart
    data class InAccount(val account: Account) : FilterPart
    data class MinAmount(val amount: Double) : FilterPart
    data class MaxAmount(val amount: Double) : FilterPart
    data class Keyword(val text: String, val excluded: Boolean) : FilterPart
    data class Tagged(val tag: TagId, val excluded: Boolean) : FilterPart
    data object CountedTransfers : FilterPart
}

/**
 * The filter as the user edits it. Everything selected limits nothing, so here such a list is empty.
 * [toFilter] is the way back.
 */
internal fun ReportFilter.toDraft(accounts: List<Account>, categories: List<Category>): ReportFilter = copy(
    trnTypes = trnTypes.unlessAllOf(TransactionType.entries) { it },
    accounts = this.accounts.unlessAllOf(accounts) { it.id },
    categories = this.categories.unlessAllOf(categories) { it.id }
)

internal fun ReportFilter.toFilter(accounts: List<Account>, categories: List<Category>): ReportFilter {
    // "From 100 to 50" means the same amounts as "from 50 to 100"
    val swapped = minAmount != null && maxAmount != null && minAmount > maxAmount
    return copy(
        trnTypes = trnTypes.ifEmpty { TransactionType.entries },
        accounts = this.accounts.ifEmpty { accounts },
        categories = this.categories.ifEmpty { categories },
        minAmount = if (swapped) maxAmount else minAmount,
        maxAmount = if (swapped) minAmount else maxAmount
    )
}

private fun <T> List<T>.unlessAllOf(all: List<T>, id: (T) -> Any): List<T> {
    val ids = map(id).toSet()
    return if (all.all { id(it) in ids }) emptyList() else this
}

/** Of a draft. The period is not one of them, because a report always has one. */
internal fun ReportFilter.parts(): List<FilterPart> = buildList {
    trnTypes.mapTo(this) { FilterPart.OfType(it) }
    categories.mapTo(this) { FilterPart.InCategory(it) }
    accounts.mapTo(this) { FilterPart.InAccount(it) }
    minAmount?.let { add(FilterPart.MinAmount(it)) }
    maxAmount?.let { add(FilterPart.MaxAmount(it)) }
    includeKeywords.mapTo(this) { FilterPart.Keyword(it, excluded = false) }
    excludeKeywords.mapTo(this) { FilterPart.Keyword(it, excluded = true) }
    includedTags.mapTo(this) { FilterPart.Tagged(it, excluded = false) }
    excludedTags.mapTo(this) { FilterPart.Tagged(it, excluded = true) }
    if (countsTransfers && hasTransfers()) add(FilterPart.CountedTransfers)
}

/** Whether a draft lets transfers through. */
internal fun ReportFilter.hasTransfers(): Boolean =
    trnTypes.isEmpty() || TransactionType.TRANSFER in trnTypes

/** Adds or removes the [part] of a draft. */
internal fun ReportFilter.toggled(part: FilterPart): ReportFilter = when (part) {
    is FilterPart.OfType -> copy(trnTypes = trnTypes.toggled(part.type) { it })
    is FilterPart.InCategory -> copy(categories = categories.toggled(part.category) { it.id })
    is FilterPart.InAccount -> copy(accounts = accounts.toggled(part.account) { it.id })
    is FilterPart.MinAmount -> copy(minAmount = part.amount.takeIf { it != minAmount })
    is FilterPart.MaxAmount -> copy(maxAmount = part.amount.takeIf { it != maxAmount })
    is FilterPart.Keyword -> if (part.excluded) {
        copy(excludeKeywords = excludeKeywords.toggled(part.text) { it })
    } else {
        copy(includeKeywords = includeKeywords.toggled(part.text) { it })
    }

    is FilterPart.Tagged -> if (part.excluded) {
        copy(excludedTags = excludedTags.toggled(part.tag) { it })
    } else {
        copy(includedTags = includedTags.toggled(part.tag) { it })
    }

    FilterPart.CountedTransfers -> copy(countsTransfers = !countsTransfers)
}

private fun <T> List<T>.toggled(item: T, id: (T) -> Any?): List<T> =
    if (any { id(it) == id(item) }) filter { id(it) != id(item) } else this + item

/** Everything in the same period. */
internal fun ReportFilter.withoutParts(): ReportFilter =
    ReportFilter.emptyFilter(currency).copy(id = id, period = period)
