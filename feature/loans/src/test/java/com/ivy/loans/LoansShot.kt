package com.ivy.loans

import androidx.compose.runtime.Composable
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.data.model.LoanType
import com.ivy.loans.loan.LoanItem
import com.ivy.loans.loan.LoansPage
import com.ivy.loans.loan.loanScreenState
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitFloating
import com.ivy.ui.kit.frame.KitTab
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `utang-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class LoansShot : KitShot() {

    private fun page(
        picture: String,
        frame: KitFrame,
        loans: List<LoanItem> = LoanFixture.items(),
        side: LoanType = LoanType.LEND,
        isLoading: Boolean = false,
        isPaidOpen: Boolean = false,
        isSorting: Boolean = false,
        open: KitOpen = KitOpen(),
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = KitFloating(KitDock.Tabs, KitTab.More),
        open = open,
    ) {
        Page(loans.toImmutableList(), side, isLoading, isPaidOpen, isSorting)
    }

    @Composable
    private fun Page(
        loans: ImmutableList<LoanItem>,
        side: LoanType,
        isLoading: Boolean,
        isPaidOpen: Boolean,
        isSorting: Boolean,
    ): Unit = LoansPage(
        state = loanScreenState(loans, side, "IDR", isLoading),
        onEvent = {},
        onOpen = {},
        onBack = {},
        isPaidOpenAtStart = isPaidOpen,
        isSortingAtStart = isSorting,
    )

    @Test
    fun utang(@TestParameter("L", "D", "K") frame: KitFrame): Unit = page("utang", frame)

    @Test
    fun borrowed(): Unit = page("utang-sisi", KitFrame.L, side = LoanType.BORROW)

    @Test
    fun paidOff() {
        val raka = LoanFixture.loan("raka")
        val paid = LoanFixture.records("raka").first().let { it.copy(amount = raka.amount) }
        val loans = LoanFixture.items().drop(1) + LoanFixture.item(raka, listOf(paid))
        page("utang-lunas", KitFrame.L, loans = loans, isPaidOpen = true)
    }

    @Test
    fun empty(): Unit = page("utang-kosong", KitFrame.L, loans = emptyList())

    @Test
    fun hidden(): Unit = page("utang-hide", KitFrame.L, open = KitOpen(hidesAmounts = true))

    @Test
    fun dollars() {
        val dimas = LoanFixture.loan("dimas").copy(amount = 23.96)
        val record = LoanFixture.records("dimas").first().copy(amount = 11.98)
        val loans = LoanFixture.items().map {
            if (it.loan.name == dimas.name) LoanFixture.item(dimas, listOf(record), "USD") else it
        }
        page("utang-usd", KitFrame.L, loans = loans)
    }

    @Test
    fun sorting(): Unit = page("utang-urut", KitFrame.L, isSorting = true)

    @Test
    fun withoutDueDate(@TestParameter("L", "D") frame: KitFrame) {
        // Only Sinta keeps her due date, as in the picture
        val loans = LoanFixture.items().map {
            if (it.loan.name == "Sinta") {
                it
            } else {
                val loan = it.loan.copy(dueMonth = null, dueDay = null)
                LoanFixture.item(loan, LoanFixture.records(loan.name.lowercase()))
            }
        }
        page("utang-tanpa-tempo", frame, loans = loans)
    }

    @Test
    fun loading(@TestParameter("L", "D") frame: KitFrame): Unit =
        page("utang-muat", frame, loans = emptyList(), isLoading = true)
}
