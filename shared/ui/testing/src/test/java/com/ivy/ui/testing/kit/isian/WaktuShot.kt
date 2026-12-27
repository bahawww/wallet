@file:Suppress("MagicNumber", "TooManyFunctions")

package com.ivy.ui.testing.kit.isian

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.R
import com.ivy.ui.kit.input.DateSheet
import com.ivy.ui.kit.input.DateTimeSheet
import com.ivy.ui.kit.input.PeriodPart
import com.ivy.ui.kit.input.PeriodSheet
import com.ivy.ui.kit.input.TimeSheet
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.KitOpen
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

private val Noon = LocalTime.of(12, 17)
private val Tuesday = KitFixture.dec(22)

/** Date, time and period of 04 and 04b. */
@RunWith(TestParameterInjector::class)
class WaktuShot : KitShot() {
    @Test
    fun tanggal(@TestParameter("L", "D") frame: KitFrame): Unit = shot("lembar-tanggal", frame) { Tanggal() }

    @Test
    fun tanggalBulan(): Unit = shot("lembar-tanggal-bulan", KitFrame.L) { Tanggal(isMonths = true) }

    @Test
    fun tanggalJam(@TestParameter("L", "D") frame: KitFrame): Unit = shot("lembar-tanggal-jam", frame) {
        DateTimeSheet(LocalDateTime.of(Tuesday, Noon), onSave = {}, onDismiss = {})
    }

    @Test
    fun jam(@TestParameter("L", "D") frame: KitFrame): Unit = shot("lembar-jam", frame) {
        TimeSheet(stringResource(R.string.k3_common_time), Noon, onSave = {}, onDismiss = {})
    }

    @Test
    fun jamKetik(): Unit = shot("lembar-jam-ketik", KitFrame.L) {
        TimeSheet(stringResource(R.string.k3_common_time), Noon, onSave = {}, onDismiss = {}, isTyping = true)
    }

    @Test
    fun jam12(@TestParameter("L", "D") frame: KitFrame): Unit = shot("lembar-jam-12", frame, language = "en") {
        TimeSheet(stringResource(R.string.k3_common_time), Noon, onSave = {}, onDismiss = {}, is24Hours = false)
    }

    @Test
    fun periode(): Unit = shot("lembar-periode", KitFrame.L) { Periode() }

    @Test
    fun periodeGajian(): Unit = shot("lembar-periode-gajian", KitFrame.D) { Periode(startDay = 25) }

    @Test
    fun periodeBesar(): Unit = shot("lembar-periode-besar", KitFrame.L, width = 360, height = 780, fontScale = 1.3f) {
        Periode()
    }

    @Test
    fun periodeTanggal(@TestParameter("L", "D") frame: KitFrame): Unit = shot("lembar-periode-tanggal", frame) {
        Periode(Range, part = PeriodPart.Dates)
    }

    @Test
    fun periodeTanggalBesar(): Unit =
        shot("lembar-periode-tanggal-besar", KitFrame.L, width = 360, height = 780, fontScale = 1.3f) {
            Periode(Range, part = PeriodPart.Dates)
        }

    @Test
    fun periodeLompat(): Unit = shot(
        picture = "lembar-periode-lompat",
        frame = KitFrame.L,
        open = KitOpen(held = "Pilih bulan dan tahun, Desember 2026"),
    ) { Periode(Range, part = PeriodPart.Dates) }

    @Test
    fun periodeTerakhir(): Unit = shot("lembar-periode-terakhir", KitFrame.L) { Periode(part = PeriodPart.Last) }

    @Composable
    private fun Tanggal(isMonths: Boolean = false): Unit = DateSheet(
        title = stringResource(R.string.k3_common_date),
        date = Tuesday,
        onSave = {},
        onDismiss = {},
        max = KitFixture.Today,
        isMonths = isMonths,
    )

    @Composable
    private fun Periode(
        period: KitPeriod = KitPeriod.Month(YearMonth.of(2026, 12)),
        startDay: Int = 1,
        part: PeriodPart = PeriodPart.Months,
    ): Unit = PeriodSheet(
        period = period,
        startDay = startDay,
        onPick = {},
        onDismiss = {},
        firstYear = 2025,
        spending = KitFixture.Months.associate { YearMonth.of(it.year, it.month) to it.expense.toDouble() },
        part = part,
    )

    private companion object {
        val Range = KitPeriod.Range(KitFixture.dec(5), KitFixture.dec(18))
    }
}
