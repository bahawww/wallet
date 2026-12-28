package com.ivy.accounts

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `akun-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class AccountsShot : KitShot() {
    private val fixture = AccountsShotFixture

    private fun accounts(
        picture: String,
        frame: KitFrame,
        state: AccountsState = fixture.state(),
        popup: AccountsPopup = AccountsPopup.None,
        open: KitOpen = KitOpen(),
        fontScale: Float = frame.fontScale,
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = floatingOn(KitTab.Home),
        open = open,
        fontScale = fontScale,
    ) {
        AccountsPage(state = state, onEvent = {}, onBack = {}, onOpen = {}, opened = popup)
    }

    private val foreign = fixture.state(
        accounts = listOf(fixture.dollars) + fixture.usual + fixture.card,
        total = 31_648_350.0,
        monthEnd = 31_848_350.0,
    )

    private val compact = fixture.state().copy(isCompact = true)

    @Test
    fun akun(@TestParameter("L", "D", "K") frame: KitFrame): Unit = accounts("akun", frame)

    @Test
    fun hugeFont(): Unit = accounts("akun-besar", KitFrame.L, fontScale = 1.6f)

    @Test
    fun foreign(): Unit = accounts("akun-asing", KitFrame.L, foreign)

    @Test
    fun outside() {
        val state = foreign.copy(
            accounts = foreign.accounts
                .map { if (it == fixture.darurat) it.copy(isInTotal = false) else it }
                .toImmutableList(),
            total = 29_648_350.0,
            monthEnd = 29_848_350.0,
        )
        accounts("akun-luar", KitFrame.D, state, open = KitOpen(scroll = 190))
    }

    @Test
    fun empty() {
        val state = fixture.state(accounts = emptyList(), total = 0.0)
        accounts("akun-kosong", KitFrame.L, state.copy(isNewApp = true))
    }

    @Test
    fun newApp() {
        val unfilled = listOf(fixture.tunai, fixture.gopay, fixture.bca)
            .map { it.copy(balance = null) }
        val state = fixture.state(accounts = unfilled, total = 0.0).copy(
            isNewApp = true,
            toFill = unfilled.last(),
            spent = 0.0,
        )
        accounts("akun-baru", KitFrame.L, state)
    }

    @Test
    fun loading() {
        val state = fixture.state(accounts = fixture.usual.map { it.copy(balance = null) })
        accounts("akun-muat", KitFrame.L, state.copy(isLoading = true))
    }

    @Test
    fun parts(@TestParameter("L", "D") frame: KitFrame): Unit =
        accounts("akun-porsi", frame, popup = AccountsPopup.Total)

    @Test
    fun fiveParts() {
        val state = fixture.state(
            accounts = fixture.usual + fixture.ovo + fixture.card,
            total = 11_900_000.0,
            monthEnd = 12_100_000.0,
        )
        accounts("akun-porsi-lima", KitFrame.L, state, AccountsPopup.Total)
    }

    @Test
    fun sort(@TestParameter("L", "D") frame: KitFrame): Unit =
        accounts("akun-urut", frame, popup = AccountsPopup.Sort)

    @Test
    fun sortMenu(): Unit = accounts(
        "akun-naik",
        KitFrame.L,
        popup = AccountsPopup.Sort,
        open = KitOpen(held = "GoPay"),
    )

    @Test
    fun reserve(): Unit = accounts("akun-cadangan", KitFrame.L, popup = AccountsPopup.Reserve)

    @Test
    fun reserveShort(): Unit = accounts(
        "akun-cadangan-kurang",
        KitFrame.D,
        fixture.state(reserve = 15_000_000.0),
        AccountsPopup.Reserve,
    )

    @Test
    fun hidden(): Unit = accounts("akun-hide", KitFrame.L, open = KitOpen(hidesAmounts = true))

    @Test
    fun compact(@TestParameter("L", "D") frame: KitFrame): Unit =
        accounts("akun-ringkas", frame, compact)

    @Test
    fun twoOfOneBank(): Unit = accounts(
        "akun-kembar",
        KitFrame.L,
        fixture.state(
            accounts = persistentListOf(fixture.bca, fixture.secondBca) + fixture.usual.drop(1),
            total = 15_450_000.0,
            monthEnd = 15_650_000.0,
        ),
    )
}
