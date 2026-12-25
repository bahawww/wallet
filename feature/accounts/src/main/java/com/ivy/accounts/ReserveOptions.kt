package com.ivy.accounts

import com.ivy.legacy.utils.THOUSAND
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.shortenAmount
import com.ivy.wallet.domain.data.IvyCurrency
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

private const val Rupiah = "IDR"
private const val UsualInRupiah = 1_000_000.0

// Of the total balance
private const val UsualPart = 0.1
private const val SmallestUsual = 10.0
private const val UsualWithoutBalance = 100.0

/**
 * Three amounts to choose from, each twice the one before it. The value of a currency is not known
 * here, so other currencies than the rupiah get round amounts around a tenth of the [total].
 */
internal fun reserveOptions(total: Double, currency: String): ImmutableList<Double> {
    val usual = when {
        currency == Rupiah -> UsualInRupiah
        IvyCurrency.isCrypto(currency) -> if (total > 0) roundDown(total * UsualPart) else 1.0
        total > 0 -> roundDown(total * UsualPart).coerceAtLeast(SmallestUsual)
        else -> UsualWithoutBalance
    }
    return persistentListOf(usual / 2, usual, usual * 2)
}

/** To 1, 2 or 5 and zeros. */
@Suppress("MagicNumber")
private fun roundDown(amount: Double): Double {
    val unit = 10.0.pow(floor(log10(amount)))
    val first = amount / unit
    return unit * when {
        first >= 5 -> 5
        first >= 2 -> 2
        else -> 1
    }
}

/** Short enough for four of them in a row. */
internal fun reserveOptionText(amount: Double, currency: String): String =
    if (IvyCurrency.isCrypto(currency) && amount < THOUSAND) {
        amount.format(currency)
    } else {
        shortenAmount(amount, currency)
    }
