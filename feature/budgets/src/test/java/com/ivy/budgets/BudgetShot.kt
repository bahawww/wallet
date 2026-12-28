package com.ivy.budgets

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.data.model.IntervalType
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.model.FixedEntry
import com.ivy.ui.testing.kit.FxEnvelope
import com.ivy.ui.testing.kit.KitFixtureStates
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

private const val ScrollToWeek = 325

/** The pictures `budget-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class BudgetShot : KitShot() {

    private fun list(
        picture: String,
        frame: KitFrame,
        state: BudgetScreenState,
        open: KitOpen = KitOpen(),
        sheet: BudgetSheet = BudgetSheet.None,
    ): Unit = shot(picture, frame, floating = floatingOn(KitTab.More), open = open) {
        BudgetPage(
            state = state,
            notes = NoteMemory(),
            onEvent = {},
            onBack = {},
            onOpen = {},
            opened = sheet,
        )
    }

    private fun list(
        picture: String,
        frame: KitFrame,
        envelopes: List<FxEnvelope>,
        open: KitOpen = KitOpen(),
        sheet: BudgetSheet = BudgetSheet.None,
    ): Unit = list(picture, frame, BudgetFixture.list(envelopes), open, sheet)

    @Test
    fun budget(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        list("budget", frame, KitFixtureStates.Budgets)

    @Test
    fun all(@TestParameter("L", "D") frame: KitFrame): Unit =
        list("budget-semua", frame, KitFixtureStates.AllAndWeekly)

    @Test
    fun week(): Unit = list(
        "budget-minggu",
        KitFrame.L,
        KitFixtureStates.AllAndWeekly,
        open = KitOpen(scroll = ScrollToWeek),
    )

    @Test
    fun weeklyOnly(): Unit =
        list("budget-minggu-saja", KitFrame.L, KitFixtureStates.WeeklyOnly)

    @Test
    fun one(): Unit = list("budget-satu", KitFrame.L, KitFixtureStates.One)

    @Test
    fun three(): Unit = list("budget-tiga", KitFrame.L, KitFixtureStates.Three)

    @Test
    fun over(): Unit = list("budget-over", KitFrame.D, KitFixtureStates.Over)

    @Test
    fun hidden(@TestParameter("L", "D") frame: KitFrame): Unit =
        list("budget-hide", frame, KitFixtureStates.Budgets, open = KitOpen(hidesAmounts = true))

    @Test
    fun empty(@TestParameter("L", "D") frame: KitFrame): Unit =
        list("budget-kosong", frame, emptyList())

    @Test
    fun loading(): Unit = list("budget-muat", KitFrame.L, BudgetFixture.loading)

    @Test
    fun calculation(@TestParameter("L", "D") frame: KitFrame): Unit = list(
        "budget-hitungan",
        frame,
        KitFixtureStates.AllAndWeekly,
        sheet = BudgetSheet.Calculation,
    )

    @Test
    fun sort(): Unit =
        list("budget-urut", KitFrame.L, KitFixtureStates.Budgets, sheet = BudgetSheet.Sort)

    @Test
    fun big(): Unit = list("budget-besar", KitFrame.K, KitFixtureStates.Big)

    private fun new(
        picture: String,
        frame: KitFrame,
        typed: FixedEntry = FixedEntry("400.000", 400_000.0),
        period: IntervalType = IntervalType.MONTH,
        rollover: Boolean = false,
        name: String = "",
        category: UUID? = null,
    ): Unit = shot(picture, frame) {
        NewBudgetPage(
            state = BudgetFixture.new,
            onEvent = {},
            onBack = {},
            onFinish = {},
            onNewCategory = {},
            typed = typed,
            start = period,
            startsOn = rollover,
            startName = name,
            startCategory = category,
        )
    }

    @Test
    fun newBudget(@TestParameter("L", "D") frame: KitFrame): Unit = new("budget-baru", frame)

    @Test
    fun newWeekly(): Unit = new(
        "budget-baru",
        KitFrame.K,
        period = IntervalType.WEEK,
        rollover = true,
        name = "Jajan",
        category = BudgetFixture.new.categories.single { it.name == "Makan" }.id,
    )

    @Test
    fun newEmpty(): Unit = new("budget-baru-kosong", KitFrame.L, typed = FixedEntry("", null))

    private fun detail(
        picture: String,
        frame: KitFrame,
        envelope: FxEnvelope = KitFixtureStates.Budgets.first(),
        open: KitOpen = KitOpen(),
        sheet: DetailSheet = DetailSheet.None,
        fontScale: Float = frame.fontScale,
    ): Unit = shot(picture, frame, open = open, fontScale = fontScale) {
        BudgetDetailsPage(
            state = BudgetFixture.detail(envelope),
            notes = NoteMemory(),
            onEvent = {},
            onBack = {},
            onOpen = {},
            opened = sheet,
        )
    }

    private val carried = KitFixtureStates.AllAndWeekly[1]
    private val several = KitFixtureStates.AllAndWeekly[2]
    private val over = KitFixtureStates.Budgets.last()

    @Test
    fun satu(@TestParameter("L", "D", "K") frame: KitFrame): Unit = detail("satu-budget", frame)

    @Test
    fun largeLetters(): Unit =
        detail("satu-budget-huruf160", KitFrame.L, fontScale = 1.6f)

    @Test
    fun satuOver(@TestParameter("L", "D") frame: KitFrame): Unit =
        detail("satu-budget-over", frame, over)

    @Test
    fun satuHidden(): Unit =
        detail("satu-budget-hide", KitFrame.L, open = KitOpen(hidesAmounts = true))

    @Test
    fun satuCarried(): Unit = detail("satu-budget-lalu", KitFrame.L, carried)

    @Test
    fun satuSeveral(): Unit = detail("satu-budget-banyak", KitFrame.L, several)

    @Test
    fun satuQuiet(): Unit =
        detail("satu-budget-sepi", KitFrame.L, KitFixtureStates.Quiet.single())

    @Test
    fun satuCalculation(): Unit =
        detail("satu-budget-hitungan", KitFrame.L, carried, sheet = DetailSheet.Calculation)

    @Test
    fun satuPeriod(): Unit =
        detail("satu-budget-periode", KitFrame.L, carried, sheet = DetailSheet.Period)

    @Test
    fun satuCategory(): Unit =
        detail("satu-budget-kategori", KitFrame.L, sheet = DetailSheet.Category)

    @Test
    fun satuCategories(): Unit = detail(
        "satu-budget-kategori-banyak",
        KitFrame.L,
        several,
        sheet = DetailSheet.Category,
    )

    @Test
    fun satuDelete(): Unit =
        detail("satu-budget-hapus", KitFrame.L, sheet = DetailSheet.Delete)

    @Test
    fun satuFailed(): Unit = detail(
        "satu-budget-galat",
        KitFrame.L,
        open = KitOpen(toast = KitToast("Belum kesimpan", "Coba lagi", isError = true)),
    )

    @Test
    fun satuBig(): Unit = detail("satu-budget-besar", KitFrame.K, KitFixtureStates.Big[1])
}
