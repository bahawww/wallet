@file:Suppress("MagicNumber")

package com.ivy.planned.list

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.data.model.IntervalType
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.testing.kit.FxBill
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

/** The pictures `langganan-*` of docs/wallet-3/gambar, without `langganan-baru-*`. */
@RunWith(TestParameterInjector::class)
class LanggananShot : KitShot() {
    /** `y=9999` of the picture: the end of the page while "Selesai" was still closed, then opened. */
    private val bottomScroll = 562

    private fun langganan(
        picture: String,
        frame: KitFrame,
        state: PlannedPaymentsScreenState = BillsFixture.state(),
        open: KitOpen = KitOpen(),
        isAskingToSkip: Boolean = false,
    ): Unit = shot(picture = picture, frame = frame, floating = floatingOn(KitTab.More), open = open) {
        LanggananUi(state, onEvent = {}, isAskingToSkip = isAskingToSkip)
    }

    @Test
    fun month(@TestParameter("L", "D", "K") frame: KitFrame): Unit = langganan("langganan", frame)

    @Test
    fun bottom(): Unit =
        langganan("langganan-bawah", KitFrame.L, BillsFixture.state(isDoneOpen = true), KitOpen(scroll = bottomScroll))

    @Test
    fun picked(@TestParameter("L", "D") frame: KitFrame): Unit =
        langganan("langganan-pilih", frame, BillsFixture.state(day = KitFixture.dec(28)))

    @Test
    fun january(): Unit =
        langganan("langganan-januari", KitFrame.L, BillsFixture.state(month = YearMonth.of(2027, 1)))

    @Test
    fun sixWeeks(): Unit =
        langganan("langganan-6minggu", KitFrame.L, BillsFixture.state(month = YearMonth.of(2027, 5)))

    @Test
    fun byAmount(): Unit = langganan("langganan-jumlah", KitFrame.L, BillsFixture.state(isByAmount = true))

    @Test
    fun weekly() {
        val lesson = BillsFixture.rule(
            "Les gitar",
            "hiburan",
            "gopay",
            75_000.0,
            KitFixture.dec(25),
            IntervalType.WEEK,
        )
        val data = BillsFixture.data(rules = KitFixtureDomain.rules() + lesson)
        langganan("langganan-minggu", KitFrame.L, BillsFixture.state(data, month = YearMonth.of(2027, 1)))
    }

    @Test
    fun empty() {
        val data = BillsFixture.data(rules = emptyList(), transactions = emptyList())
        langganan("langganan-kosong", KitFrame.L, BillsFixture.state(data))
    }

    @Test
    fun hidden(): Unit = langganan("langganan-hide", KitFrame.D, open = KitOpen(hidesAmounts = true))

    @Test
    fun loading(@TestParameter("L", "D") frame: KitFrame): Unit = langganan(
        "langganan-muat",
        frame,
        BillsFixture.state().copy(isLoading = true, months = persistentListOf()),
    )

    @Test
    fun twoOverdue(): Unit = langganan("langganan-telat2", KitFrame.L, BillsFixture.state(withClassMoney()))

    @Test
    fun skipAll(): Unit = langganan(
        "langganan-skipsemua",
        KitFrame.L,
        BillsFixture.state(withClassMoney()),
        isAskingToSkip = true,
    )

    private fun withClassMoney(): BillsData {
        val due = LocalDate.of(2026, 12, 18)
        val rule = BillsFixture.rule("Kas kelas", "tagihan", "tunai", 20_000.0, due)
        val bill = FxBill("Kas kelas", "tagihan", "tunai", 20_000, due)
        val unpaid = BillsFixture.unpaid(bill)
        return BillsFixture.data(
            rules = KitFixtureDomain.rules() + rule,
            transactions = BillsFixture.transactions() + unpaid,
        )
    }
}
