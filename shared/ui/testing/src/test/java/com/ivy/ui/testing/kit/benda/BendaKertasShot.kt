@file:Suppress("MagicNumber", "NoImplicitFunctionReturnType", "ArgumentListWrapping", "UnstableCollections", "MaximumLineLength")

package com.ivy.ui.testing.kit.benda

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.CalendarMark
import com.ivy.ui.kit.benda.CalendarMonth
import com.ivy.ui.kit.benda.Coupon
import com.ivy.ui.kit.benda.DailyBars
import com.ivy.ui.kit.benda.DateTile
import com.ivy.ui.kit.benda.Envelope
import com.ivy.ui.kit.benda.Jar
import com.ivy.ui.kit.benda.JarMotion
import com.ivy.ui.kit.benda.JarSticker
import com.ivy.ui.kit.benda.LoanTicket
import com.ivy.ui.kit.benda.MiniPrinter
import com.ivy.ui.kit.benda.NoteMotion
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.PrinterReceipt
import com.ivy.ui.kit.benda.ReceiptDayTotal
import com.ivy.ui.kit.benda.ReceiptFoldHead
import com.ivy.ui.kit.benda.ReceiptRow
import com.ivy.ui.kit.benda.ReceiptText
import com.ivy.ui.kit.benda.ReceiptTotals
import com.ivy.ui.kit.benda.SpiralPaper
import com.ivy.ui.kit.benda.TearCalendar
import com.ivy.ui.kit.benda.TrendSheet
import com.ivy.ui.kit.benda.paperGrid
import com.ivy.ui.kit.benda.receiptPadding
import com.ivy.ui.kit.benda.receiptPaper
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith

/** Pictures of the paper objects: `gambar/benda-{tren,kalender,amplop,karcis}`, and struk and toples. */
@RunWith(TestParameterInjector::class)
class BendaKertasShot(@param:TestParameter("L", "D") private val frame: KitFrame) : KitShot() {

    private val days = (1..24).map { KitFixture.spent(KitFixture.dec(it)).toDouble() }
    private val dayAxis = listOf(0 to "1", 30 to "31")
    private val monthNames = listOf("Jul", "Agu", "Sep", "Okt", "Nov", "Des")
    private val months = KitFixture.Months.takeLast(monthNames.size)

    private val perDay = TrendSheet(
        bars = true, n = 31, last = 23, rest = 23, lines = listOf(days), topRows = 4, axis = dayAxis,
        dayName = { "${it + 1}" }, describe = "Per hari", average = days.average(), peakText = "503 rb",
    )

    @Test
    fun trenHari() = tren("uji-benda-tren-hari", perDay)

    @Test
    fun trenPengeluaran() = tren(
        "uji-benda-tren-pengeluaran",
        TrendSheet(
            bars = false, n = 31, last = 23, rest = 23, lines = listOf(days.runningReduce(Double::plus)), topRows = 4,
            axis = dayAxis, dayName = { "${it + 1}" }, describe = "Pengeluaran",
            usual = (1..31).map { KitFixture.usualUntil(it).toDouble() },
            tags = { listOf("Biasanya" to "5,18 jt") }, tagUsual = true,
        ),
    )

    @Test
    fun trenSaldo() = tren(
        "uji-benda-tren-saldo",
        TrendSheet(
            bars = false, n = 6, last = 5, rest = 5, lines = listOf(months.map { it.endBalance.toDouble() }),
            topRows = 6, axis = monthNames.mapIndexed { i, s -> i to s }, dayName = { monthNames[it] },
            describe = "Total saldo", peakText = "12,45 jt",
        ),
    )

    @Test
    fun trenSelisih() = tren(
        "uji-benda-tren-selisih",
        TrendSheet(
            bars = false, n = 6, last = 5, rest = 5,
            lines = listOf(months.map { it.expense.toDouble() }, months.map { it.income.toDouble() }),
            topRows = 7, axis = monthNames.mapIndexed { i, s -> i to s }, dayName = { monthNames[it] },
            describe = "Selisih", tags = { listOf("Pengeluaran" to "4,26 jt", "Pemasukan" to "10 jt") },
        ),
    )

    @Test
    fun trenTahan() = tren("uji-benda-tren-tahan", perDay, hold = 11)

    private fun tren(name: String, sheet: TrendSheet, hold: Int = -1) =
        shot(name, frame, floating = null, height = 310) {
            BendaPage {
                val ink = PaperInk.of(Kit.colors.isDark)
                SpiralPaper(ink, pages = 4, current = 0, Modifier.fillMaxWidth().height(262.dp)) {
                    Box(Modifier.fillMaxSize().paperGrid(ink))
                    DailyBars(
                        sheet, ink, Kit.type.paint, Modifier.fillMaxSize(),
                        hold = { hold }, holdFade = { if (hold < 0) 0f else 1f },
                    )
                }
            }
        }

    @Test
    fun struk() = shot("uji-benda-struk", frame, floating = null, height = 640) {
        BendaPage {
            val ink = PaperInk.of(Kit.colors.isDark)
            val t = ReceiptText(Kit.type.paint, ink, LocalDensity.current)
            val side = receiptPadding(412f).dp
            PrinterReceipt(ink, 412f) {
                Column(Modifier.fillMaxWidth().receiptPaper(ink).padding(side, 20.dp, side, 26.dp)) {
                    ReceiptRow("24", "Warung Bu Sri", "28.000", ink, t)
                    ReceiptRow("24", "Gojek", "17.500", ink, t)
                    ReceiptDayTotal("45.500", ink, t)
                    ReceiptRow("23", "Gaji Desember", "+10.000.000", ink, t)
                    ReceiptRow("23", "Isi saldo GoPay", "500.000", ink, t, note = "BCA ke GoPay")
                    ReceiptRow("22", "Kopi Kenangan di stasiun dekat kantor", "1.284.500", ink, t)
                    ReceiptTotals(
                        listOf("Masuk" to "+10.000.000", "Keluar" to "4.260.000", "Selisih" to "+5.740.000"),
                        ink, t,
                    )
                }
                Column(
                    Modifier.fillMaxWidth()
                        .receiptPaper(ink, teethTop = true, teethBottom = false, bottomRadius = 3f)
                        .padding(horizontal = side),
                ) {
                    ReceiptFoldHead("Telat", "50.000", ink, t) {}
                }
            }
        }
    }

    @Test
    fun strukMini() = shot("uji-benda-struk-mini", frame, floating = null, height = 190) {
        BendaPage {
            Box(Modifier.fillMaxWidth(), Alignment.Center) { MiniPrinter(PaperInk.of(Kit.colors.isDark)) }
        }
    }

    @Test
    fun tanggal() = shot("uji-benda-tanggal", frame, floating = null, height = 100) {
        BendaPage {
            val ink = PaperInk.of(Kit.colors.isDark)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                DateTile("20", ink, Kit.type.paint)
                DateTile("24", ink, Kit.type.paint)
                DateTile("Jan", ink, Kit.type.paint)
            }
        }
    }

    @Test
    fun kalender() = shot("uji-benda-kalender", frame, floating = null, height = 390) {
        BendaPage {
            val done = listOf(1, 5, 8, 10, 15, 23)
            val marks = (done + listOf(20, 26, 30, 31)).map {
                CalendarMark(it, done = it in done, late = it == 20, tiles = listOf({ Square(19) }))
            } + CalendarMark(28, done = false, late = false, tiles = listOf({ Square(18) }, { Square(18) }))
            TearCalendar(
                months = listOf(
                    CalendarMonth("Desember", "2026", 31, lead = 1, prevDays = 30, today = 24, marks = marks),
                    CalendarMonth("Januari", "2027", 31, lead = 4, prevDays = 31, today = 0, marks = emptyList()),
                ),
                current = 0,
                selected = 0,
                weekdays = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"),
                ink = PaperInk.of(Kit.colors.isDark),
                text = Kit.type.paint,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    /** The place of a logo, black like in the picture. */
    @Composable
    private fun Square(side: Int) =
        Box(Modifier.size(side.dp).background(Kit.colors.on, RoundedCornerShape(2.dp)))

    @Test
    fun amplop() = shot("uji-benda-amplop", frame, floating = null, height = 470) {
        BendaPage(gap = 14.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Note(220_000.0, 1_500_000.0, 114, 179)
                Note(255_000.0, 1_200_000.0, 105, 179)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Note(88_000.0, 700_000.0, 125, 179)
                Note(-73_000.0, 500_000.0, 111, 179)
            }
        }
    }

    @Test
    fun amplopBesar() = shot("uji-benda-amplop-besar", frame, floating = null, height = 800) {
        BendaPage(gap = 14.dp) {
            Note(1_150_000.0, 2_430_000.0, 114, 215)
            Note(1_500_000.0, 2_780_000.0, 114, 215)
            Note(30_000.0, 1_310_000.0, 114, 215)
        }
    }

    @Test
    fun amplopKecil() = shot("uji-benda-amplop-kecil", frame, floating = null, height = 230) {
        BendaPage {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Note(220_000.0, 1_500_000.0, 114, 139, hidden = true)
                Note(0.0, 0.0, 114, 139)
            }
        }
    }

    /** Notes on the first visit (left) and after a change from 220.000 (right), in the middle of the move. */
    @Test
    fun amplopGerak() = shot("uji-benda-amplop-gerak", frame, floating = null, height = 260) {
        BendaPage {
            // Envelope stands still in inspection mode, so its motion needs that off
            CompositionLocalProvider(LocalInspectionMode provides false) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Note(220_000.0, 1_500_000.0, 114, 179, motion = NoteMotion({ 320f }, enterIndex = 0))
                    val before = 220_000.0 to 1_500_000.0
                    Note(120_000.0, 1_500_000.0, 114, 179, motion = NoteMotion({ 200f }, from = before))
                }
            }
        }
    }

    @Composable
    private fun Note(
        left: Double,
        limit: Double,
        seed: Int,
        width: Int,
        hidden: Boolean = false,
        motion: NoteMotion? = null,
    ) = Envelope(
        motion = motion,
        left = left, limit = limit, seed = seed, ink = PaperInk.of(Kit.colors.isDark), text = Kit.type.paint,
        overLabel = "Over", fiber = ImageBitmap.imageResource(R.drawable.kertas_serat),
        modifier = Modifier.width(width.dp).height((width * 210f / 180f).dp), hidden = hidden,
        eye = {
            Image(painterResource(R.drawable.kit_eye_off), null, Modifier.size((22 * width / 180f).dp))
        },
    ) {}

    @Test
    fun toples() = shot("uji-benda-toples", frame, floating = null, height = 700) {
        BendaPage(gap = 8.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pot(1, 0.0)
                Pot(2, 0.01)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pot(1, 0.07)
                Pot(2, 0.5)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pot(3, 0.99)
                Pot(4, 1.2)
            }
        }
    }

    /** Nabung at 250, 420, 560 and 760 ms, then Hide saldo and a mirrored pile. */
    @Test
    fun toplesGerak() = shot("uji-benda-toples-gerak", frame, floating = null, height = 700) {
        BendaPage(gap = 8.dp) {
            // Jar stands still in inspection mode, so its motion needs that off
            CompositionLocalProvider(LocalInspectionMode provides false) {
                listOf(listOf(250f, 420f), listOf(560f, 760f)).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { ms -> Pot(1, 0.5, motion = JarMotion(0.07) { ms }) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pot(1, 0.07, hidden = true)
                Pot(5, 0.25)
            }
        }
    }

    @Composable
    private fun Pot(slot: Int, part: Double, hidden: Boolean = false, motion: JarMotion? = null) {
        val width = 170
        Jar(
            slot = slot, part = part, ink = PaperInk.of(Kit.colors.isDark),
            modifier = Modifier.width(width.dp).height((width * 238f / 200f).dp), hidden = hidden, motion = motion,
        ) {
            val percent = when {
                hidden -> null
                part >= 1 -> "100%"
                else -> "${minOf(99, Math.round(part * 100).toInt())}%"
            }
            JarSticker(width / 100f, percent, part >= 1, Kit.type.paint) { side, tint ->
                Image(
                    painterResource(R.drawable.kit_cat_tabungan), null, Modifier.size(side.dp),
                    colorFilter = ColorFilter.tint(tint),
                )
            }
        }
    }

    private val raka = listOf("Sep", "Okt", "Nov", "Des", "Jan").map { Coupon("28", it, "300 rb") }
    private val sinta = listOf(Coupon("31", "Des", "250 rb"))
    private val dimas = listOf(Coupon("5", "Des", "200 rb"), Coupon("5", "Jan", "200 rb"))

    @Test
    fun karcis() = shot("uji-benda-karcis", frame, floating = null, height = 570) {
        BendaPage(gap = 20.dp) {
            Ticket(raka, paid = 3)
            Ticket(sinta, paid = 0)
            Ticket(dimas, paid = 1)
            Ticket(raka, paid = 3, small = false)
        }
    }

    /** Coupons coming loose after a payment, and a loan without a due date or fully paid. */
    @Test
    fun karcisSobek() = shot("uji-benda-karcis-sobek", frame, floating = null, height = 450) {
        BendaPage(gap = 20.dp) {
            CompositionLocalProvider(LocalInspectionMode provides false) {
                Ticket(raka, paid = 3, small = false, tearFrom = 1, ms = 620f)
            }
            Ticket(raka, paid = 5)
            Ticket(emptyList(), paid = 0)
        }
    }

    @Composable
    private fun Ticket(
        coupons: List<Coupon>,
        paid: Int,
        small: Boolean = true,
        tearFrom: Int = paid,
        ms: Float = Float.MAX_VALUE,
    ) = LoanTicket(
        coupons, paid, small, PaperInk.of(Kit.colors.isDark), Kit.type.paint, Modifier.fillMaxWidth(),
        tearFrom = tearFrom, tear = { ms },
    ) {
        Box(Modifier.fillMaxWidth().height((if (small) 42 else 52).dp))
    }
}
