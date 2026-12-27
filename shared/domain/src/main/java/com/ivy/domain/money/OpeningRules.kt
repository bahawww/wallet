package com.ivy.domain.money

import com.ivy.data.model.Account
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.isOpening
import com.ivy.data.model.openingId
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

/** The opening balance that makes the balance of [account] today [target], in its own currency. */
fun List<Transaction>.openingFor(
    account: Account,
    target: BigDecimal,
    today: LocalDate,
    dayOf: (Instant) -> LocalDate,
): BigDecimal = target - filter { it.settled && !it.id.isOpening && dayOf(it.time) <= today }
    .sumOf { transaction ->
        transaction.effectOn(setOf(account.id.value)) { it.amount.value.toBigDecimal() }
    }

/** Null for zero: then the stored one is deleted. [title] comes from the caller, domain has no texts. */
fun openingTransaction(
    account: Account,
    amount: BigDecimal,
    title: NotBlankTrimmedString,
    time: Instant,
): Transaction? {
    if (amount.signum() == 0) return null
    val id = openingId(account.id)
    val value = PositiveValue(PositiveDouble.unsafe(amount.abs().toDouble()), account.asset)
    val metadata = TransactionMetadata(recurringRuleId = null, paidForDateTime = null, loanRecordId = null)
    return if (amount.signum() > 0) {
        Income(
            id = id, title = title, description = null, category = null, time = time, settled = true,
            metadata = metadata, tags = emptyList(), value = value, account = account.id
        )
    } else {
        Expense(
            id = id, title = title, description = null, category = null, time = time, settled = true,
            metadata = metadata, tags = emptyList(), value = value, account = account.id
        )
    }
}
