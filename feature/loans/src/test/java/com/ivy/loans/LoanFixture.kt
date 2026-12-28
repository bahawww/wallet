package com.ivy.loans

import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.loans.loan.LoanItem
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import java.util.UUID

/** The loans of the mockup with their coupons. */
internal object LoanFixture {

    fun accounts(currencyOfGopay: String = "IDR"): List<Account> = KitFixture.Accounts.map {
        Account(
            id = KitFixtureDomain.accountId(it.id),
            name = it.name,
            color = it.color.toInt(),
            icon = it.icon,
            currency = if (it.id == "gopay") currencyOfGopay else "IDR",
        )
    }

    fun accountId(id: String): UUID = KitFixtureDomain.accountId(id)

    fun loan(id: String): Loan {
        val index = KitFixture.Loans.indexOfFirst { it.id == id }
        val fx = KitFixture.Loans[index]
        val first = fx.nextDue.minusMonths(fx.payments.size.toLong())
        return KitFixtureDomain.loans()[index].copy(
            installments = fx.parts,
            dueMonth = first.year * 12 + first.monthValue - 1,
            dueDay = fx.nextDue.dayOfMonth,
        )
    }

    fun records(id: String): List<LoanRecord> =
        KitFixtureDomain.loanRecords(KitFixture.Loans.first { it.id == id })

    fun item(
        loan: Loan,
        records: List<LoanRecord>,
        currency: String = "IDR",
    ): LoanItem = LoanItem(loan, currency, loanSumOf(loan, records, currency))

    fun item(id: String): LoanItem = item(loan(id), records(id))

    fun items(): List<LoanItem> = KitFixture.Loans.map { item(it.id) }
}
