@file:Suppress(
    "MagicNumber",
    "LongMethod",
    "CyclomaticComplexMethod",
    "NestedBlockDepth",
    "MaxLineLength",
    "MaximumLineLength",
    "ArgumentListWrapping",
    "PropertyWrapping",
)

package com.ivy.loans.loan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import com.android.resources.Density
import com.android.resources.NightMode
import com.android.resources.ScreenOrientation
import com.android.resources.ScreenRatio
import com.android.resources.ScreenSize
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.system.IvyMaterial3Theme
import com.ivy.loans.SlipHead
import com.ivy.loans.SlipText
import com.ivy.loans.slipSizes
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.Coupon
import com.ivy.ui.kit.benda.LoanTicket
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.SharedLoanTicket
import com.ivy.ui.kit.frame.LocalKitNow
import com.ivy.ui.testing.kit.KitClock
import com.ivy.ui.testing.kit.KitFixture
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.util.Locale
import java.util.TimeZone
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pixel-level Paparazzi proof for SharedLoanTicket during I lent <-> I owe side switches.
 * No reference images are stored in src/test/snapshots; frames are rendered in memory and checked directly.
 */
class SharedLoanTicketPixelTest {

    private val capture = CaptureHandler()
    private val progressValues = listOf(0f, 0.02f, 0.5f, 0.98f, 1f)
    private val pageWidthDp = 412
    private val pageHeightDp = 240
    private val padX = 20.dp
    private val padY = 48.dp
    private val dpi = 240
    private val pxPerDp = 1.5f

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = device(dark = false),
        showSystemUi = false,
        useDeviceResolution = true,
        snapshotHandler = capture,
    )

    @Test
    fun `same-height shared ticket matches resting outline, shadow, and perforation at every progress`() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        TimeZone.setDefault(TimeZone.getTimeZone(KitFixture.Zone))
        val lendCoupons = listOf(Coupon("28", "Des", "300rb"), Coupon("28", "Jan", "300rb"))
        val borrowCoupons = listOf(Coupon("5", "Jan", "200rb"), Coupon("5", "Feb", "200rb"), Coupon("5", "Mar", "200rb"))
        val lendSlip = SlipText("Raka", "900 rb dari 1,5 jt", "600.000", isQuiet = false)
        val borrowSlip = SlipText("Sinta", "150 rb dari 600 rb", "450.000", isQuiet = false)

        val failures = mutableListOf<String>()
        for (dark in listOf(false, true)) {
            val tag = if (dark) "dark" else "light"
            val lendH = renderWithHeight(dark, "rest-lend-$tag") { onH ->
                RestingSlip(lendCoupons, paid = 0, slip = lendSlip, dark = dark, onHeight = onH)
            }
            val borrowH = renderWithHeight(dark, "rest-borrow-$tag") { onH ->
                RestingSlip(borrowCoupons, paid = 1, slip = borrowSlip, dark = dark, onHeight = onH)
            }
            val restLend = lendH.first
            val restBorrow = borrowH.first
            val framesWithH = progressValues.associateWith { p ->
                renderWithHeight(dark, "shared-$tag-$p") { onH ->
                    SharedSlip(lendCoupons, 0, lendSlip, borrowCoupons, 1, borrowSlip, p, dark, onHeight = onH)
                }
            }
            val frames = framesWithH.mapValues { it.value.first }
            saveStripIfRequested("debts-same-$tag", restLend, restBorrow, frames)

            val ticketLeft = (20 * pxPerDp).roundToInt()
            val ticketRight = ((pageWidthDp - 20) * pxPerDp).roundToInt()
            val ticketTop = (48 * pxPerDp).roundToInt()
            val midX = (ticketLeft + ticketRight) / 2
            val bg = if (dark) 0 else 255

            for (p in progressValues) {
                val img = frames.getValue(p)
                val ticketHeight = framesWithH.getValue(p).second
                val bottomEdgeY = ticketTop + ticketHeight
                val ref = if (p >= 0.45f) restBorrow else restLend
                val refHeight = if (p >= 0.45f) borrowH.second else lendH.second
                // 1. Bottom outer halo must exist directly below the straight bottom edge (light mode uses halo; dark mode checks exact match)
                val bottomDiffRest = (0..2).maxOf { dy -> maxChannelDiff(ref.getRGB(midX, ticketTop + refHeight + dy), bg) }
                val bottomDiffShared = (0..2).maxOf { dy -> maxChannelDiff(img.getRGB(midX, bottomEdgeY + dy), bg) }
                if (bottomDiffShared < max(4, bottomDiffRest - 2)) {
                    failures += "[$tag p=$p] bottom edge halo missing/weak at y=$bottomEdgeY: shared=$bottomDiffShared rest=$bottomDiffRest"
                }

                // 2. No extra dark halo line on the perforation inside coupon paper
                val actualPerfY = bottomEdgeY - (36 * pxPerDp).roundToInt()
                val refPerfY = ticketTop + refHeight - (36 * pxPerDp).roundToInt()
                val perfWorst = (midX - 24..midX + 24).maxOf { x ->
                    (1..4).maxOf { dy ->
                        pixelDiff(img.getRGB(x, actualPerfY + dy), ref.getRGB(x, refPerfY + dy))
                    }
                }
                if (perfWorst > 2) {
                    failures += "[$tag p=$p] perforation band differs from resting slip (max diff=$perfWorst)"
                }

                // 3. Entire area outside header text & coupon text boxes must match resting slip
                //    (only when both sides have the same resting height, otherwise align by offset)
                val isHeaderArea = { x: Int, y: Int ->
                    x in (ticketLeft + 18)..(ticketRight - 18) && y in (ticketTop + 12)..(actualPerfY - 12)
                }
                val isCouponTextArea = { x: Int, y: Int ->
                    x in (ticketLeft + 12)..(ticketRight - 12) && y in (actualPerfY + 10)..(bottomEdgeY - 8)
                }
                if (lendH.second == borrowH.second) {
                    var worst = 0
                    var worstAt = ""
                    for (y in 0 until img.height) {
                        for (x in 0 until img.width) {
                            if (isHeaderArea(x, y) || isCouponTextArea(x, y)) continue
                            val d = pixelDiff(img.getRGB(x, y), ref.getRGB(x, y))
                            if (d > worst) {
                                worst = d
                                worstAt = "($x,$y) shared=${hex(img.getRGB(x, y))} rest=${hex(ref.getRGB(x, y))}"
                            }
                        }
                    }
                    if (worst > 2) {
                        failures += "[$tag p=$p] area outside text differs from resting slip: max=$worst at $worstAt"
                    }
                } else {
                    // Check bottom outer band (bottom halo + shadow) matches resting slip shifted to bottomEdgeY
                    var worst = 0
                    var worstAt = ""
                    for (dy in 0..8) {
                        for (x in ticketLeft..ticketRight) {
                            val d = pixelDiff(img.getRGB(x, bottomEdgeY + dy), ref.getRGB(x, ticketTop + refHeight + dy))
                            if (d > worst) {
                                worst = d
                                worstAt = "($x,dy=$dy) shared=${hex(img.getRGB(x, bottomEdgeY + dy))} rest=${hex(ref.getRGB(x, ticketTop + refHeight + dy))}"
                            }
                        }
                    }
                    if (worst > 2) {
                        failures += "[$tag p=$p] bottom edge band differs from resting slip: max=$worst at $worstAt"
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `paid slips without coupons keep perforated bottom edge throughout switch`() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        TimeZone.setDefault(TimeZone.getTimeZone(KitFixture.Zone))
        val lendSlip = SlipText("Raka", null, "1.500.000", isQuiet = true)
        val borrowSlip = SlipText("Budi", null, "500.000", isQuiet = true)
        val failures = mutableListOf<String>()

        for (dark in listOf(false, true)) {
            val tag = if (dark) "dark" else "light"
            val lendPair = renderWithHeight(dark, "paid-rest-lend-$tag") { onH ->
                RestingSlip(emptyList(), paid = 0, slip = lendSlip, dark = dark, onHeight = onH)
            }
            val borrowPair = renderWithHeight(dark, "paid-rest-borrow-$tag") { onH ->
                RestingSlip(emptyList(), paid = 0, slip = borrowSlip, dark = dark, onHeight = onH)
            }
            val restLend = lendPair.first
            val restBorrow = borrowPair.first
            val framesWithH = progressValues.associateWith { p ->
                renderWithHeight(dark, "paid-shared-$tag-$p") { onH ->
                    SharedSlip(emptyList(), 0, lendSlip, emptyList(), 0, borrowSlip, p, dark, onHeight = onH)
                }
            }
            val frames = framesWithH.mapValues { it.value.first }
            saveStripIfRequested("debts-paid-$tag", restLend, restBorrow, frames)

            val ticketTop = (48 * pxPerDp).roundToInt()
            val lendBottomY = ticketTop + lendPair.second
            val borrowBottomY = ticketTop + borrowPair.second

            for (p in progressValues) {
                val img = frames.getValue(p)
                val ref = if (p >= 0.45f) restBorrow else restLend
                val expectedBottom = (lendBottomY + (borrowBottomY - lendBottomY) * p).roundToInt()
                val actualBottom = ticketTop + framesWithH.getValue(p).second
                if (abs(actualBottom - expectedBottom) > 1) {
                    failures += "[$tag p=$p] paid bottom edge at y=$actualBottom, expected=$expectedBottom"
                    continue
                }
                // Shift-align the perforated bottom band against the resting perforated slip
                val refBottom = if (p >= 0.45f) borrowBottomY else lendBottomY
                var worst = 0
                var worstAt = ""
                for (dy in -6..10) {
                    val yImg = actualBottom + dy
                    val yRef = refBottom + dy
                    if (yImg !in 0 until img.height || yRef !in 0 until ref.height) continue
                    for (x in 0 until img.width) {
                        val d = pixelDiff(img.getRGB(x, yImg), ref.getRGB(x, yRef))
                        if (d > worst) {
                            worst = d
                            worstAt = "($x,$yImg vs $yRef)"
                        }
                    }
                }
                // Allow sub-pixel AA tolerance on fractional intermediate frames (0 and 1 must be near-identical)
                val tol = if (p == 0f || p == 1f) 2 else 30
                if (worst > tol) {
                    failures += "[$tag p=$p] paid bottom edge differs from resting perforated slip: max=$worst at $worstAt"
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `mixed-height ticket keeps bottom edge halo and no perforation halo line while shrinking`() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        TimeZone.setDefault(TimeZone.getTimeZone(KitFixture.Zone))
        val lendCoupons = listOf(Coupon("28", "Des", "300rb"), Coupon("28", "Jan", "300rb"))
        val lendSlip = SlipText("Raka", "900 rb dari 1,5 jt", "600.000", isQuiet = false)
        val borrowSlip = SlipText("Budi", null, "500.000", isQuiet = true)

        val failures = mutableListOf<String>()
        val lendPair = renderWithHeight(false, "mix-rest-lend") { onH ->
            RestingSlip(lendCoupons, paid = 0, slip = lendSlip, dark = false, onHeight = onH)
        }
        val borrowPair = renderWithHeight(false, "mix-rest-borrow") { onH ->
            RestingSlip(emptyList(), paid = 0, slip = borrowSlip, dark = false, onHeight = onH)
        }
        val restLend = lendPair.first
        val restBorrow = borrowPair.first
        val framesWithH = progressValues.associateWith { p ->
            renderWithHeight(false, "mix-shared-$p") { onH ->
                SharedSlip(lendCoupons, 0, lendSlip, emptyList(), 0, borrowSlip, p, false, onHeight = onH)
            }
        }
        val frames = framesWithH.mapValues { it.value.first }
        saveStripIfRequested("debts-mixed-light", restLend, restBorrow, frames)

        val ticketLeft = (20 * pxPerDp).roundToInt()
        val ticketRight = ((pageWidthDp - 20) * pxPerDp).roundToInt()
        val midX = (ticketLeft + ticketRight) / 2
        val ticketTop = (48 * pxPerDp).roundToInt()
        val lendBottomY = ticketTop + lendPair.second
        val borrowBottomY = ticketTop + borrowPair.second
        val lendPerfY = lendBottomY - (36 * pxPerDp).roundToInt()

        for (p in listOf(0f, 0.02f, 0.5f, 0.98f, 1f)) {
            val img = frames.getValue(p)
            val bottomY = ticketTop + framesWithH.getValue(p).second
            val bg = 255
            val haloBelow = (bottomY + 1..bottomY + 2).maxOf { y -> maxChannelDiff(img.getRGB(midX, y), bg) }
            if (haloBelow < 4) {
                failures += "[mixed p=$p] bottom edge halo missing at y=${bottomY + 1} (diff=$haloBelow)"
            }
            if (p <= 0.5f) {
                // Inside coupon paper 2 px below perforation: without a dark halo line, gaps between holes stay pure white.
                val curPerfY = (lendPerfY + (borrowBottomY - lendPerfY) * p).roundToInt()
                val minGapDrop = (midX - 28..midX - 10).minOf { x -> maxChannelDiff(img.getRGB(x, curPerfY + 2), 255) }
                if (minGapDrop > 4) {
                    failures += "[mixed p=$p] dark line drawn on perforation inside coupon paper (minGapDrop=$minGapDrop)"
                }
            }
        }
        // Frame 0 and Frame 1 must match resting slips outside text
        for ((p, ref) in listOf(0f to restLend, 1f to restBorrow)) {
            val img = frames.getValue(p)
            var worst = 0
            var worstAt = ""
            for (y in 0 until img.height) {
                for (x in 0 until img.width) {
                    val inHeader = x in (ticketLeft + 18)..(ticketRight - 18) && y in (ticketTop + 12)..(lendPerfY - 12)
                    val inCoupon = x in (ticketLeft + 12)..(ticketRight - 12) && y in (lendPerfY + 10)..(lendBottomY - 8)
                    if (inHeader || inCoupon) continue
                    val d = pixelDiff(img.getRGB(x, y), ref.getRGB(x, y))
                    if (d > worst) {
                        worst = d
                        worstAt = "($x,$y) shared=${hex(img.getRGB(x, y))} rest=${hex(ref.getRGB(x, y))}"
                    }
                }
            }
            if (worst > 2) failures += "[mixed p=$p] does not equal resting slip outside text (max diff=$worst at $worstAt)"
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `mixed-height ticket across seven frames keeps top shadow steady and horizontal perforations intact`() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        TimeZone.setDefault(TimeZone.getTimeZone(KitFixture.Zone))
        val lendCoupons = listOf(Coupon("28", "Des", "300rb"), Coupon("28", "Jan", "300rb"))
        val lendSlip = SlipText("Raka", "900 rb dari 1,5 jt", "600.000", isQuiet = false)
        val borrowSlip = SlipText("Budi", null, "500.000", isQuiet = true)
        val sevenProgress = listOf(0f, 0.02f, 0.25f, 0.5f, 0.75f, 0.98f, 1f)
        val failures = mutableListOf<String>()

        for (dark in listOf(false, true)) {
            val tag = if (dark) "dark" else "light"
            val lendPair = renderWithHeight(dark, "mix7-rest-lend-$tag") { onH ->
                RestingSlip(lendCoupons, paid = 0, slip = lendSlip, dark = dark, onHeight = onH)
            }
            val borrowPair = renderWithHeight(dark, "mix7-rest-borrow-$tag") { onH ->
                RestingSlip(emptyList(), paid = 0, slip = borrowSlip, dark = dark, onHeight = onH)
            }
            val framesWithH = sevenProgress.associateWith { p ->
                renderWithHeight(dark, "mix7-shared-$tag-$p") { onH ->
                    SharedSlip(lendCoupons, 0, lendSlip, emptyList(), 0, borrowSlip, p, dark, onHeight = onH)
                }
            }
            val frames = framesWithH.mapValues { it.value.first }
            saveSevenFrameStripIfRequested("debts-mixed-7frames-$tag", lendPair.first, borrowPair.first, sevenProgress, frames)

            val ticketLeft = (20 * pxPerDp).roundToInt()
            val ticketRight = (lendPair.first.width - ticketLeft - 1).coerceAtLeast(ticketLeft)
            val ticketTop = (48 * pxPerDp).roundToInt()
            val midX = (ticketLeft + ticketRight) / 2
            val bg = if (dark) 0 else 255
            val paper = if (dark) 0x1B else 0xFF
            val lendA = lendPair.second - (36 * pxPerDp).roundToInt()
            val borrowA = borrowPair.second

            for (p in sevenProgress) {
                val img = frames.getValue(p)
                // Top shadow & outline band above ticketTop must match resting slip (no upward shadow shift)
                var topWorst = 0
                var topAt = ""
                for (y in (ticketTop - 18).coerceAtLeast(0)..ticketTop) {
                    for (x in ticketLeft..ticketRight) {
                        val d = pixelDiff(img.getRGB(x, y), borrowPair.first.getRGB(x, y))
                        if (d > topWorst) {
                            topWorst = d
                            topAt = "($x,$y) shared=${hex(img.getRGB(x, y))} rest=${hex(borrowPair.first.getRGB(x, y))}"
                        }
                    }
                }
                if (topWorst > 2) {
                    failures += "[mix7 $tag p=$p] top shadow/edge shifted (max diff=$topWorst at $topAt)"
                }

                // Horizontal perforations along curA must stay open while coupon strip is visible (0.02..0.75)
                if (p in listOf(0.02f, 0.25f, 0.5f, 0.75f)) {
                    val curPerfY = ticketTop + (lendA + (borrowA - lendA) * p).roundToInt()
                    val holeContrast = (midX - 24..midX - 8).maxOf { x ->
                        (-2..2).maxOf { dy -> maxChannelDiff(img.getRGB(x, curPerfY + dy), paper) }
                    }
                    if (holeContrast < 16) {
                        failures += "[mix7 $tag p=$p] horizontal perforation vanished at y=$curPerfY (contrast=$holeContrast)"
                    }
                }

                // Bottom edge at p=0.98 must show perforated bottom teeth, not flat white corners
                if (p == 0.98f) {
                    val bottomY = ticketTop + framesWithH.getValue(p).second
                    val teethRange = (midX - 18..midX + 18).map { x ->
                        maxChannelDiff(img.getRGB(x, bottomY - 1), bg)
                    }
                    if (teethRange.max() - teethRange.min() < 12) {
                        failures += "[mix7 $tag p=0.98] bottom perforation teeth missing (min=${teethRange.min()} max=${teethRange.max()})"
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun saveSevenFrameStripIfRequested(
        title: String,
        restLend: BufferedImage,
        restBorrow: BufferedImage,
        steps: List<Float>,
        frames: Map<Float, BufferedImage>,
    ) {
        val dirPath = System.getenv("PROOF_DIR") ?: System.getProperty("proof.dir") ?: return
        val dir = File(dirPath).apply { mkdirs() }
        val cols = listOf(restLend) + steps.map { frames.getValue(it) } + listOf(restBorrow)
        val gap = 6
        val cw = restLend.width
        val ch = restLend.height
        val out = BufferedImage(cw * cols.size + gap * (cols.size - 1), ch * 2 + gap, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        g.color = java.awt.Color(0x88, 0x88, 0x88)
        g.fillRect(0, 0, out.width, out.height)
        val bg = if (title.contains("dark")) 0 else 255
        cols.forEachIndexed { idx, img ->
            val x = idx * (cw + gap)
            g.drawImage(img, x, 0, cw, ch, null)
            g.drawImage(raiseContrast(img, bg, 6f), x, ch + gap, cw, ch, null)
        }
        g.dispose()
        ImageIO.write(out, "png", File(dir, "$title.png"))
    }

    @androidx.compose.runtime.Composable
    private fun RestingSlip(
        coupons: List<Coupon>,
        paid: Int,
        slip: SlipText,
        dark: Boolean,
        onHeight: (Int) -> Unit,
    ) {
        val bg = if (dark) Color.Black else Color.White
        Box(Modifier.fillMaxSize().background(bg).padding(horizontal = padX, vertical = padY)) {
            LoanTicket(
                coupons = coupons,
                paid = paid,
                small = true,
                ink = PaperInk.of(dark),
                text = Kit.type.paint,
                modifier = Modifier.fillMaxWidth().onGloballyPositioned { onHeight(it.size.height) },
            ) {
                SlipHead(slip, slipSizes(isNarrow = false), isStacked = false)
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun SharedSlip(
        lendCoupons: List<Coupon>,
        lendPaid: Int,
        lendSlip: SlipText,
        borrowCoupons: List<Coupon>,
        borrowPaid: Int,
        borrowSlip: SlipText,
        progress: Float,
        dark: Boolean,
        onHeight: (Int) -> Unit,
    ) {
        val bg = if (dark) Color.Black else Color.White
        Box(Modifier.fillMaxSize().background(bg).padding(horizontal = padX, vertical = padY)) {
            SharedLoanTicket(
                lendCoupons = lendCoupons,
                lendPaid = lendPaid,
                borrowCoupons = borrowCoupons,
                borrowPaid = borrowPaid,
                ink = PaperInk.of(dark),
                text = Kit.type.paint,
                progress = { progress },
                modifier = Modifier.fillMaxWidth().onGloballyPositioned { onHeight(it.size.height) },
                small = true,
                lendHeader = {
                    SlipHead(
                        lendSlip,
                        slipSizes(isNarrow = false),
                        isStacked = false,
                        Modifier.graphicsLayer { alpha = nonOverlapTextAlphas(progress).outAlpha },
                    )
                },
                borrowHeader = {
                    SlipHead(
                        borrowSlip,
                        slipSizes(isNarrow = false),
                        isStacked = false,
                        Modifier.graphicsLayer { alpha = nonOverlapTextAlphas(progress).inAlpha },
                    )
                },
            )
        }
    }

    private fun renderWithHeight(
        dark: Boolean,
        name: String,
        content: @androidx.compose.runtime.Composable ((Int) -> Unit) -> Unit,
    ): Pair<BufferedImage, Int> {
        var h = 0
        paparazzi.unsafeUpdateConfig(deviceConfig = device(dark))
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    IvyMaterial3Theme(dark = dark) {
                        CompositionLocalProvider(
                            LocalTimeConverter provides StandardTimeConverter(KitClock),
                            LocalKitNow provides { KitFixture.Now },
                        ) { content { h = it } }
                    }
                }
            }
        }
        paparazzi.snapshot(view = view, name = name)
        return capture.lastImage() to h
    }

    private fun device(dark: Boolean) = DeviceConfig.PIXEL_6_PRO.copy(
        screenWidth = (pageWidthDp * pxPerDp).roundToInt(),
        screenHeight = (pageHeightDp * pxPerDp).roundToInt(),
        xdpi = dpi,
        ydpi = dpi,
        density = Density.create(dpi),
        orientation = ScreenOrientation.PORTRAIT,
        ratio = ScreenRatio.LONG,
        size = ScreenSize.NORMAL,
        nightMode = if (dark) NightMode.NIGHT else NightMode.NOTNIGHT,
        fontScale = 1f,
        softButtons = false,
        locale = "in",
    )

    private fun saveStripIfRequested(
        title: String,
        restLend: BufferedImage,
        restBorrow: BufferedImage,
        frames: Map<Float, BufferedImage>,
    ) {
        val dirPath = System.getenv("PROOF_DIR") ?: System.getProperty("proof.dir") ?: return
        val dir = File(dirPath).apply { mkdirs() }
        val cols = listOf(restLend) + progressValues.map { frames.getValue(it) } + listOf(restBorrow)
        val scale = 2
        val gap = 6
        val cw = restLend.width * scale
        val ch = restLend.height * scale
        val out = BufferedImage(cw * cols.size + gap * (cols.size - 1), ch * 2 + gap, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        g.color = java.awt.Color(0x88, 0x88, 0x88)
        g.fillRect(0, 0, out.width, out.height)
        cols.forEachIndexed { idx, img ->
            val x = idx * (cw + gap)
            // Top row: normal enlarged 2x
            g.drawImage(img, x, 0, cw, ch, null)
            // Bottom row: contrast-raised (x4 deviation from background)
            val raised = raiseContrast(img, if (title.contains("dark")) 0 else 255, 6f)
            g.drawImage(raised, x, ch + gap, cw, ch, null)
        }
        g.dispose()
        ImageIO.write(out, "png", File(dir, "$title.png"))
        // Also save zoomed crop of center bottom + perforation at p=0.5 vs rest
        val mid = frames.getValue(0.5f)
        val cropX = (restLend.width / 2) - 40
        val cropY = (48 * pxPerDp + 64 * pxPerDp).roundToInt()
        val cropW = 80
        val cropH = 60
        val zoom = 6
        val zOut = BufferedImage(cropW * zoom * 3 + gap * 2, cropH * zoom, BufferedImage.TYPE_INT_ARGB)
        val zg = zOut.createGraphics()
        zg.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
        val bgVal = if (title.contains("dark")) 0 else 255
        listOf(restLend, mid, restBorrow).forEachIndexed { i, src ->
            val raised = raiseContrast(src.getSubimage(cropX, cropY, cropW, cropH), bgVal, 6f)
            zg.drawImage(raised, i * (cropW * zoom + gap), 0, cropW * zoom, cropH * zoom, null)
        }
        zg.dispose()
        ImageIO.write(zOut, "png", File(dir, "$title-zoom.png"))
    }

    private fun raiseContrast(src: BufferedImage, bg: Int, factor: Float): BufferedImage {
        val out = BufferedImage(src.width, src.height, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until src.height) {
            for (x in 0 until src.width) {
                val rgb = src.getRGB(x, y)
                val r = (bg + ((rgb shr 16 and 0xFF) - bg) * factor).roundToInt().coerceIn(0, 255)
                val g = (bg + ((rgb shr 8 and 0xFF) - bg) * factor).roundToInt().coerceIn(0, 255)
                val b = (bg + ((rgb and 0xFF) - bg) * factor).roundToInt().coerceIn(0, 255)
                out.setRGB(x, y, (0xFF shl 24) or (r shl 16) or (g shl 8) or b)
            }
        }
        return out
    }

    private fun pixelDiff(a: Int, b: Int): Int {
        val dr = abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF))
        val dg = abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF))
        val db = abs((a and 0xFF) - (b and 0xFF))
        return max(dr, max(dg, db))
    }

    private fun maxChannelDiff(a: Int, bg: Int): Int {
        val dr = abs(((a shr 16) and 0xFF) - bg)
        val dg = abs(((a shr 8) and 0xFF) - bg)
        val db = abs((a and 0xFF) - bg)
        return max(dr, max(dg, db))
    }

    private fun hex(c: Int): String = String.format(Locale.ROOT, "#%06X", c and 0xFFFFFF)

    private class CaptureHandler : SnapshotHandler {
        private var last: BufferedImage? = null
        fun lastImage(): BufferedImage = checkNotNull(last) { "No frame captured" }
        override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int): SnapshotHandler.FrameHandler =
            object : SnapshotHandler.FrameHandler {
                override fun handle(image: BufferedImage) {
                    val copy = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_ARGB)
                    val g = copy.createGraphics()
                    g.drawImage(image, 0, 0, null)
                    g.dispose()
                    last = copy
                }
                override fun close(): Unit = Unit
            }
        override fun close(): Unit = Unit
    }
}
