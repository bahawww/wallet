package com.ivy.ui.kit.input

import androidx.compose.runtime.Composable
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitPeriod
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

enum class PeriodPart { Months, Dates, Last }

/**
 * [startDay] = "Awal bulan". [firstYear] = year of the first transaction, the last one is the next year.
 * [spending] = what the cells show; [onYear] asks for it when another year comes. [part] is where it opens (snapshot, or the part in use).
 */
@Composable
fun PeriodSheet(
    period: KitPeriod,
    startDay: Int,
    onPick: (KitPeriod) -> Unit,
    onDismiss: () -> Unit,
    firstYear: Int,
    spending: Map<YearMonth, Double> = emptyMap(),
    onYear: (Int) -> Unit = {},
    part: PeriodPart = PeriodPart.Months,
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04b PeriodSheet") }
}

/** "Desember", "Jan 2025", "5 – 18 Des", "7 hari terakhir": "Nama di bilah" of 04b. The one function for bar, Filter and PDF. */
@Composable
fun periodName(period: KitPeriod, startDay: Int, today: LocalDate, locale: Locale): String = TODO("04b Nama di bilah")

/** [interval] null = Sekali. [isWheel] = open on "Tiap ...", for a snapshot. */
@Composable
fun IntervalSheet(
    title: String,
    interval: KitInterval?,
    onPick: (KitInterval?) -> Unit,
    onDismiss: () -> Unit,
    isWheel: Boolean = false,
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04b IntervalSheet") }
}

/** "Tiap bulan", "Tiap 2 minggu", "Sekali". */
@Composable
fun intervalName(interval: KitInterval?): String = TODO("04b IntervalSheet")
