package com.ivy.settings

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `lainnya-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class MoreShot : KitShot() {

    private val next = NextBill("YouTube", 59_000.0, "IDR", KitFixture.dec(26))
    private val state = MoreState(today = KitFixture.Today, isLoading = false, next = next)

    private fun more(
        picture: String,
        frame: KitFrame,
        shown: MoreState,
        open: KitOpen = KitOpen(),
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = floatingOn(KitTab.More),
        open = open,
    ) { MoreUi(shown, onOpen = {}) }

    @Test
    fun more(@TestParameter("L", "D", "K") frame: KitFrame): Unit = more("lainnya", frame, state)

    @Test
    fun noBill(): Unit = more("lainnya-kosong", KitFrame.L, state.copy(next = null))

    @Test
    fun hidden(): Unit = more("lainnya-hide", KitFrame.D, state, KitOpen(hidesAmounts = true))

    @Test
    fun loading(): Unit = more("lainnya-memuat", KitFrame.L, state.copy(isLoading = true, next = null))
}
