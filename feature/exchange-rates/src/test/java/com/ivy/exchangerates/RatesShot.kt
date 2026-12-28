package com.ivy.exchangerates

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import java.time.LocalDate
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `kurs-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class RatesShot : KitShot() {

    private val rows = KitFixture.Rates.map { RateUi(it.code, it.rupiah, isOwn = false, canDelete = true) }

    private val ownYen = rows.map { if (it.code == "JPY") it.copy(price = 108.25, isOwn = true) else it }

    private fun state(
        rows: List<RateUi> = this.rows,
        selected: String = "USD",
        base: String = "IDR",
        status: RatesStatus = RatesStatus.Ready,
    ): RatesState = RatesState(
        base = base,
        status = status,
        rows = rows.toImmutableList(),
        selected = selected,
        date = LocalDate.of(2026, 12, 24),
        known = rows.map { it.code }.toImmutableSet(),
    )

    private fun page(
        picture: String,
        frame: KitFrame,
        state: RatesState = state(),
        start: RatesStart = RatesStart(),
        // A snapshot has one frame: the dock that HideDock takes away is left out here
        dock: KitDock = if (start.isTyping) KitDock.None else KitDock.Tabs,
    ): Unit = shot(picture = picture, frame = frame, floating = floatingOn(KitTab.More, dock)) {
        RatesPage(state = state, onEvent = {}, onBack = {}, start = start)
    }

    @Test
    fun kurs(@TestParameter("L", "D", "K") frame: KitFrame): Unit = page("kurs", frame)

    @Test
    fun typing(): Unit = page("kurs-ketik", KitFrame.L, start = RatesStart(amount = 25_000.0, isTyping = true))

    @Test
    fun swapped(): Unit =
        page("kurs-tukar", KitFrame.D, start = RatesStart(amount = 1_000_000.0, toBase = false))

    @Test
    fun dollarApp() {
        val dollar = KitFixture.Rates.first().rupiah
        val others = (listOf("IDR" to 1.0) + KitFixture.Rates.drop(1).map { it.code to it.rupiah })
            .map { (code, price) -> RateUi(code, price / dollar, isOwn = false, canDelete = true) }
        page("kurs-usd", KitFrame.D, state(others, selected = "EUR", base = "USD"))
    }

    @Test
    fun own(): Unit = page("kurs-sendiri", KitFrame.L, state(ownYen, selected = "JPY"))

    @Test
    fun change(): Unit = page(
        "kurs-ubah",
        KitFrame.L,
        state(ownYen, selected = "JPY"),
        RatesStart(popup = RatesPopup.Rate("JPY", isNew = false)),
    )

    @Test
    fun delete(): Unit = page(
        "kurs-hapus",
        KitFrame.L,
        state(ownYen, selected = "JPY"),
        RatesStart(popup = RatesPopup.Delete("JPY")),
    )

    @Test
    fun add(): Unit = page("kurs-tambah", KitFrame.L, start = RatesStart(popup = RatesPopup.Add))

    @Test
    fun ownCode(): Unit = page(
        "kurs-kode",
        KitFrame.L,
        state(rows.take(2) + RateUi("EMAS", 1_450_000.0, isOwn = true, canDelete = true), selected = "EMAS"),
        RatesStart(amount = 2.0),
    )

    @Test
    fun largeNumber(): Unit = page("kurs-minimum", KitFrame.K, start = RatesStart(amount = 987_654_321.0))

    @Test
    fun offline(@TestParameter("L", "D") frame: KitFrame): Unit =
        page("kurs-kosong", frame, state(status = RatesStatus.Offline))

    @Test
    fun loading(): Unit = page("kurs-muat", KitFrame.L, state(status = RatesStatus.Loading))
}
