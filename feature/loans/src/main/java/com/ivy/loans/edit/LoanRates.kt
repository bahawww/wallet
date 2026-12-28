package com.ivy.loans.edit

import androidx.compose.runtime.Immutable
import com.ivy.domain.money.LoanStep
import com.ivy.domain.money.movedLoan
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** What one of each currency is in [base]. A currency without a rate is missing. */
@Immutable
data class LoanRates(val base: String, val values: Map<String, BigDecimal>)

internal fun LoanRates.valueOf(currency: String): BigDecimal? =
    if (currency == base) BigDecimal.ONE else values[currency]

/** The currency of the Kurs row: that of the account, or of the loan when the account has that of the app. */
internal fun rateCurrency(account: String, loan: String, base: String): String =
    if (account != base) account else loan

/** What one of the currency of the account and one of the loan are in that of the app. */
@Immutable
data class Exchange(val account: BigDecimal, val loan: BigDecimal)

/** [manual] stands for [rateCurrency] in place of the rate of today. Null = a rate is missing. */
internal fun exchangeOf(account: String, loan: String, rates: LoanRates, manual: BigDecimal?): Exchange? {
    val rated = rateCurrency(account, loan, rates.base)
    fun value(currency: String) = manual?.takeIf { currency == rated } ?: rates.valueOf(currency)
    val ofAccount = value(account)
    val ofLoan = value(loan)
    return if (ofAccount != null && ofLoan != null) Exchange(ofAccount, ofLoan) else null
}

private val Cent = BigDecimal("0.01")

/**
 * [amount] of the account in the currency of the loan. A result that is within one cent of the account
 * of one of [snaps] is that one: all that is left, the next coupon, or what was saved before.
 */
internal fun inLoanCurrency(
    amount: BigDecimal,
    exchange: Exchange,
    decimals: Int,
    snaps: List<BigDecimal>,
): BigDecimal {
    val converted = (amount * exchange.account).divide(exchange.loan, decimals, RoundingMode.HALF_UP)
    return snaps.firstOrNull { (converted - it).abs() * exchange.loan <= Cent * exchange.account }
        ?: converted
}

/** [amount] of the loan in the currency of the account. */
internal fun inAccountCurrency(amount: BigDecimal, exchange: Exchange, decimals: Int): BigDecimal =
    (amount * exchange.loan).divide(exchange.account, decimals, RoundingMode.HALF_UP)

/** The rate that made [converted] of [amount], for the Kurs row of a saved record. */
internal fun savedRate(
    amount: BigDecimal,
    converted: BigDecimal,
    account: String,
    loan: String,
    rates: LoanRates,
): BigDecimal? {
    if (amount.signum() <= 0 || converted.signum() <= 0) return null
    return if (rateCurrency(account, loan, rates.base) == account) {
        rates.valueOf(loan)?.let { (converted * it).divide(amount, MathContext.DECIMAL64) }
    } else {
        amount.divide(converted, MathContext.DECIMAL64)
    }
}

/**
 * The first amount in the old currency that [movedLoan] turns into [amount] with the same [rate] and [steps].
 * The form of a loan shows the new currency, the save moves from the old one.
 */
internal fun beforeMove(amount: BigDecimal, steps: List<LoanStep>, rate: BigDecimal, decimals: Int): BigDecimal {
    fun change(amounts: List<BigDecimal>) = steps.zip(amounts).sumOf { (step, value) ->
        when {
            step.isIncrease -> value
            step.isInterest -> BigDecimal.ZERO
            else -> value.negate()
        }
    }

    val moved = movedLoan(BigDecimal.ZERO, steps, rate, decimals).records
    return (amount + change(moved)).divide(rate, MathContext.DECIMAL64) - change(steps.map { it.amount })
}
