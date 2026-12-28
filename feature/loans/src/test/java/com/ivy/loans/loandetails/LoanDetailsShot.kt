package com.ivy.loans.loandetails

import androidx.compose.runtime.Composable
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.data.model.LoanType
import com.ivy.base.model.LoanRecordType

import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.loans.LoanFixture
import com.ivy.loans.loanSumOf
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

private const val HistoryScroll = 600
private const val Interest = 30_000.0

/** The pictures `satu-utang-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class LoanDetailsShot : KitShot() {

    private fun records(id: String): List<LoanRecord> = LoanFixture.records(id)

    private fun paid(id: String, amount: Double, note: String? = null): LoanRecord = LoanRecord(
        id = UUID.randomUUID(),
        loanId = LoanFixture.loan(id).id,
        amount = amount,
        note = note,
        dateTime = Instant.parse("2026-12-22T03:00:00Z"),
        accountId = LoanFixture.accountId("gopay"),
        loanRecordType = LoanRecordType.DECREASE,
    )

    private fun page(
        loan: Loan = LoanFixture.loan("raka"),
        records: List<LoanRecord> = records("raka"),
        hasTransaction: Boolean = false,
    ): LoanPage {
        val accounts = LoanFixture.accounts()
        val sorted = records.sortedBy { it.dateTime }
        val sum = loanSumOf(loan, sorted, "IDR")
        val rows = sorted.mapIndexed { i, record ->
            LoanRow(
                record = record,
                kind = sum.kinds[i],
                date = record.dateTime.atZone(ZoneOffset.UTC).toLocalDate(),
                accountName = accounts.find { it.id == record.accountId }?.name,
                accountCurrency = "IDR",
                hasTransaction = hasTransaction,
            )
        }
        return LoanPage(
            loan = loan,
            currency = "IDR",
            sum = sum,
            rows = rows.asReversed().toImmutableList(),
            accounts = accounts.toImmutableList(),
            account = accounts.find { it.id == loan.accountId },
            baseCurrency = "IDR",
            startDate = loan.dateTime?.toLocalDate(),
            hasTransaction = hasTransaction,
        )
    }

    private fun picture(
        picture: String,
        frame: KitFrame,
        page: LoanPage? = page(),
        ask: MoveAsk? = null,
        sheet: LoanSheet? = null,
        open: KitOpen = KitOpen(),
    ): Unit = shot(picture = picture, frame = frame, open = open) {
        Page(LoanPageState(page, ask, isMoving = false, isGone = false), sheet)
    }

    @Composable
    private fun Page(state: LoanPageState, sheet: LoanSheet?): Unit = LoanDetailsPage(
        state = state,
        type = LoanType.LEND,
        actions = LoanActions(onEvent = {}, save = {}, pickAccount = {}, open = {}, back = {}),
        sheetAtStart = sheet,
    )

    @Test
    fun one(@TestParameter("L", "D", "K") frame: KitFrame): Unit = picture("satu-utang", frame)

    @Test
    fun history(): Unit = picture("satu-utang-riwayat", KitFrame.L, open = KitOpen(scroll = HistoryScroll))

    @Test
    fun paidOff() {
        val sinta = LoanFixture.loan("sinta")
        picture("satu-utang-lunas", KitFrame.L, page(sinta, listOf(paid("sinta", sinta.amount))))
    }

    @Test
    fun overpaid() {
        val sinta = LoanFixture.loan("sinta")
        val records = listOf(paid("sinta", sinta.amount + 50_000, "Kelebihan"))
        picture("satu-utang-lebih", KitFrame.L, page(sinta, records))
    }

    @Test
    fun interest() {
        val extra = paid("raka", Interest).copy(
            interest = true,
            dateTime = Instant.parse("2026-09-01T03:00:00Z"),
        )
        picture("satu-utang-bunga", KitFrame.L, page(records = records("raka") + extra))
    }

    @Test
    fun account(): Unit = picture("satu-utang-akun", KitFrame.L, sheet = LoanSheet.Account)

    @Test
    fun move(): Unit = picture(
        "satu-utang-pindah",
        KitFrame.L,
        ask = MoveAsk(LoanFixture.accountId("gopay"), "GoPay", 600_000.0, "IDR", 35.93, "USD"),
    )

    @Test
    fun delete(): Unit = picture("satu-utang-hapus", KitFrame.L, sheet = LoanSheet.Delete)

    @Test
    fun hidden(): Unit = picture("satu-utang-hide", KitFrame.L, open = KitOpen(hidesAmounts = true))

    @Test
    fun withoutDueDate(@TestParameter("L", "D") frame: KitFrame) {
        val loan = LoanFixture.loan("raka").copy(dueMonth = null, dueDay = null)
        picture("satu-utang-tanpa-tempo", frame, page(loan))
    }

    @Test
    fun loading(@TestParameter("L", "D") frame: KitFrame): Unit = picture("satu-utang-muat", frame, page = null)
}
