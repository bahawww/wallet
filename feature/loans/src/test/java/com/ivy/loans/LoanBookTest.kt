package com.ivy.loans

import com.ivy.data.model.LoanType
import com.ivy.loans.edit.NewLoanSave
import com.ivy.loans.edit.emptyLoanDraft
import com.ivy.loans.edit.toData
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

class LoanBookTest {
    private val raka = LoanFixture.loan("raka")
    private val records = LoanFixture.records("raka")

    @Test
    fun `coupons of the 31st stay at the end of a short month`() {
        val loan = raka.copy(dueMonth = 2027 * 12, dueDay = 31, installments = 3)

        dueDates(loan, loanSumOf(loan, emptyList(), "IDR")) shouldBe listOf(
            LocalDate.of(2027, 1, 31),
            LocalDate.of(2027, 2, 28),
            LocalDate.of(2027, 3, 31),
        )
    }

    @Test
    fun `a loan of 2_0 without due date has no coupons`() {
        val old = raka.copy(installments = 0, dueMonth = null, dueDay = null)
        val sum = loanSumOf(old, records, "IDR")

        couponsOf(old, sum, Locale.forLanguageTag("id")) { it.toPlainString() } shouldBe emptyList()
        nextCouponRest(old, sum).toDouble() shouldBe 600_000.0
    }

    @Test
    fun `a new loan is written as it was filled in`() {
        val account = LoanFixture.accounts().first()
        val data = NewLoanSave(
            draft = emptyLoanDraft(LoanType.LEND).copy(name = "Tara", installments = 3, affectsBalance = false),
            amount = 900_000.0,
            account = account,
            due = LocalDate.of(2027, 1, 24),
            dateTime = LocalDateTime.of(2026, 12, 24, 17, 20),
        ).toData()

        data.amount shouldBe 900_000.0
        data.installments shouldBe 3
        data.dueMonth shouldBe 2027 * 12
        data.dueDay shouldBe 24
        data.account shouldBe account
        data.createLoanTransaction shouldBe false
    }
}
