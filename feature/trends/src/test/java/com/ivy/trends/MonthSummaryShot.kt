@file:Suppress("MagicNumber")

package com.ivy.trends

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import java.time.YearMonth
import kotlinx.collections.immutable.persistentMapOf
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `bulan-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class MonthSummaryShot : KitShot() {

    private fun month(
        picture: String,
        frame: KitFrame,
        month: YearMonth = YearMonth.of(2026, 11),
        open: KitOpen = KitOpen(),
    ): Unit = shot(picture, frame, open = open) {
        MonthSummaryUi(
            state = MonthSummaryState(
                month = month,
                startDay = 1,
                isPanel = false,
                content = MonthSummaryContent.Shown(kitCalculator().summary(month), KitFixture.Currency),
                firstYear = 2025,
                monthlySpending = persistentMapOf(),
            ),
            onEvent = {},
            onBack = {},
        )
    }

    @Test
    fun monthOver(@TestParameter frame: KitFrame3): Unit = month("bulan", frame.frame)

    @Test
    fun firstMonth(): Unit = month("bulan-pertama", KitFrame.L, YearMonth.of(2025, 10))

    @Test
    fun amountsHidden(): Unit = month("bulan-hide", KitFrame.L, open = KitOpen(hidesAmounts = true))

    @Test
    fun currentMonth(): Unit = month("bulan-kini", KitFrame.L, YearMonth.of(2026, 12))
}
