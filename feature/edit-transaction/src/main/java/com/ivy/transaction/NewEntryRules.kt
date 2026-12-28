package com.ivy.transaction

import androidx.compose.runtime.Immutable
import com.ivy.data.model.CategoryId
import com.ivy.data.model.AccountId
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.Transfer
import com.ivy.data.model.isOpening
import com.ivy.data.model.looksLikeFeeId
import com.ivy.domain.money.currencyDecimals
import com.ivy.domain.money.effectOn
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

/** A transaction with a name, for the suggestions of the next one. */
@Immutable
data class NameUse(val title: String, val category: CategoryId?, val account: AccountId)

/** What only the form of a new entry shows. */
@Immutable
data class NewEntryData(
    /** In the currency of each account, null while summed. One without a filled balance is left out. */
    val balances: ImmutableMap<UUID, Double>?,
    /** The names of the same type, newest first. Empty when suggestions are off. */
    val names: ImmutableList<NameUse>,
    val tagUses: ImmutableMap<UUID, Int>,
    /** The accounts from the one with the most money. */
    val accountOrder: ImmutableList<UUID>,
    /** Made in the TagSheet, which marks them. */
    val madeTags: ImmutableList<TagId>,
    val isRateTyped: Boolean,
    /** Counts the templates that were used: the keypad starts again with their amount. */
    val fill: Int,
) {
    companion object {
        val Empty = NewEntryData(
            balances = null,
            names = persistentListOf(),
            tagUses = persistentMapOf(),
            accountOrder = persistentListOf(),
            madeTags = persistentListOf(),
            isRateTyped = false,
            fill = 0,
        )
    }
}

enum class AccountSide { Source, Destination }

enum class TemplateResult { Saved, SavedWithoutFee, Exists, Failed }

private const val NamesMax = 10
private const val SameCategory = 100
private const val SameAccount = 10
private const val StartsWith = 1000

/** The names to pick (QuickNames of 04): the most used first, those of this category and account before. */
internal fun suggestNames(
    uses: List<NameUse>,
    typed: String,
    category: UUID?,
    account: UUID?,
): List<String> {
    val text = typed.trim().lowercase()
    return uses.groupBy { it.title.trim().lowercase() }
        .filterKeys { text in it }
        .map { (name, same) ->
            var score = same.size
            if (category != null && same.any { it.category?.value == category }) score += SameCategory
            if (same.any { it.account.value == account }) score += SameAccount
            if (text.isNotEmpty() && name.startsWith(text)) score += StartsWith
            same.first().title.trim() to score
        }
        // Stable: of two with the same score the newer one stays first
        .sortedByDescending { it.second }
        .take(NamesMax)
        .map { it.first }
}

/** The history that names are suggested from, without opening balances and admin fees. Newest first. */
internal fun namesByType(history: List<Transaction>): Map<TransactionType, List<NameUse>> =
    history.asSequence()
        .filterNot { it.id.isOpening || TransactionId(it.id.value).looksLikeFeeId() }
        .sortedByDescending { it.time }
        .mapNotNull { transaction ->
            val title = transaction.title?.value ?: return@mapNotNull null
            val (type, account) = when (transaction) {
                is Expense -> TransactionType.EXPENSE to transaction.account
                is Income -> TransactionType.INCOME to transaction.account
                is Transfer -> TransactionType.TRANSFER to transaction.fromAccount
            }
            type to NameUse(title, transaction.category, account)
        }
        .groupBy({ it.first }, { it.second })

/** What is on each of the [accounts] today, in its own currency. Unpaid and later ones do not count. */
internal fun balancesOf(
    history: List<Transaction>,
    accounts: Set<UUID>,
    today: LocalDate,
    dayOf: (Instant) -> LocalDate,
): Map<UUID, Double> {
    val sums = accounts.associateWithTo(HashMap()) { BigDecimal.ZERO }
    history.filter { it.settled && dayOf(it.time) <= today }.forEach { transaction ->
        val touched = when (transaction) {
            is Expense -> setOf(transaction.account.value)
            is Income -> setOf(transaction.account.value)
            is Transfer -> setOf(transaction.fromAccount.value, transaction.toAccount.value)
        }
        touched.filter { it in accounts }.forEach { id ->
            val effect = transaction.effectOn(setOf(id)) { it.amount.value.toBigDecimal() }
            sums[id] = sums.getValue(id) + effect
        }
    }
    return sums.mapValues { it.value.toDouble() }
}

/** More digits than this are noise of the division that made a rate. */
private val RatePrecision = MathContext(12)

/** [amount] at [rate], which is destination per source, rounded to what [currency] has. */
internal fun convertedTo(amount: Double, rate: Double, currency: String): Double =
    BigDecimal.valueOf(amount * rate)
        .round(RatePrecision)
        .setScale(currencyDecimals(currency), RoundingMode.HALF_UP)
        .toDouble()

/**
 * A rate as it is written, "1 [of] = [value] [to]": [of] is the currency that is not the [base], or
 * the source of two foreign ones. [value] null = there is no rate.
 */
@Immutable
data class RateQuote(val of: String, val to: String, val value: Double?)

/** @param rate destination per source, as it is stored. 0 = there is none. */
internal fun quoteOf(from: String, destination: String, base: String, rate: Double): RateQuote {
    val isInverse = from == base
    val value = rate.takeIf { it > 0 }?.let { if (isInverse) 1 / it else it }
    return RateQuote(
        of = if (isInverse) destination else from,
        to = if (isInverse) from else destination,
        value = value?.let { BigDecimal.valueOf(it).round(RatePrecision).toDouble() },
    )
}

/** Destination per source, from a [value] that was typed for "1 X = value". */
internal fun rateOfQuote(value: Double, from: String, base: String): Double =
    if (from == base) 1 / value else value

/** What stays on the source account, only when this entry takes it below zero. */
internal fun leftAfter(balance: Double?, amount: Double, fee: Double): Double? {
    if (balance == null || balance < 0) return null
    val left = BigDecimal.valueOf(balance) - BigDecimal.valueOf(amount) - BigDecimal.valueOf(fee)
    return left.toDouble().takeIf { left.signum() < 0 }
}
