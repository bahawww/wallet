package com.ivy.loans.edit

import com.ivy.base.model.LoanRecordType
import com.ivy.domain.money.LoanStep
import com.ivy.domain.money.LoanStepKind
import com.ivy.domain.money.movedLoan
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.loans.LoanFixture
import io.kotest.matchers.shouldBe
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant

class RecordCalcTest {
    private val bca = LoanFixture.accountId("bca")
    private val gopay = LoanFixture.accountId("gopay")

    private fun state(
        records: List<LoanRecord> = LoanFixture.records("raka"),
        edited: LoanRecord? = null,
        isInitial: Boolean = false,
    ): RecordState = RecordState(
        loan = LoanFixture.loan("raka"),
        records = records.toImmutableList(),
        edited = edited,
        isInitial = isInitial,
        accounts = LoanFixture.accounts(currencyOfGopay = "USD").toImmutableList(),
        defaultAccountId = bca,
        rates = LoanRates("IDR", mapOf("USD" to BigDecimal("16700"))),
        hasTransaction = false,
    )

    private fun paid(amount: Double): LoanRecord = LoanRecord(
        loanId = LoanFixture.loan("raka").id,
        amount = amount,
        dateTime = Instant.EPOCH,
        loanRecordType = LoanRecordType.DECREASE,
    )

    @Test
    fun `a payment starts with the next coupon`() {
        val calc = RecordCalc(state(), UntouchedRecord)

        calc.suggestion shouldBe 300_000.0
        calc.isMore shouldBe false
        calc.rest(calc.suggestion, Instant.now()).toDouble() shouldBe 300_000.0
    }

    @Test
    fun `what is left of a coupon that is paid in part`() {
        RecordCalc(state(listOf(paid(100_000.0))), UntouchedRecord).suggestion shouldBe 200_000.0
    }

    @Test
    fun `paying more than is left gives back the rest`() {
        val calc = RecordCalc(state(), UntouchedRecord)
        calc.rest(800_000.0, Instant.now()).toDouble() shouldBe -200_000.0

        val over = RecordCalc(state(LoanFixture.records("raka") + paid(800_000.0)), UntouchedRecord)
        over.hasSegment shouldBe false
        over.suggestion shouldBe 200_000.0
        over.recordType shouldBe LoanRecordType.INCREASE
        over.rest(200_000.0, Instant.now()).signum() shouldBe 0
    }

    @Test
    fun `a paid off loan starts with Pinjam lagi and no number`() {
        val calc = RecordCalc(state(listOf(paid(1_500_000.0))), UntouchedRecord)

        calc.isMore shouldBe true
        calc.suggestion shouldBe 0.0
    }

    @Test
    fun `the whole rest from a dollar account pays the loan off`() {
        val calc = RecordCalc(state(), UntouchedRecord.copy(accountId = gopay))
        // 600.000 are USD 35,93, which would be 600.031
        calc.inLoan(35.93)?.toDouble() shouldBe 600_000.0
        calc.rest(35.93, Instant.now()).signum() shouldBe 0
        calc.convertedToSave(35.93) shouldBe 600_000.0
    }

    @Test
    fun `without a rate there is nothing to convert to`() {
        val noRate = state().copy(rates = LoanRates("IDR", emptyMap()))
        val calc = RecordCalc(noRate, UntouchedRecord.copy(accountId = gopay))

        calc.hasRate shouldBe false
        calc.convertedToSave(20.0) shouldBe null
        calc.rest(20.0, Instant.now()).toDouble() shouldBe 600_000.0
    }

    @Test
    fun `an untouched record keeps its converted amount`() {
        val old = paid(17.0).copy(accountId = gopay, convertedAmount = 300_123.0)
        val calc = RecordCalc(state(listOf(old), edited = old), UntouchedRecord)

        calc.suggestion shouldBe 17.0
        calc.convertedToSave(17.0) shouldBe 300_123.0
        calc.kind shouldBe LoanStepKind.PAYMENT
    }

    @Test
    fun `moving the account of a record keeps its value in the loan`() {
        val last = LoanFixture.records("raka").last()
        val calc = RecordCalc(state(edited = last), UntouchedRecord)

        val move = checkNotNull(calc.moveTo(gopay, 300_000.0))
        move.amount shouldBe 17.96
        RecordCalc(state(edited = last), UntouchedRecord.copy(accountId = gopay, amount = move.amount))
            .convertedToSave(move.amount) shouldBe 300_000.0
    }

    @Test
    fun `a moved loan saves what turns into the number of the form`() {
        val calc = RecordCalc(state(isInitial = true), UntouchedRecord.copy(accountId = gopay))
        val old = calc.loanAmountToSave(90.0)
        val steps = LoanFixture.records("raka").map {
            LoanStep(it.amount.toBigDecimal(), isIncrease = false, isInterest = false)
        }
        val rate = BigDecimal.ONE.divide(BigDecimal("16700"), java.math.MathContext.DECIMAL64)

        movedLoan(old.toBigDecimal(), steps, rate, 2).amount.toDouble() shouldBe 90.0
    }

    @Test
    fun `the rate of a saved record is read back`() {
        val rates = LoanRates("IDR", mapOf("USD" to BigDecimal("16700")))

        savedRate(BigDecimal("20"), BigDecimal("330000"), "USD", "IDR", rates)?.toDouble() shouldBe 16_500.0
        savedRate(BigDecimal("330000"), BigDecimal("20"), "IDR", "USD", rates)?.toDouble() shouldBe 16_500.0
    }
}
