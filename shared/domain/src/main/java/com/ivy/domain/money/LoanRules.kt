package com.ivy.domain.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

/** [amount] is `convertedAmount ?: amount`. In the order of the time. */
data class LoanStep(val amount: BigDecimal, val isIncrease: Boolean, val isInterest: Boolean)

/** Bunga, Bayar, Pinjam lagi, Balikin. */
enum class LoanStepKind { INTEREST, PAYMENT, MORE, RETURN }

data class LoanSum(
    val total: BigDecimal,
    val paid: BigDecimal,
    val interest: BigDecimal,
    /** Above zero: open. Zero: Lunas. Below zero: Lebih bayar. */
    val rest: BigDecimal,
    val kinds: List<LoanStepKind>,
    val coupons: List<BigDecimal>,
    val paidCoupons: Int,
)

fun loanSum(amount: BigDecimal, installments: Int, steps: List<LoanStep>, decimals: Int): LoanSum {
    var total = amount
    var paid = BigDecimal.ZERO
    var interest = BigDecimal.ZERO
    val more = mutableListOf<BigDecimal>()
    val kinds = steps.map { step ->
        when {
            step.isIncrease && paid > total -> LoanStepKind.RETURN.also { paid -= step.amount }
            step.isIncrease -> LoanStepKind.MORE.also {
                total += step.amount
                more += step.amount
            }
            step.isInterest -> LoanStepKind.INTEREST.also { interest += step.amount }
            else -> LoanStepKind.PAYMENT.also { paid += step.amount }
        }
    }
    val coupons = coupons(amount, installments.coerceAtLeast(1), more, decimals)
    return LoanSum(
        total = total,
        paid = paid,
        interest = interest,
        rest = (total - paid).setScale(decimals, RoundingMode.HALF_UP),
        kinds = kinds,
        coupons = coupons,
        paidCoupons = coupons.runningReduce(BigDecimal::add).count { it <= paid + Tolerance },
    )
}

private fun coupons(
    amount: BigDecimal,
    installments: Int,
    more: List<BigDecimal>,
    decimals: Int,
): List<BigDecimal> {
    val each = amount.divide(installments.toBigDecimal(), decimals, RoundingMode.DOWN)
    val all = List(installments - 1) { each } +
        (amount - each * (installments - 1).toBigDecimal()) + more
    if (all.size <= MaxCoupons) return all
    return all.take(MaxCoupons - 1) + all.drop(MaxCoupons - 1).sumOf { it }
}

/** A loan in another currency: its new amount, and the new `convertedAmount` of each record in the same order. */
data class MovedLoan(val amount: BigDecimal, val records: List<BigDecimal>)

/** [rate] is what one of the old currency is in the new one. What is left is exact, the amount takes the rounding. */
fun movedLoan(amount: BigDecimal, steps: List<LoanStep>, rate: BigDecimal, decimals: Int): MovedLoan {
    fun BigDecimal.moved() = (this * rate).setScale(decimals, RoundingMode.HALF_UP)
    val records = steps.map { it.amount.moved() }
    fun change(amounts: List<BigDecimal>) = steps.zip(amounts).sumOf { (step, value) ->
        if (step.isIncrease) value else if (step.isInterest) BigDecimal.ZERO else value.negate()
    }
    val rest = (amount + change(steps.map { it.amount })).moved()
    return MovedLoan(amount = rest - change(records), records = records)
}

/** [dueMonth] is year x 12 + month - 1 of the first coupon, [index] starts with 0. */
fun couponDate(dueMonth: Int, dueDay: Int, index: Int): LocalDate {
    val month = dueMonth + index
    return YearMonth.of(month / MonthsInYear, month % MonthsInYear + 1)
        .let { it.atDay(minOf(dueDay, it.lengthOfMonth())) }
}

private const val MaxCoupons = 6
private const val MonthsInYear = 12
private val Tolerance = BigDecimal("0.000001")
