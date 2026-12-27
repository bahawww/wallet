package com.ivy.domain.money

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.model.getFromValue
import com.ivy.data.model.isOpening
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

/** One filter for the lists, CSV and PDF of Laporan, Kategori and Tren. Empty or null means all. */
data class TransactionFilter(
    val range: DayRange? = null,
    val types: Set<TransactionType> = emptySet(),
    /** Null is "without a category". */
    val categories: Set<UUID?> = emptySet(),
    val accounts: Set<UUID> = emptySet(),
    /** In the base currency, included. Zero is no limit, and the two can be in any order. */
    val minAmount: BigDecimal? = null,
    val maxAmount: BigDecimal? = null,
    val words: List<String> = emptyList(),
    val withoutWords: List<String> = emptyList(),
    val tags: Set<UUID> = emptySet(),
    val withoutTags: Set<UUID> = emptySet(),
)

fun InsightFilter.within(range: DayRange?): TransactionFilter =
    TransactionFilter(range = range, categories = categories, accounts = accounts)

/**
 * In the same order, also what is not paid yet, never an opening balance. [knownCategories]: a deleted
 * category counts as "without a category". Amounts are compared with the [decimals] of the base currency.
 */
fun List<Transaction>.matching(
    filter: TransactionFilter,
    knownCategories: Set<UUID>,
    dayOf: (Instant) -> LocalDate,
    toBase: (PositiveValue) -> BigDecimal?,
    decimals: Int,
): List<Transaction> {
    val limits = listOfNotNull(filter.minAmount, filter.maxAmount).filter { it.signum() > 0 }
    val isSwapped = limits.size == 2 && limits.first() > limits.last()
    val min = (if (isSwapped) filter.maxAmount else filter.minAmount)?.takeIf { it.signum() > 0 }
    val max = (if (isSwapped) filter.minAmount else filter.maxAmount)?.takeIf { it.signum() > 0 }
    val words = filter.words.clean()
    val withoutWords = filter.withoutWords.clean()

    fun Transaction.isInAmount(): Boolean {
        if (min == null && max == null) return true
        val amount = (toBase(getFromValue()) ?: BigDecimal.ZERO).setScale(decimals, RoundingMode.HALF_UP)
        return (min == null || amount >= min) && (max == null || amount <= max)
    }

    fun Transaction.hasText(): Boolean {
        if (words.isEmpty() && withoutWords.isEmpty()) return true
        // Not joined: a word must not match over the end of the title
        val texts = listOfNotNull(title?.value, description?.value).map { it.lowercase(Locale.ROOT) }
        fun has(word: String) = texts.any { word in it }
        return (words.isEmpty() || words.any(::has)) && withoutWords.none(::has)
    }

    fun Transaction.isTagged(): Boolean {
        val ids = tags.map { it.value }
        return (filter.tags.isEmpty() || ids.any { it in filter.tags }) && ids.none { it in filter.withoutTags }
    }

    return filter {
        !it.id.isOpening &&
            (filter.range == null || dayOf(it.time) in filter.range) &&
            (filter.types.isEmpty() || it.type() in filter.types) &&
            it.isInAccount(filter.accounts) &&
            it.isInCategory(filter.categories, knownCategories) &&
            it.isTagged() && it.hasText() && it.isInAmount()
    }
}

private fun List<String>.clean(): List<String> =
    map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }

private fun Transaction.type(): TransactionType = when (this) {
    is Expense -> TransactionType.EXPENSE
    is Income -> TransactionType.INCOME
    is Transfer -> TransactionType.TRANSFER
}

private fun Transaction.isInAccount(accounts: Set<UUID>): Boolean = accounts.isEmpty() || when (this) {
    is Expense -> account.value in accounts
    is Income -> account.value in accounts
    is Transfer -> fromAccount.value in accounts || toAccount.value in accounts
}

/** A transfer mostly has no category, so it does not belong to a list of some of them. */
private fun Transaction.isInCategory(categories: Set<UUID?>, known: Set<UUID>): Boolean {
    if (categories.isEmpty()) return true
    val id = category?.value?.takeIf(known::contains)
    return if (this is Transfer && id == null) false else id in categories
}
