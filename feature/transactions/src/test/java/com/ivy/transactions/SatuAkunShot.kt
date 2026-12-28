package com.ivy.transactions

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.transactions.TransactionsFixture.accountScreen
import com.ivy.transactions.TransactionsFixture.data
import com.ivy.transactions.TransactionsFixture.history
import com.ivy.transactions.TransactionsFixture.state
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.testing.kit.FxTx
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import org.junit.Test
import org.junit.runner.RunWith

private const val HugeFont = 1.6f

/** The pictures `satu-akun-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class SatuAkunShot : KitShot() {
    private fun page(
        picture: String,
        state: TransactionsState,
        frame: KitFrame = KitFrame.L,
        open: KitOpen = KitOpen(),
        fontScale: Float = frame.fontScale,
        sheet: PageSheet = PageSheet.None,
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = floatingOn(KitTab.Home, KitDock.AddOnly),
        open = open,
        fontScale = fontScale,
    ) {
        TransactionsPage(state = state, onEvent = {}, onBack = {}, onOpen = {}, opened = sheet)
    }

    private val bca = accountScreen("bca")

    /** A new app: BCA and Tunai, the balances are not said yet. */
    private fun newApp(vararg rows: FxTx): TransactionsState {
        val accounts = listOf(TransactionsFixture.account("bca"), TransactionsFixture.account("tunai"))
        return state(
            bca,
            data(
                accounts = accounts,
                transactions = history(rows.toList()),
                unfilled = accounts.map { it.id.value }.toSet(),
            ),
        )
    }

    @Test
    fun account(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        page("satu-akun", state(bca), frame)

    @Test
    fun hugeFont(): Unit = page("satu-akun-huruf160", state(bca), fontScale = HugeFont)

    @Test
    fun late(): Unit = page("satu-akun-telat", state(accountScreen("tunai")))

    @Test
    fun dollars(): Unit = page(
        picture = "satu-akun-usd",
        state = state(
            TransactionsScreen(accountId = TransactionsFixture.Jenius.id.value),
            data(
                accounts = KitFixtureDomain.accounts() + TransactionsFixture.Jenius,
                transactions = history() + TransactionsFixture.jeniusRows(),
            ),
        ),
    )

    @Test
    fun november(): Unit = page(
        picture = "satu-akun-november",
        state = state(bca, period = TransactionsFixture.month(2026, 11)),
    )

    @Test
    fun january() {
        val next = KitFixture.Bills
            .filter { it.account == "bca" && it.name !in listOf("Canva", "Freelance") }
            .map { bill ->
                val date = if (bill.name == "Pajak motor") bill.due else bill.due.plusMonths(1)
                TransactionsFixture.due(bill, date)
            }
        page(
            picture = "satu-akun-januari",
            state = state(bca, data(transactions = history() + next), TransactionsFixture.month(2027, 1)),
        )
    }

    @Test
    fun empty(): Unit = page(
        picture = "satu-akun-hampa",
        state = state(bca, period = TransactionsFixture.month(2025, 4)),
    )

    @Test
    fun newAccount(): Unit = page("satu-akun-baru", newApp())

    @Test
    fun notFilledYet(): Unit = page(
        picture = "satu-akun-belum",
        state = newApp(TransactionsFixture.row(24, "Kopi", "makan", "bca", -20_000)),
    )

    @Test
    fun hidden(): Unit = page("satu-akun-hide", state(bca), open = KitOpen(hidesAmounts = true))

    @Test
    fun editBalance(): Unit = page("satu-akun-edit-saldo", state(bca), sheet = PageSheet.Balance)

    @Test
    fun loading(): Unit = page("satu-akun-muat", TransactionsFixture.loading(bca))
}
