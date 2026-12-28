package com.ivy.search

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.legacy.ui.kit.toDays
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.model.TxUi
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import java.math.BigDecimal
import java.time.ZoneId
import java.util.Locale
import kotlin.math.min

internal const val PageRows = 50

/** How far into the second line of a row a word can still be seen. */
private const val LineRoom = 24

private val NumberQuery = Regex("""(rp)?[\d.,\s]+""", RegexOption.IGNORE_CASE)
private val Spaces = Regex("""\s+""")

/** One transaction as the search reads it. [shown] = what its row says, [text] = all it can be found by; lower case. */
internal data class SearchDoc(
    val row: TxUi,
    val shown: String,
    val note: String?,
    val tags: String?,
    val subscription: String?,
    val text: String,
    val digits: List<String>,
    /** In the currency of the app, an expense below 0, a transfer not signed. Null without a rate. */
    val value: Double?,
)

internal class SearchBooks(
    val accounts: Map<AccountId, Account>,
    val categories: Map<CategoryId, Category>,
    val tags: Map<TagId, Tag>,
    val zone: ZoneId,
    val colored: Boolean,
    val toBase: (PositiveValue) -> BigDecimal?,
)

/** The settled transactions, newest first. */
internal fun searchIndex(transactions: List<Transaction>, books: SearchBooks, words: SearchWords): List<SearchDoc> =
    transactions.filter { it.settled }
        .sortedByDescending { it.time }
        .map { it.toDoc(books, words) }

private fun Transaction.toDoc(books: SearchBooks, words: SearchWords): SearchDoc {
    val row = toUi(books.accounts, books.categories, books.zone, books.colored)
    val amounts = when (this) {
        is Income -> listOf(value)
        is Expense -> listOf(value)
        is Transfer -> listOf(fromValue, toValue).distinct()
    }
    val transfer = words.transfer.takeIf { this is Transfer }
    val shown = listOfNotNull(row.title, row.category, transfer, row.account, row.toAccount)
        .joinToString("\n")
        .lowercase()
    val note = description?.value
    val tagLine = tags.mapNotNull { books.tags[it]?.name?.value }.joinToString { "#$it" }.ifEmpty { null }
    val subscription = metadata.recurringRuleId?.let {
        val month = (metadata.paidForDateTime ?: time).atZone(books.zone).monthValue
        words.subscriptions[month - 1]
    }
    val value = books.toBase(amounts.first())?.toDouble()
    return SearchDoc(
        row = row,
        shown = shown,
        note = note,
        tags = tagLine,
        subscription = subscription,
        text = listOfNotNull(shown, note, tagLine, subscription).joinToString("\n").lowercase(),
        digits = amounts.map { amount ->
            kitAmount(amount.amount.value, amount.asset.code, Locale.ROOT, KitSign.None).filter(Char::isDigit)
        },
        value = if (this is Expense) value?.unaryMinus() else value,
    )
}

/** Null when nothing is typed. [limit] rows, and then to the end of the last day. */
internal fun searchResult(docs: List<SearchDoc>, query: String, limit: Int): SearchResult? {
    val typed = query.trim()
    if (typed.isEmpty()) return null
    // A number looks for the start of an amount, everything else for words
    val digits = typed.takeIf(NumberQuery::matches)?.filter(Char::isDigit)?.ifEmpty { null }
    val words = if (digits == null) typed.split(Spaces) else emptyList()
    val lower = words.map { it.lowercase() }
    val matches = if (digits != null) {
        docs.filter { doc -> doc.digits.any { it.startsWith(digits) } }
    } else {
        docs.filter { doc -> lower.all { it in doc.text } }
    }

    var end = min(limit, matches.size)
    while (end in 1 until matches.size && matches[end].row.date == matches[end - 1].row.date) end++
    val page = matches.subList(0, end)

    val isTransfersOnly = matches.isNotEmpty() && matches.all { it.row.type == TransactionType.TRANSFER }
    val values = page.associate { it.row.id to it.value }
    return SearchResult(
        count = matches.size,
        total = matches
            .filter { isTransfersOnly || it.row.type != TransactionType.TRANSFER }
            .sumOf { it.value ?: 0.0 },
        isTransfersOnly = isTransfersOnly,
        days = page.map { it.row }
            .toDays { tx -> values[tx.id].takeIf { tx.type != TransactionType.TRANSFER } }
            .toImmutableList(),
        words = words.toImmutableList(),
        notes = page.mapNotNull { doc -> doc.found(lower)?.let { doc.row.id to it } }.toMap().toImmutableMap(),
        hasMore = end < matches.size,
    )
}

/** The note, the tags or the subscription, when a word is only there. */
private fun SearchDoc.found(words: List<String>): String? {
    val missing = words.filter { it !in shown }
    if (missing.isEmpty()) return null
    val place = listOfNotNull(note, tags, subscription)
        .firstOrNull { text -> missing.any { text.contains(it, ignoreCase = true) } }
    return place?.let { fromWord(it, missing) }
}

/** [text] from a later word on, when the first word that matches would be past the end of the line. */
private fun fromWord(text: String, words: List<String>): String {
    val line = text.replace(Spaces, " ").trim()
    val first = words.map { it to line.indexOf(it, ignoreCase = true) }
        .filter { it.second >= 0 }
        .minByOrNull { it.second }
    val start = first?.let { (word, at) -> cutAt(line, at, at + word.length - LineRoom) } ?: 0
    return if (start == 0) line else "\u2026" + line.substring(start)
}

/** Where the line starts so that a word at [at] is in it, [over] = how far it ends past the line. */
private fun cutAt(line: String, at: Int, over: Int): Int {
    if (over <= 0) return 0
    val space = line.indexOf(' ', over - 1)
    return if (space in 0 until at) space + 1 else line.lastIndexOf(' ', at) + 1
}
