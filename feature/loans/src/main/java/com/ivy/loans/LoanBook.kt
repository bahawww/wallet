package com.ivy.loans

import com.ivy.base.model.LoanRecordType
import com.ivy.domain.money.LoanStep
import com.ivy.domain.money.LoanSum
import com.ivy.domain.money.couponDate
import com.ivy.domain.money.currencyDecimals
import com.ivy.domain.money.loanSum
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.ui.kit.benda.Coupon
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.TileUi
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How a loan is read, for the list, the forms and the page of one loan. */
internal fun LoanRecord.step(): LoanStep = LoanStep(
    amount = (convertedAmount ?: amount).toBigDecimal(),
    isIncrease = loanRecordType == LoanRecordType.INCREASE,
    isInterest = interest,
)

/** In the order of the time, as [loanSum] wants them. */
internal fun List<LoanRecord>.steps(): List<LoanStep> = sortedBy { it.dateTime }.map { it.step() }

/** [currency] = that of the account of the loan, else of the app. */
internal fun loanSumOf(loan: Loan, records: List<LoanRecord>, currency: String): LoanSum = loanSum(
    amount = loan.amount.toBigDecimal(),
    installments = loan.installments,
    steps = records.steps(),
    decimals = currencyDecimals(currency),
)

/** The date of each coupon. Empty without a due date or with nothing left to pay. */
internal fun dueDates(loan: Loan, sum: LoanSum): List<LocalDate> {
    val month = loan.dueMonth
    val day = loan.dueDay
    if (month == null || day == null || sum.rest.signum() <= 0) return emptyList()
    return List(sum.coupons.size) { couponDate(month, day, it) }
}

/** The coupons of `LoanTicket`: "28", "Des" and what [amount] writes for each. */
internal fun couponsOf(
    loan: Loan,
    sum: LoanSum,
    locale: Locale,
    amount: (BigDecimal) -> String,
): List<Coupon> {
    val month = DateTimeFormatter.ofPattern("MMM", locale)
    return dueDates(loan, sum).mapIndexed { i, date ->
        Coupon(date.dayOfMonth.toString(), date.format(month), amount(sum.coupons[i]))
    }
}

/** What is still to pay of the next coupon; without a due date everything that is left. */
internal fun nextCouponRest(loan: Loan, sum: LoanSum): BigDecimal {
    val rest = sum.rest.max(BigDecimal.ZERO)
    if (loan.dueMonth == null || sum.paidCoupons >= sum.coupons.size) return rest
    val upTo = sum.coupons.take(sum.paidCoupons + 1).sumOf { it }
    return (upTo - sum.paid).min(rest).max(BigDecimal.ZERO)
}

/** The tile of a person: the first letter of the name. */
internal fun loanTile(name: String): TileUi =
    TileUi.Letter(name.trim().take(1).uppercase())

/** For AccountSheet. [base] = the currency of the app. */
internal fun Account.toKit(base: String): AccountUi = AccountUi(
    id = id,
    name = name,
    currency = currency ?: base,
    color = color,
    icon = icon,
)
