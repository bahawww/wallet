@file:Suppress("MagicNumber")

package com.ivy.trends

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.data.model.Transaction
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.domain.money.openingTransaction
import com.ivy.ui.R
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.kit.model.KitUnit
import com.ivy.ui.testing.kit.KitClock
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import java.math.BigDecimal
import java.time.YearMonth
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import org.junit.Test
import org.junit.runner.RunWith

private val December = KitPeriod.Month(YearMonth.of(2026, 12))

/** The pictures `tren-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class TrendsShot : KitShot() {

    private val insight = floatingOn(KitTab.Insight)

    private fun state(
        sheet: TrendsSheet = TrendsSheet.PerDay,
        range: TrendsRange = TrendsRange.SixMonths,
        period: KitPeriod = December,
        startDay: Int = 1,
        transactions: List<Transaction> = KitFixtureDomain.transactions(KitFixture.All),
        content: TrendsContent? = null,
    ): TrendsState = TrendsState(
        period = period,
        startDay = startDay,
        sheet = sheet,
        range = range,
        content = content ?: TrendsContent.Shown(
            trends = kitCalculator(transactions = transactions, startDay = startDay).trends(period),
            currency = KitFixture.Currency,
        ),
        isDrawn = true,
        firstYear = 2025,
        monthlySpending = persistentMapOf(),
    )

    private fun trends(
        picture: String,
        frame: KitFrame,
        state: () -> TrendsState,
        held: Int = -1,
        open: KitOpen = KitOpen(),
    ): Unit = shot(picture, frame, insight, open = open) {
        TrendsUi(state = state(), onEvent = {}, pages = { Pages() }, held = held)
    }

    @Composable
    private fun Pages() {
        Segmented(
            items = persistentListOf(
                stringResource(R.string.k3_common_category),
                stringResource(R.string.k3_common_trend),
                stringResource(R.string.k3_common_report),
            ),
            selected = 1,
            onSelect = {},
        )
    }

    @Test
    fun perDay(@TestParameter frame: KitFrame3): Unit = trends("tren", frame.frame, { state() })

    @Test
    fun perDayRead(): Unit = trends("tren-baca", KitFrame.L, { state() }, held = 4)

    @Test
    fun monthOver(): Unit =
        trends("tren-lalu", KitFrame.L, { state(period = KitPeriod.Month(YearMonth.of(2026, 9))) })

    @Test
    fun sixMonthsInWeeks(): Unit =
        trends("tren-minggu", KitFrame.L, { state(period = KitPeriod.Last(6, KitUnit.Month)) })

    @Test
    fun sevenDays(): Unit = trends("tren-7hari", KitFrame.L, { state(period = KitPeriod.Last(7, KitUnit.Day)) })

    @Test
    fun monthToCome(): Unit =
        trends("tren-depan", KitFrame.L, { state(period = KitPeriod.Month(YearMonth.of(2027, 1))) })

    @Test
    fun scrolled(): Unit = trends("tren-bawah", KitFrame.L, { state() }, open = KitOpen(scroll = 300))

    @Test
    fun spending(): Unit = trends("tren-pakai", KitFrame.L, { state(TrendsSheet.Spending) })

    @Test
    fun spendingReadDark(): Unit =
        trends("tren-pakai-baca", KitFrame.D, { state(TrendsSheet.Spending) }, held = 14)

    @Test
    fun spendingReadLargeText(): Unit =
        trends("tren-pakai", KitFrame.K, { state(TrendsSheet.Spending) }, held = 14)

    @Test
    fun spendingOfAll(): Unit =
        trends("tren-pakai-tanpa", KitFrame.L, { state(TrendsSheet.Spending, period = KitPeriod.All) })

    @Test
    fun monthFromPayday(): Unit =
        trends("tren-gajian", KitFrame.L, { state(TrendsSheet.Spending, startDay = 25) }, held = 19)

    @Test
    fun balance(): Unit = trends("tren-saldo", KitFrame.L, { state(TrendsSheet.Balance) })

    @Test
    fun balanceOfAll(): Unit =
        trends("tren-saldo-semua", KitFrame.D, { state(TrendsSheet.Balance, TrendsRange.All) })

    @Test
    fun balanceRead(): Unit =
        trends("tren-saldo-baca", KitFrame.L, { state(TrendsSheet.Balance, TrendsRange.TwelveMonths) }, held = 8)

    @Test
    fun balanceBelowZero(): Unit = trends("tren-saldo-minus", KitFrame.L, {
        val bank = KitFixtureDomain.accounts().first()
        val opening = openingTransaction(
            account = bank,
            amount = BigDecimal(-8_000_000),
            title = NotBlankTrimmedString.unsafe("Saldo awal"),
            time = KitClock.utcNow(),
        )
        state(
            sheet = TrendsSheet.Balance,
            range = TrendsRange.TwelveMonths,
            transactions = KitFixtureDomain.transactions(KitFixture.All) + listOfNotNull(opening),
        )
    })

    @Test
    fun difference(): Unit = trends("tren-selisih", KitFrame.L, { state(TrendsSheet.Difference) })

    @Test
    fun differenceDark(): Unit =
        trends("tren-selisih", KitFrame.D, { state(TrendsSheet.Difference, TrendsRange.TwelveMonths) })

    @Test
    fun differenceLargeText(): Unit = trends("tren-selisih", KitFrame.K, { state(TrendsSheet.Difference) })

    @Test
    fun differenceRead(): Unit =
        trends("tren-selisih-baca", KitFrame.L, { state(TrendsSheet.Difference) }, held = 2)

    @Test
    fun amountsHidden(): Unit = trends(
        "tren-hide",
        KitFrame.L,
        { state(TrendsSheet.Spending) },
        open = KitOpen(hidesAmounts = true),
    )

    @Test
    fun incomeHidden(): Unit = trends(
        "tren-tanpa-pemasukan",
        KitFrame.L,
        { state(TrendsSheet.Difference) },
        open = KitOpen(hidesIncome = true),
    )

    @Test
    fun nothingRecorded(@TestParameter frame: LightDark): Unit =
        trends("tren-kosong", frame.frame, { state(transactions = emptyList()) })

    @Test
    fun loading(): Unit = trends("tren-muat", KitFrame.L, { state(content = TrendsContent.Loading) })

    @Test
    fun outOfMemory(@TestParameter frame: LightDark): Unit =
        trends("tren-gagal", frame.frame, { state(content = TrendsContent.Failed(isOutOfMemory = true)) })
}

/** The three sizes of a screen. */
enum class KitFrame3(val frame: KitFrame) { L(KitFrame.L), D(KitFrame.D), K(KitFrame.K) }

enum class LightDark(val frame: KitFrame) { L(KitFrame.L), D(KitFrame.D) }
