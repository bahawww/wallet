package com.ivy.accounts

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith
import java.time.YearMonth

/** The pictures `saldo-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class BalanceForecastShot : KitShot() {
    private val usual = BalanceForecastState(
        baseCurrency = "IDR",
        months = BalanceForecastFixture.months(),
        isNothingFilled = false,
        toFill = null,
        failed = null,
    )

    private fun saldo(
        picture: String,
        frame: KitFrame,
        state: BalanceForecastState = usual,
        start: YearMonth? = null,
        open: KitOpen = KitOpen(),
        fontScale: Float = frame.fontScale,
        opensMonths: Boolean = false,
    ): Unit = shot(picture = picture, frame = frame, open = open, fontScale = fontScale) {
        BalanceForecastUi(
            state = state,
            start = start,
            onEvent = {},
            onBack = {},
            onBill = {},
            onAdd = {},
            opensMonths = opensMonths,
        )
    }

    @Test
    fun saldo(@TestParameter("L", "D", "K") frame: KitFrame): Unit = saldo("saldo", frame)

    @Test
    fun hugeFont(): Unit = saldo("saldo-huruf160", KitFrame.L, fontScale = 1.6f)

    @Test
    fun january(): Unit = saldo("saldo-januari", KitFrame.L, start = YearMonth.of(2027, 1))

    @Test
    fun monthSheet(): Unit = saldo("saldo-bulan", KitFrame.L, opensMonths = true)

    @Test
    fun nothingFilled() {
        val bca = KitFixtureDomain.accountId("bca")
        val state = usual.copy(
            months = BalanceForecastFixture.months(total = 0.0, payments = emptyList()),
            isNothingFilled = true,
            toFill = AccountUi(
                id = bca,
                name = "BCA",
                currency = "IDR",
                color = 0,
            ),
        )
        saldo("saldo-kosong", KitFrame.L, state)
    }

    @Test
    fun hidden(): Unit = saldo("saldo-hide", KitFrame.L, open = KitOpen(hidesAmounts = true))

    @Test
    fun loading(): Unit = saldo("saldo-muat", KitFrame.L, usual.copy(months = null))
}
