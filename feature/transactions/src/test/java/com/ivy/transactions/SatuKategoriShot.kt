package com.ivy.transactions

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.navigation.TransactionsScreen
import com.ivy.transactions.TransactionsFixture.categoryScreen
import com.ivy.transactions.TransactionsFixture.data
import com.ivy.transactions.TransactionsFixture.history
import com.ivy.transactions.TransactionsFixture.row
import com.ivy.transactions.TransactionsFixture.state
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `satu-kategori-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class SatuKategoriShot : KitShot() {
    private fun page(
        picture: String,
        state: TransactionsState,
        frame: KitFrame = KitFrame.L,
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = floatingOn(KitTab.Home, KitDock.AddOnly),
    ) {
        TransactionsPage(state = state, onEvent = {}, onBack = {}, onOpen = {})
    }

    private val food = categoryScreen("makan")

    @Test
    fun category(@TestParameter("L", "K") frame: KitFrame): Unit =
        page("satu-kategori", state(food), frame)

    @Test
    fun dark(): Unit = page("satu-kategori", state(categoryScreen("hiburan")), KitFrame.D)

    @Test
    fun bothSides() {
        val rows = KitFixture.All + row(20, "Refund GoFood", "makan", "gopay", 50_000)
        page(
            picture = "satu-kategori-dua",
            state = state(food, data(transactions = history(rows.sortedByDescending { it.date }))),
        )
    }

    @Test
    fun empty(): Unit = page(
        picture = "satu-kategori-kosong",
        state = state(
            TransactionsScreen(categoryId = TransactionsFixture.Kucing.id.value),
            data(categories = KitFixtureDomain.categories() + TransactionsFixture.Kucing),
        ),
    )

    @Test
    fun unspecified() {
        val rows = KitFixture.All + row(20, "Parkir", "none", "tunai", -5_000)
        page(
            picture = "satu-kategori-tanpa",
            state = state(
                TransactionsScreen(unspecifiedCategory = true),
                data(transactions = history(rows.sortedByDescending { it.date })),
            ),
        )
    }

    @Test
    fun transfers(): Unit = page(
        picture = "satu-kategori-transfer",
        state = state(
            TransactionsScreen(
                unspecifiedCategory = true,
                transactionType = TransactionType.EXPENSE,
                accountIdFilterList = listOf(TransactionsFixture.accountId("bca")),
                // The chart marks its transfers this way
                transactions = KitFixtureDomain.legacyTransactions().filter { it.type == TransactionType.TRANSFER },
            )
        ),
    )

    @Test
    fun loading(): Unit = page("satu-kategori-muat", TransactionsFixture.loading(food))
}
