package com.ivy.reports

import androidx.compose.runtime.Composable
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.data.model.Expense
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

/** Far enough to reach the end of any page. */
private const val ToEnd = 100_000
private const val IntoMonths = 2900

/** The pictures `laporan-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class LaporanShot : KitShot() {

    private val december = LaporanFixture.state()

    private fun laporan(
        picture: String,
        frame: KitFrame,
        state: ReportScreenState,
        open: KitOpen = KitOpen(),
        fontScale: Float = frame.fontScale,
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = floatingOn(KitTab.Insight),
        open = open,
        fontScale = fontScale,
    ) { Screen(state) }

    @Composable
    private fun Screen(state: ReportScreenState) {
        ReportUi(
            state = state,
            pages = { Segmented(listOf("Kategori", "Tren", "Laporan"), selected = 2, onSelect = {}) },
            onEvent = {},
            onOpen = {},
        )
    }

    @Test
    fun december(@TestParameter("L", "D", "K") frame: KitFrame): Unit = laporan("laporan", frame, december)

    @Test
    fun hugeFont(): Unit = laporan("laporan-h160", KitFrame.L, december, fontScale = 1.6f)

    @Test
    fun end(): Unit = laporan("laporan-ujung", KitFrame.L, december, KitOpen(scroll = ToEnd))

    @Test
    fun slips(): Unit = laporan(
        "laporan-jadwal",
        KitFrame.D,
        december.copy(upcomingExpanded = true, overdueExpanded = true),
        KitOpen(scroll = ToEnd),
    )

    @Test
    fun filtered() {
        val state = LaporanFixture.state { filter ->
            filter.copy(
                trnTypes = listOf(com.ivy.base.model.TransactionType.EXPENSE),
                categories = filter.categories.filter { it.name.value == "Makan" },
                accounts = filter.accounts.filter { it.name == "GoPay" },
                includeKeywords = listOf("kopi"),
            )
        }
        laporan("laporan-filter", KitFrame.L, state)
    }

    private fun everything(): ReportScreenState = LaporanFixture.state(
        transactions = LaporanFixture.history(KitFixture.All) + LaporanFixture.planned(),
        period = KitPeriod.All,
    )

    @Test
    fun monthNames(): Unit =
        laporan("laporan-bulan", KitFrame.L, everything(), KitOpen(scroll = IntoMonths))

    @Test
    fun showMore(): Unit = laporan("laporan-lagi", KitFrame.L, everything(), KitOpen(scroll = ToEnd))

    @Test
    fun nextMonth() {
        val state = LaporanFixture.state(
            transactions = LaporanFixture.history() + LaporanFixture.january(),
            period = KitPeriod.Month(YearMonth.of(2027, 1)),
        )
        laporan("laporan-depan", KitFrame.L, state)
    }

    @Test
    fun neverRecorded(@TestParameter("L", "D") frame: KitFrame): Unit =
        laporan("laporan-kosong", frame, LaporanFixture.state(transactions = emptyList()))

    @Test
    fun nothingFound() {
        val state = LaporanFixture.state { filter ->
            filter.copy(
                categories = filter.categories.filter { it.name.value == "Makan" },
                includeKeywords = listOf("zzz"),
            )
        }
        laporan("laporan-nihil", KitFrame.L, state)
    }

    @Test
    fun hiddenAmounts(): Unit = laporan("laporan-hide", KitFrame.L, december, KitOpen(hidesAmounts = true))

    @Test
    fun loading(@TestParameter("L", "D") frame: KitFrame): Unit = laporan(
        "laporan-muat",
        frame,
        ReportScreenState(loading = true, period = december.period),
    )

    @Test
    fun failed(@TestParameter("L", "D") frame: KitFrame): Unit = laporan(
        "laporan-gagal",
        frame,
        ReportScreenState(failed = true, period = december.period, baseCurrency = "IDR"),
    )

    @Test
    fun notesAndForeignMoney() {
        val history = LaporanFixture.history().map { it.withNoteOrDollars() }
        val state = LaporanFixture.state(transactions = history + LaporanFixture.planned())
        laporan("laporan-catatan", KitFrame.L, state)
    }

    private fun Transaction.withNoteOrDollars(): Transaction {
        if (this !is Expense || LaporanFixture.Money.dayOf(time) != KitFixture.Today) return this
        return when (title?.value) {
            "Warung Bu Sri" -> copy(
                description = NotBlankTrimmedString.unsafe("bareng Raka"),
                tags = listOf<TagId>(KitFixtureDomain.tags().first().id),
            )

            "Gojek" -> copy(value = LaporanFixture.dollars(LaporanFixture.GojekDollars))
            else -> this
        }
    }

    @Test
    fun late() {
        val bills = KitFixture.Bills.associateBy { it.name }
        val planned = LaporanFixture.planned().map {
            when (it.title?.value) {
                "YouTube" -> LaporanFixture.planned(bills.getValue("YouTube"), LocalDate.of(2026, 12, 22))
                "ChatGPT" -> (it as Expense).copy(value = LaporanFixture.dollars(7.0))
                else -> it
            }
        }
        val state = LaporanFixture.state(transactions = LaporanFixture.history() + planned)
        laporan(
            "laporan-telat",
            KitFrame.L,
            state.copy(upcomingExpanded = true, overdueExpanded = true),
            KitOpen(scroll = ToEnd),
        )
    }
}
