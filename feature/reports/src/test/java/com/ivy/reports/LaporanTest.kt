package com.ivy.reports

import com.ivy.base.model.TransactionType
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.kit.KitFixture
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate
import java.time.Month

/** "Beres kalau" of docs/wallet-3/layar/laporan.md, with the data of the pictures. */
class LaporanTest {

    private fun ReportScreenState.entries() = lines.filterIsInstance<ReportLine.Entry>()

    @Test
    fun `December is the difference, its receipt and two slips`() {
        val state = LaporanFixture.state()

        state.total shouldBe ReportTotal(ReportTotal.Kind.Difference, 5_740_000.0)
        state.entries().size shouldBe 48
        val day = state.lines.filterIsInstance<ReportLine.DayTotal>()
            .single { it.day == LocalDate.of(2026, 12, 23) }
        day.amount shouldBe 9_913_600.0
        day.sign shouldBe KitSign.Both
        // Money in one direction only has no sign
        state.overdueExpenses shouldBe 50_000.0
        state.overdueIncome shouldBe 0.0
        (state.upcomingIncome - state.upcomingExpenses) shouldBe 250_000.0
        state.upcomingExpanded shouldBe false
    }

    @Test
    fun `filtered spending has no signs and no sums of a day`() {
        val state = LaporanFixture.state { filter ->
            filter.copy(
                trnTypes = listOf(TransactionType.EXPENSE),
                categories = filter.categories.filter { it.name.value == "Makan" },
                accounts = filter.accounts.filter { it.name == "GoPay" },
                includeKeywords = listOf("kopi"),
            )
        }

        state.total shouldBe ReportTotal(ReportTotal.Kind.Expenses, 118_000.0)
        state.entries().size shouldBe 5
        state.entries().all { it.row.sign == KitSign.None } shouldBe true
        state.lines.size shouldBe 5
    }

    @Test
    fun `transfers alone are a sum of their own, counted they even out`() {
        val alone = LaporanFixture.state { it.copy(trnTypes = listOf(TransactionType.TRANSFER)) }
        val counted = LaporanFixture.state {
            it.copy(trnTypes = listOf(TransactionType.TRANSFER), countsTransfers = true)
        }

        alone.total shouldBe ReportTotal(ReportTotal.Kind.Transfers, 2_250_000.0)
        counted.total shouldBe ReportTotal(ReportTotal.Kind.Difference, 0.0)
        // A sum of a day never counts them
        counted.lines.filterIsInstance<ReportLine.DayTotal>() shouldBe emptyList()
    }

    @Test
    fun `everything has a name before each other month and ends tomorrow`() {
        val state = LaporanFixture.state(
            transactions = LaporanFixture.history(KitFixture.All) + LaporanFixture.planned(),
            period = KitPeriod.All,
        )

        state.total shouldBe ReportTotal(ReportTotal.Kind.Difference, 12_450_000.0)
        // December is on top, so its name is not needed
        val first = state.lines.filterIsInstance<ReportLine.MonthName>().first()
        first.month.month shouldBe Month.NOVEMBER
        state.upcomingLines shouldBe emptyList()
        state.overdueLines.size shouldBe 1
    }

    @Test
    fun `slips go from the oldest day, and without a receipt they are open`() {
        val state = LaporanFixture.state(
            transactions = LaporanFixture.history() + LaporanFixture.january(),
            period = KitPeriod.Month(LaporanFixture.December.plusMonths(1)),
        )

        state.total shouldBe ReportTotal.Nothing
        val days = state.upcomingLines.filterIsInstance<ReportLine.Entry>().map { it.row.day }
        days shouldBe days.sorted()
        (state.upcomingIncome - state.upcomingExpenses) shouldBe 8_312_000.0
        state.upcomingExpanded shouldBe true
    }

    @Test
    fun `a paid late payment leaves its slip and lowers the difference`() {
        val rt = KitFixture.Bills.single { it.name == "Iuran RT" }
        val paid = LaporanFixture.planned(rt, KitFixture.Today).let {
            (it as com.ivy.data.model.Expense).copy(settled = true)
        }
        val others = LaporanFixture.planned().filter { it.title?.value != rt.name }

        val state = LaporanFixture.state(transactions = LaporanFixture.history() + others + paid)

        state.total shouldBe ReportTotal(ReportTotal.Kind.Difference, 5_690_000.0)
        state.overdueLines shouldBe emptyList()
    }
}
