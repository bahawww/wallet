package com.ivy.loans.loan

import com.ivy.data.model.LoanType
import com.ivy.legacy.datamodel.Loan
import com.ivy.loans.loan.data.DisplayLoan
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class LoanTotalsTest {
    private fun loan(type: LoanType, total: Double, paid: Double, currency: String) = DisplayLoan(
        loan = Loan(
            name = "Loan",
            amount = total,
            color = 0,
            type = type,
            dateTime = LocalDateTime.of(2026, 1, 1, 0, 0)
        ),
        loanTotalAmount = total,
        amountPaid = paid,
        currencyCode = currency
    )

    @Test
    fun `one side, per currency, overpaid loans do not reduce the total`() {
        val loans = listOf(
            loan(LoanType.LEND, total = 100.0, paid = 40.0, currency = "USD"),
            loan(LoanType.LEND, total = 10.0, paid = 30.0, currency = "USD"),
            loan(LoanType.LEND, total = 500.0, paid = 0.0, currency = "EUR"),
            loan(LoanType.BORROW, total = 900.0, paid = 0.0, currency = "USD"),
        )

        assertEquals(
            listOf("USD" to 60.0, "EUR" to 500.0),
            openTotals(loans, LoanType.LEND, "USD")
        )
    }

    @Test
    fun `no loans is zero in the main currency`() {
        assertEquals(listOf("USD" to 0.0), openTotals(emptyList(), LoanType.BORROW, "USD"))
    }
}
