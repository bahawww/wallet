package com.ivy.loans.edit

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.LoanRecordType
import com.ivy.data.model.LoanType
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.loans.LoanFixture
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/** The pictures `utang-baru-*` and `catat-utang-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class LoanFormShot : KitShot() {

    private val bca = LoanFixture.accountId("bca")
    private val gopay = LoanFixture.accountId("gopay")

    private val newState = NewLoanState(
        isLoading = false,
        accounts = LoanFixture.accounts().toImmutableList(),
        defaultAccountId = bca,
        currency = "IDR",
    )

    private val filled = emptyLoanDraft(LoanType.LEND).copy(name = "Tara", installments = 3)

    private fun new(
        picture: String,
        frame: KitFrame,
        sheet: NewLoanSheet? = null,
        isKeypadUp: Boolean = true,
        draft: NewLoanDraft = emptyLoanDraft(LoanType.LEND),
        amount: Double = 0.0,
    ): Unit = shot(picture = picture, frame = frame) {
        NewLoanPage(
            state = newState,
            type = LoanType.LEND,
            onSave = {},
            onBack = {},
            onEditAccount = {},
            initialSheet = sheet,
            isKeypadUp = isKeypadUp,
            initial = draft,
            initialAmount = amount,
        )
    }

    @Test
    fun utangBaru(@TestParameter("L", "D", "K") frame: KitFrame): Unit = when (frame) {
        // The light picture is empty, the others are filled
        KitFrame.L -> new("utang-baru", frame)
        else -> new("utang-baru", frame, draft = filled, amount = 900_000.0)
    }

    @Test
    fun keysDown(): Unit = new(
        picture = "utang-baru-turun",
        frame = KitFrame.L,
        isKeypadUp = false,
        draft = filled,
        amount = 900_000.0,
    )

    @Test
    fun installments(): Unit = new("utang-baru-cicilan", KitFrame.L, sheet = NewLoanSheet.Installments)

    private fun state(
        edited: LoanRecord? = null,
        records: List<LoanRecord> = LoanFixture.records("raka"),
        isInitial: Boolean = false,
        currencyOfGopay: String = "IDR",
        hasTransaction: Boolean = false,
        loan: String = "raka",
        note: String? = null,
    ): RecordState = RecordState(
        loan = LoanFixture.loan(loan).copy(note = note),
        records = records.toImmutableList(),
        edited = edited,
        isInitial = isInitial,
        accounts = LoanFixture.accounts(currencyOfGopay).toImmutableList(),
        defaultAccountId = bca,
        rates = LoanRates("IDR", mapOf("USD" to BigDecimal("16700"))),
        hasTransaction = hasTransaction,
    )

    private fun record(
        picture: String,
        frame: KitFrame,
        state: RecordState = state(),
        draft: RecordDraft = UntouchedRecord,
        typed: Double? = null,
        moveTo: UUID? = null,
    ): Unit = shot(picture = picture, frame = frame) {
        RecordPage(
            state = state,
            onSave = { _, _ -> },
            onDelete = {},
            onBack = {},
            onEditAccount = {},
            initial = draft,
            typed = typed,
            initialMoveTo = moveTo,
        )
    }

    @Test
    fun catat(@TestParameter("L", "D", "K") frame: KitFrame): Unit = record("catat-utang", frame)

    @Test
    fun more(): Unit = record("catat-utang-lagi", KitFrame.L, draft = UntouchedRecord.copy(isMore = true))

    @Test
    fun tooMuch(): Unit = record("catat-utang-lebih", KitFrame.L, typed = 800_000.0)

    @Test
    fun otherCurrency(): Unit = record(
        "catat-utang-kurs",
        KitFrame.L,
        state = state(currencyOfGopay = "USD"),
        draft = UntouchedRecord.copy(accountId = gopay),
        typed = 20.0,
    )

    @Test
    fun edit() {
        val last = LoanFixture.records("raka").last()
        record("catat-utang-edit", KitFrame.L, state = state(edited = last))
    }

    @Test
    fun move() {
        val last = LoanFixture.records("raka").last()
        record("catat-utang-pindah", KitFrame.L, state = state(edited = last, currencyOfGopay = "USD"), moveTo = gopay)
    }

    @Test
    fun giveBack() {
        val over = LoanRecord(
            loanId = LoanFixture.loan("sinta").id,
            amount = 300_000.0,
            dateTime = LocalDate.of(2026, 12, 1).atStartOfDay().toInstant(ZoneOffset.UTC),
            loanRecordType = LoanRecordType.DECREASE,
        )
        record("catat-utang-balikin", KitFrame.L, state = state(records = listOf(over), loan = "sinta"))
    }

    @Test
    fun firstLoan(@TestParameter("L", "K") frame: KitFrame): Unit =
        record("catat-utang-pinjaman", frame, state = state(isInitial = true, note = "Servis motor"))
}
