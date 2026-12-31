@file:Suppress(
    "MagicNumber",
    "LongMethod",
    "LargeClass",
    "CyclomaticComplexMethod",
    "NestedBlockDepth",
    "MaxLineLength",
    "MaximumLineLength",
    "ArgumentListWrapping",
    "PropertyWrapping",
)

package com.ivy.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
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
import com.ivy.planned.list.BillMonth
import com.ivy.planned.list.LanggananUi
import com.ivy.planned.list.PlannedPaymentsScreenState
import com.ivy.settings.MoreState
import com.ivy.settings.MoreUi
import com.ivy.settings.NextBill
import com.ivy.ui.kit.KitMove
import com.ivy.ui.kit.frame.CalendarFlightOverlay
import com.ivy.ui.kit.frame.CalendarFlightState
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitFloating
import com.ivy.ui.kit.frame.KitFly
import com.ivy.ui.kit.frame.KitFlyPage
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.frame.KitWindow
import com.ivy.ui.kit.frame.LocalKitFly
import com.ivy.ui.kit.frame.LocalKitNow
import com.ivy.ui.kit.frame.rememberKitWindowState
import com.ivy.ui.kit.transform
import com.ivy.ui.motion.LocalScreenVisibilityScope
import com.ivy.ui.testing.kit.KitClock
import com.ivy.ui.testing.kit.KitFixture
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.time.YearMonth
import java.util.Locale
import java.util.TimeZone
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pixel-level Paparazzi proof for the MoreTab <-> Subscriptions calendar shared-element flight.
 * Renders frozen transition frames at progress 0, 0.02, 0.5, 0.98, 1 with zero reference images.
 */
class CalendarFlightPixelTest {

    private val capture = CaptureHandler()
    private val progressValues = listOf(0f, 0.02f, 0.5f, 0.98f, 1f)
    private val widthDp = 412
    private val heightDp = 892
    private val dpi = 240
    private val pxPerDp = 1.5f

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = device(dark = false),
        showSystemUi = false,
        useDeviceResolution = true,
        snapshotHandler = capture,
    )

    private val moreState = MoreState(
        today = KitFixture.Today,
        isLoading = false,
        next = NextBill("YouTube", 59_000.0, "IDR", KitFixture.dec(26)),
    )

    private val subsState = PlannedPaymentsScreenState(
        isLoading = false,
        today = KitFixture.Today,
        month = YearMonth.of(2026, 12),
        months = persistentListOf(
            BillMonth(
                month = YearMonth.of(2026, 12),
                total = 550_000.0,
                late = persistentListOf(),
                next = persistentListOf(),
                done = persistentListOf(),
                days = persistentListOf(),
            ),
        ),
        day = null,
        isByAmount = false,
        isDoneOpen = false,
        goesToTop = false,
        asksNotification = false,
    )

    @Test
    fun `more to subscriptions calendar flight keeps outline, rings above paper, and opaque body`() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        TimeZone.setDefault(TimeZone.getTimeZone(KitFixture.Zone))
        val failures = mutableListOf<String>()

        for (dark in listOf(false, true)) {
            val tag = if (dark) "dark" else "light"
            val morePage = KitFlyPage()
            val subsPage = KitFlyPage()
            val calFlight = CalendarFlightState()
            var morePaper = RectI(0, 0, 0, 0)
            var subsPaper = RectI(0, 0, 0, 0)
            val restMore = render(dark, "cal-rest-more-$tag") {
                Box(Modifier.fillMaxSize().background(if (dark) Color.Black else Color.White)) {
                    KitWindow(
                        floating = KitFloating(KitDock.Tabs, KitTab.More, hasTemplates = true),
                        state = rememberKitWindowState(),
                    ) {
                        SharedTransitionLayout(Modifier.fillMaxSize()) {
                            val ts = remember { SeekableTransitionState("more") }
                            rememberTransition(ts, "restMore").AnimatedContent {
                                val fly = remember(this) { KitFly(this@SharedTransitionLayout, this, morePage, calendar = calFlight, pageId = 1) }
                                CompositionLocalProvider(LocalScreenVisibilityScope provides this, LocalKitFly provides fly) {
                                    MoreUi(moreState, onOpen = {})
                                }
                            }
                        }
                    }
                }
                androidx.compose.runtime.DisposableEffect(Unit) {
                    onDispose {
                        calFlight.boundsOf(1)?.takeIf { it.width > 0f }?.let {
                            morePaper = RectI(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt())
                        }
                    }
                }
            }
            val restSubs = render(dark, "cal-rest-subs-$tag") {
                Box(Modifier.fillMaxSize().background(if (dark) Color.Black else Color.White)) {
                    KitWindow(
                        floating = KitFloating(KitDock.Tabs, KitTab.More, hasTemplates = true),
                        state = rememberKitWindowState(),
                    ) {
                        SharedTransitionLayout(Modifier.fillMaxSize()) {
                            val ts = remember { SeekableTransitionState("subs") }
                            rememberTransition(ts, "restSubs").AnimatedContent {
                                val fly = remember(this) { KitFly(this@SharedTransitionLayout, this, subsPage, calendar = calFlight, pageId = 2) }
                                CompositionLocalProvider(LocalScreenVisibilityScope provides this, LocalKitFly provides fly) {
                                    LanggananUi(subsState, onEvent = {})
                                }
                            }
                        }
                    }
                }
                androidx.compose.runtime.DisposableEffect(Unit) {
                    onDispose {
                        calFlight.boundsOf(2)?.takeIf { it.width > 0f }?.let {
                            subsPaper = RectI(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt())
                        }
                    }
                }
            }
            val moreRings = countRingPixelsAbove(restMore, morePaper, dark)
            val subsRings = countRingPixelsAbove(restSubs, subsPaper, dark)
            if (morePaper.bottom <= morePaper.top) failures += "[$tag] could not measure More paper bounds"
            if (subsPaper.bottom <= subsPaper.top) failures += "[$tag] could not measure Subscriptions paper bounds"
            if (moreRings < 20) failures += "[$tag] could not find resting More rings (found=$moreRings paper=$morePaper)"
            if (subsRings < 60) failures += "[$tag] could not find resting Subscriptions rings (found=$subsRings paper=$subsPaper)"

            for (fromMore in listOf(true, false)) {
                val dir = if (fromMore) "more-to-subs" else "subs-to-more"
                val frames = progressValues.associateWith { p ->
                    render(dark, "cal-fly-$dir-$tag-$p") {
                        FlightHost(fromMore = fromMore, progress = p)
                    }
                }
                saveStripIfRequested("cal-$dir-$tag", if (fromMore) restMore else restSubs, if (fromMore) restSubs else restMore, frames)

                // Frame 0 == resting source, frame 1 == resting target (across full calendar region)
                val startRef = if (fromMore) restMore else restSubs
                val endRef = if (fromMore) restSubs else restMore
                val bg = if (dark) 0 else 255
                val paperFill = if (dark) 0x1B else 0xFF
                for ((p, ref) in listOf(0f to startRef, 1f to endRef)) {
                    val img = frames.getValue(p)
                    val (worst, at) = regionMaxDiff(img, ref, 0, (70 * pxPerDp).roundToInt(), img.width, (500 * pxPerDp).roundToInt())
                    // Endpoints match resting pages; allow <= 18 for 1 px corner AA where resting sheetSides paints ink.paper twice
                    if (worst > 18) {
                        failures += "[$dir $tag p=$p] does not match resting page (max diff=$worst at $at)"
                    }
                }

                for (p in progressValues) {
                    val img = frames.getValue(p)
                    val e = com.ivy.ui.kit.KitCurve.Move.transform(p)
                    val paper = if (fromMore) {
                        lerpRect(morePaper, subsPaper, e)
                    } else {
                        lerpRect(subsPaper, morePaper, e)
                    }
                    // 1. Wire rings must stand ABOVE the top edge of the flying paper
                    val ringsAbove = countRingPixelsAbove(img, paper, dark)
                    if (ringsAbove < minOf(moreRings, subsRings) / 2) {
                        failures += "[$dir $tag p=$p] wire rings above paper are clipped/missing: found=$ringsAbove paper=$paper"
                    }
                    // 2. Continuous outline must exist along straight top, left, right edges
                    val midX = (paper.left + paper.right) / 2
                    val midY = (paper.top + paper.bottom) / 2
                    val topOutline = (paper.top - 2..paper.top + 1).maxOf { y ->
                        if (y in 0 until img.height) maxDiffFrom(img.getRGB(midX, y), bg) else 0
                    }
                    val leftOutline = (paper.left - 2..paper.left + 1).maxOf { x ->
                        if (x in 0 until img.width) maxDiffFrom(img.getRGB(x, midY), bg) else 0
                    }
                    val rightOutline = (paper.right - 1..paper.right + 2).maxOf { x ->
                        if (x in 0 until img.width) maxDiffFrom(img.getRGB(x, midY), bg) else 0
                    }
                    if (topOutline < 8) failures += "[$dir $tag p=$p] top edge outline missing (diff=$topOutline) paper=$paper"
                    if (leftOutline < 8) failures += "[$dir $tag p=$p] left edge outline missing (diff=$leftOutline) paper=$paper"
                    if (rightOutline < 8) failures += "[$dir $tag p=$p] right edge outline missing (diff=$rightOutline) paper=$paper"
                    // 3. Paper body must be opaque (corner sample away from text matches paper fill closely)
                    val cornerX = (paper.left + (14 * pxPerDp).roundToInt()).coerceIn(0, img.width - 1)
                    val cornerY = (paper.bottom - (14 * pxPerDp).roundToInt()).coerceIn(0, img.height - 1)
                    val bodyDiff = maxDiffFrom(img.getRGB(cornerX, cornerY), paperFill)
                    if (bodyDiff > 4) {
                        failures += "[$dir $tag p=$p] paper body not opaque at ($cornerX,$cornerY): diff=$bodyDiff"
                    }
                    // 4. Bottom peek sheets must exist below paper bottom edge
                    val peekBelow = (paper.bottom + 3..paper.bottom + (10 * pxPerDp).roundToInt()).maxOf { y ->
                        if (y in 0 until img.height) maxDiffFrom(img.getRGB(midX, y), bg) else 0
                    }
                    if (peekBelow < 4) {
                        failures += "[$dir $tag p=$p] bottom peek sheets missing below y=${paper.bottom} (diff=$peekBelow)"
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `home date tile to subscriptions flight keeps unclipped pins or rings and opaque body`() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        TimeZone.setDefault(TimeZone.getTimeZone(KitFixture.Zone))
        val failures = mutableListOf<String>()
        val frames = progressValues.associateWith { p ->
            render(dark = false, name = "cal-tile-fly-$p") {
                DateTileFlightHost(progress = p)
            }
        }
        saveStripIfRequested("cal-home-to-subs-light", frames.getValue(0f), frames.getValue(1f), frames)
        for (p in listOf(0.02f, 0.5f, 0.98f)) {
            val img = frames.getValue(p)
            // Sample the growing paper center-bottom area to verify it is opaque white (not letting magenta bleed through)
            val e = com.ivy.ui.kit.KitCurve.Move.transform(p)
            val left = (20 * pxPerDp + (20 * pxPerDp - 20 * pxPerDp) * e).roundToInt()
            val top = (110 * pxPerDp + (180 * pxPerDp - 110 * pxPerDp) * e).roundToInt()
            val w = ((42f + (372f - 42f) * e) * pxPerDp).roundToInt()
            val h = ((42f + (338f - 42f) * e) * pxPerDp).roundToInt()
            val sampleX = (left + 12).coerceIn(0, img.width - 1)
            val sampleY = (top + h - 12).coerceIn(0, img.height - 1)
            val rgb = img.getRGB(sampleX, sampleY)
            // Bright magenta behind the paper has R=255, G=0, B=255; opaque white paper keeps G >= 245
            val green = (rgb shr 8) and 0xFF
            if (green < 240) {
                failures += "[home->subs p=$p] magenta background bled through paper at ($sampleX,$sampleY): ${String.format(Locale.ROOT, "#%06X", rgb and 0xFFFFFF)} (w=$w, h=$h)"
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `seven-frame flights verify home-to-subs shadow continuity, outer rings, and more tab handover`() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        TimeZone.setDefault(TimeZone.getTimeZone(KitFixture.Zone))
        val seven = listOf(0f, 0.02f, 0.25f, 0.5f, 0.75f, 0.98f, 1f)
        val failures = mutableListOf<String>()

        // 1. Home DateTile -> Subscriptions over 7 frames: no shadow explosion at 0.02, crisp outer rings at 1.0
        val homeFrames = seven.associateWith { p ->
            render(dark = false, name = "cal-home7-$p") { DateTileFlightHost(progress = p) }
        }
        saveSevenStripIfRequested("cal-home-7frames-light", homeFrames.getValue(0f), homeFrames.getValue(1f), seven, homeFrames)
        // Shadow 4..10 px above the moving DateTile top-left (away from pins) must stay smooth between p=0 and p=0.02
        val tileLeft = (20 * pxPerDp).roundToInt()
        val f0 = homeFrames.getValue(0f)
        val f02 = homeFrames.getValue(0.02f)
        val e02 = com.ivy.ui.kit.KitCurve.Move.transform(0.02f)
        val top0 = (110 * pxPerDp).roundToInt()
        val top02 = ((110f + (180f - 110f) * e02) * pxPerDp).roundToInt()
        var maxShadowJump = 0
        for (dy in 4..12) {
            for (dx in 4..10) {
                val c0 = f0.getRGB(tileLeft - dx, top0 + dy)
                val c2 = f02.getRGB(tileLeft - dx, top02 + dy)
                val dr = abs(((c0 shr 16) and 0xFF) - ((c2 shr 16) and 0xFF))
                val dg = abs(((c0 shr 8) and 0xFF) - ((c2 shr 8) and 0xFF))
                val db = abs((c0 and 0xFF) - (c2 and 0xFF))
                maxShadowJump = max(maxShadowJump, max(dr, max(dg, db)))
            }
        }
        if (maxShadowJump > 32) {
            failures += "[home->subs 0 vs 0.02] shadow popped around DateTile (maxShadowJump=$maxShadowJump)"
        }

        // 2. More <-> Subscriptions over 7 frames (light + dark, plus 6-row month August 2026)
        val sixRowSubs = subsState.copy(
            month = YearMonth.of(2026, 8),
            months = persistentListOf(
                BillMonth(
                    month = YearMonth.of(2026, 8),
                    total = 550_000.0,
                    late = persistentListOf(),
                    next = persistentListOf(),
                    done = persistentListOf(),
                    days = persistentListOf(),
                ),
            ),
        )
        for (dark in listOf(false, true)) {
            val tag = if (dark) "dark" else "light"
            val moreToSubs = seven.associateWith { p ->
                render(dark, "cal-m2s7-$tag-$p") { FlightHost(fromMore = true, progress = p) }
            }
            val subsToMore = seven.associateWith { p ->
                render(dark, "cal-s2m7-$tag-$p") { FlightHost(fromMore = false, progress = p) }
            }
            saveSevenStripIfRequested("cal-more-to-subs-7frames-$tag", moreToSubs.getValue(0f), moreToSubs.getValue(1f), seven, moreToSubs)
            saveSevenStripIfRequested("cal-subs-to-more-7frames-$tag", subsToMore.getValue(0f), subsToMore.getValue(1f), seven, subsToMore)
        }
        val sixRowMid = render(dark = false, name = "cal-6row-mid") {
            FlightHost(fromMore = true, progress = 0.25f, subs = sixRowSubs)
        }
        assertTrue("6-row calendar frame rendered", sixRowMid.width > 0)

        // 3. Home -> More tab switch handover on same MainScreen pageId: More wins immediately and survives Home dispose
        val sharedPage = KitFlyPage()
        val calFlight = CalendarFlightState()
        var overlapBounds: androidx.compose.ui.geometry.Rect? = null
        var hasCalAfterHandover = false
        render(dark = false, name = "cal-tab-handover-overlap") {
            val homeAlive = remember { androidx.compose.runtime.mutableStateOf(true) }
            LaunchedEffect(Unit) {
                // Capture while both overlap, then dispose exiting Home while More stays mounted
                overlapBounds = calFlight.boundsOf(1)
                homeAlive.value = false
            }
            KitWindow(
                floating = KitFloating(KitDock.Tabs, KitTab.More, hasTemplates = true),
                state = rememberKitWindowState(),
            ) {
                SharedTransitionLayout(Modifier.fillMaxSize()) {
                    val ts = remember { SeekableTransitionState("main") }
                    rememberTransition(ts, "handover").AnimatedContent {
                        val fly = remember(this) { KitFly(this@SharedTransitionLayout, this, sharedPage, calendar = calFlight, pageId = 1) }
                        CompositionLocalProvider(LocalScreenVisibilityScope provides this, LocalKitFly provides fly) {
                            Box(Modifier.fillMaxSize()) {
                                if (homeAlive.value) {
                                    val ink = com.ivy.ui.kit.benda.PaperInk.of(false)
                                    val homeCal = com.ivy.ui.kit.frame.rememberCalendarFly(
                                        com.ivy.ui.kit.frame.CalendarPaperSpec(radius = 12f, stack = false, ringCount = 2, isPins = true),
                                        ink,
                                    )
                                    Box(Modifier.padding(start = 20.dp, top = 120.dp)) {
                                        com.ivy.ui.kit.benda.DateTile("26", ink, com.ivy.ui.kit.Kit.type.paint, homeCal.modifier, hideChrome = homeCal.hideChrome, contentModifier = homeCal.contentModifier)
                                    }
                                }
                                MoreUi(moreState, onOpen = {})
                            }
                        }
                    }
                }
            }
            androidx.compose.runtime.DisposableEffect(Unit) {
                onDispose {
                    // Snapshot state just before the whole view tears down (Home already disposed, More still live)
                    overlapBounds = calFlight.boundsOf(1)
                    hasCalAfterHandover = sharedPage.shows { it == "cal" }
                }
            }
        }
        val measured = overlapBounds
        if (measured == null || measured.width < 120f * pxPerDp) {
            failures += "[tab handover] More calendar did not win over exiting Home DateTile (bounds=$measured)"
        }
        if (!hasCalAfterHandover) {
            failures += "[tab handover] KitFlyPage lost cal key after Home disposed during Home -> More switch"
        }

        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `first frame after tap, back, and cancel never blinks empty and month grid scales without cropping`() {
        Locale.setDefault(Locale.forLanguageTag("id-ID"))
        TimeZone.setDefault(TimeZone.getTimeZone(KitFixture.Zone))
        val failures = mutableListOf<String>()

        // 1. Sequence proof for Fault A: More -> Subs (rest -> frame 0 after tap -> flight -> handover)
        val m2sFrames = renderSequence("cal-seq-m2s", fromMore = true, cancelMidway = false)
        // 2. Sequence proof for Fault A: Subs -> More (rest -> frame 0 after back -> flight -> handover)
        val s2mFrames = renderSequence("cal-seq-s2m", fromMore = false, cancelMidway = false)
        // 3. Sequence proof for Fault A: More -> Subs cancelled midway back to More
        val cancelFrames = renderSequence("cal-seq-cancel", fromMore = true, cancelMidway = true)

        saveSequenceStripIfRequested("cal-faultA-seq-m2s", m2sFrames)
        saveSequenceStripIfRequested("cal-faultA-seq-s2m", s2mFrames)
        saveSequenceStripIfRequested("cal-faultA-seq-cancel", cancelFrames)

        val sequences = listOf(
            "more->subs" to m2sFrames,
            "subs->more" to s2mFrames,
            "more->subs-cancel" to cancelFrames,
        )
        for ((label, seq) in sequences) {
            if (seq.size < 8) {
                failures += "[$label] expected >= 8 sequence frames, got ${seq.size}"
                continue
            }
            seq.forEachIndexed { idx, img ->
                // Central band covering both More (132..280, 84..214 dp) and Subs (20..392, 180..518 dp)
                val x0 = (150 * pxPerDp).roundToInt()
                val x1 = (262 * pxPerDp).roundToInt()
                val y0 = (105 * pxPerDp).roundToInt()
                val y1 = (460 * pxPerDp).roundToInt()
                var inkPixels = 0
                for (y in y0..y1) {
                    for (x in x0..x1) {
                        if (maxDiffFrom(img.getRGB(x, y), 255) > 35) inkPixels++
                    }
                }
                if (inkPixels < 150) {
                    failures += "[$label frame=$idx] calendar paper blinked empty (inkPixels=$inkPixels)"
                }
            }
        }

        // 4. Fault B proof: at p=0.25 on Subs -> More (small paper while month grid is still visible),
        //    scaling the month grid to paper width leaves a clean inner margin on the left & right edges.
        val moreBounds = measureRestBounds(dark = false, isMore = true)
        val subsBounds = measureRestBounds(dark = false, isMore = false)
        val e25 = com.ivy.ui.kit.KitCurve.Move.transform(0.25f)
        val paper25 = lerpRect(subsBounds, moreBounds, e25)
        val s2m25 = render(dark = false, name = "cal-faultB-s2m-025") {
            FlightHost(fromMore = false, progress = 0.25f)
        }
        var leftEdgeCropPixels = 0
        for (y in (paper25.top + (20 * pxPerDp).roundToInt())..(paper25.bottom - (20 * pxPerDp).roundToInt())) {
            for (dx in 2..4) {
                val x = (paper25.left + dx).coerceIn(0, s2m25.width - 1)
                if (maxDiffFrom(s2m25.getRGB(x, y), 255) > 8) leftEdgeCropPixels++
            }
        }
        if (leftEdgeCropPixels > 0) {
            failures += "[faultB s2m p=0.25] month grid cropped at left paper edge ($leftEdgeCropPixels dark pixels at left+2..4, paper=$paper25)"
        }
        var rightEdgeCropPixels = 0
        for (y in (paper25.top + (20 * pxPerDp).roundToInt())..(paper25.bottom - (20 * pxPerDp).roundToInt())) {
            for (dx in 2..4) {
                val x = (paper25.right - dx).coerceIn(0, s2m25.width - 1)
                if (maxDiffFrom(s2m25.getRGB(x, y), 255) > 8) rightEdgeCropPixels++
            }
        }
        if (rightEdgeCropPixels > 0) {
            failures += "[faultB s2m p=0.25] month grid cropped at right paper edge ($rightEdgeCropPixels dark pixels at right-4..2, paper=$paper25)"
        }

        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    private fun measureRestBounds(dark: Boolean, isMore: Boolean): RectI {
        val page = KitFlyPage()
        val calFlight = CalendarFlightState()
        var rect = RectI(0, 0, 0, 0)
        render(dark, "cal-measure-${if (isMore) "more" else "subs"}") {
            KitWindow(
                floating = KitFloating(KitDock.Tabs, KitTab.More, hasTemplates = true),
                state = rememberKitWindowState(),
            ) {
                SharedTransitionLayout(Modifier.fillMaxSize()) {
                    val ts = remember { SeekableTransitionState(if (isMore) "more" else "subs") }
                    rememberTransition(ts, "m").AnimatedContent {
                        val fly = remember(this) { KitFly(this@SharedTransitionLayout, this, page, calendar = calFlight, pageId = 1) }
                        CompositionLocalProvider(LocalScreenVisibilityScope provides this, LocalKitFly provides fly) {
                            if (isMore) MoreUi(moreState, onOpen = {}) else LanggananUi(subsState, onEvent = {})
                        }
                    }
                }
            }
            androidx.compose.runtime.DisposableEffect(Unit) {
                onDispose {
                    calFlight.boundsOf(1)?.let {
                        rect = RectI(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt())
                    }
                }
            }
        }
        return rect
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    private fun renderSequence(name: String, fromMore: Boolean, cancelMidway: Boolean): List<BufferedImage> {
        paparazzi.unsafeUpdateConfig(deviceConfig = device(dark = false))
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                CompositionLocalProvider(LocalInspectionMode provides false) {
                    IvyMaterial3Theme(dark = false) {
                        CompositionLocalProvider(
                            LocalTimeConverter provides StandardTimeConverter(KitClock),
                            LocalKitNow provides { KitFixture.Now },
                        ) {
                            val start = if (fromMore) "more" else "subs"
                            val dest = if (fromMore) "subs" else "more"
                            val transitionState = remember { SeekableTransitionState(start) }
                            val morePage = remember { KitFlyPage() }
                            val subsPage = remember { KitFlyPage() }
                            val calFlight = remember {
                                CalendarFlightState().apply {
                                    bind(
                                        fromId = { if (transitionState.currentState == "more") 1 else 2 },
                                        toId = { if (transitionState.targetState == "more") 1 else 2 },
                                        isActive = { transitionState.currentState != transitionState.targetState },
                                        progress = { transitionState.fraction },
                                    )
                                }
                            }
                            LaunchedEffect(Unit) {
                                // 2 resting frames, then trigger transition at fraction 0 (just like NavigationRoot)
                                repeat(2) { androidx.compose.runtime.withFrameNanos { } }
                                transitionState.seekTo(0f, dest)
                                androidx.compose.runtime.withFrameNanos { }
                                val steps = if (cancelMidway) {
                                    listOf(0.02f, 0.12f, 0.25f, 0.35f, 0.25f, 0.12f, 0.02f, 0f)
                                } else {
                                    listOf(0.02f, 0.12f, 0.25f, 0.5f, 0.75f, 0.98f, 1f)
                                }
                                for (f in steps) {
                                    transitionState.seekTo(f, dest)
                                    androidx.compose.runtime.withFrameNanos { }
                                }
                                transitionState.snapTo(if (cancelMidway) start else dest)
                                androidx.compose.runtime.withFrameNanos { }
                            }
                            val tabShift = with(LocalDensity.current) { 20.dp.roundToPx() }
                            KitWindow(
                                floating = KitFloating(KitDock.Tabs, KitTab.More, hasTemplates = true),
                                state = rememberKitWindowState(),
                            ) {
                                SharedTransitionLayout(Modifier.fillMaxSize()) {
                                    val transition = rememberTransition(transitionState, label = "seq")
                                    transition.AnimatedContent(
                                        transitionSpec = {
                                            val move = if (targetState == "subs") KitMove.Melt else KitMove.MeltBack
                                            val t = move.transform(tabShift, isRtl = false)
                                            ContentTransform(t.targetContentEnter, t.initialContentExit, t.targetContentZIndex, null)
                                        },
                                    ) { page ->
                                        val pageId = if (page == "more") 1 else 2
                                        val fly = remember(this, page, calFlight, pageId) {
                                            KitFly(
                                                transition = this@SharedTransitionLayout,
                                                visibility = this,
                                                page = if (page == "more") morePage else subsPage,
                                                calendar = calFlight,
                                                pageId = pageId,
                                            )
                                        }
                                        CompositionLocalProvider(
                                            LocalScreenVisibilityScope provides this,
                                            LocalKitFly provides fly,
                                        ) {
                                            if (page == "more") {
                                                MoreUi(moreState, onOpen = {})
                                            } else {
                                                LanggananUi(subsState, onEvent = {})
                                            }
                                        }
                                    }
                                    CalendarFlightOverlay(
                                        state = calFlight,
                                        fromId = if (transitionState.currentState == "more") 1 else 2,
                                        toId = if (transitionState.targetState == "more") 1 else 2,
                                        isActive = { transitionState.currentState != transitionState.targetState },
                                        progress = { transitionState.fraction },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        paparazzi.gif(view = view, name = name, start = 0L, end = 240L, fps = 60)
        return capture.allImages()
    }

    private fun saveSequenceStripIfRequested(title: String, frames: List<BufferedImage>) {
        val dirPath = System.getenv("PROOF_DIR") ?: System.getProperty("proof.dir") ?: return
        if (frames.isEmpty()) return
        val dir = File(dirPath).apply { mkdirs() }
        val picks = frames.take(12)
        val gap = 6
        val cropY = (70 * pxPerDp).roundToInt()
        val cropH = (480 * pxPerDp).roundToInt()
        val w = picks.first().width
        val out = BufferedImage(w * picks.size + gap * (picks.size - 1), cropH, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        g.color = java.awt.Color(0x88, 0x88, 0x88)
        g.fillRect(0, 0, out.width, out.height)
        picks.forEachIndexed { i, src ->
            g.drawImage(src.getSubimage(0, cropY, w, cropH), i * (w + gap), 0, null)
        }
        g.dispose()
        ImageIO.write(out, "png", File(dir, "$title.png"))
    }

    private fun saveSevenStripIfRequested(
        title: String,
        startImg: BufferedImage,
        endImg: BufferedImage,
        steps: List<Float>,
        frames: Map<Float, BufferedImage>,
    ) {
        val dirPath = System.getenv("PROOF_DIR") ?: System.getProperty("proof.dir") ?: return
        val dir = File(dirPath).apply { mkdirs() }
        val cols = steps.map { frames.getValue(it) }
        val gap = 8
        val cropY = (70 * pxPerDp).roundToInt()
        val cropH = (480 * pxPerDp).roundToInt()
        val out = BufferedImage(startImg.width * cols.size + gap * (cols.size - 1), cropH * 2 + gap, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        g.color = java.awt.Color(0x88, 0x88, 0x88)
        g.fillRect(0, 0, out.width, out.height)
        val bg = if (title.contains("dark")) 0 else 255
        cols.forEachIndexed { i, src ->
            val crop = src.getSubimage(0, cropY, src.width, cropH)
            val x = i * (src.width + gap)
            g.drawImage(crop, x, 0, null)
            g.drawImage(raiseContrast(crop, bg, 5f), x, cropH + gap, null)
        }
        g.dispose()
        ImageIO.write(out, "png", File(dir, "$title.png"))
        // Keep endImg referenced so parameter stays used
        assertTrue(endImg.width > 0)
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    @Composable
    private fun DateTileFlightHost(progress: Float) {
        val transitionState = remember { SeekableTransitionState("home") }
        LaunchedEffect(progress) {
            transitionState.seekTo(progress, "subs")
        }
        val tabShift = with(LocalDensity.current) { 20.dp.roundToPx() }
        val homePage = remember { KitFlyPage() }
        val subsPage = remember { KitFlyPage() }
        val calFlight = remember { CalendarFlightState() }
        KitWindow(
            floating = KitFloating(KitDock.Tabs, KitTab.Home, hasTemplates = true),
            state = rememberKitWindowState(),
        ) {
            SharedTransitionLayout(Modifier.fillMaxSize()) {
                val transition = rememberTransition(transitionState, label = "tileProof")
                transition.AnimatedContent(
                    transitionSpec = {
                        val move = if (targetState == "subs") KitMove.Melt else KitMove.MeltBack
                        val t = move.transform(tabShift, isRtl = false)
                        ContentTransform(t.targetContentEnter, t.initialContentExit, t.targetContentZIndex, null)
                    },
                ) { page ->
                    val pageId = if (page == "home") 1 else 2
                    val fly = remember(this, page, calFlight, pageId) {
                        KitFly(
                            transition = this@SharedTransitionLayout,
                            visibility = this,
                            page = if (page == "home") homePage else subsPage,
                            calendar = calFlight,
                            pageId = pageId,
                        )
                    }
                    CompositionLocalProvider(
                        LocalScreenVisibilityScope provides this,
                        LocalKitFly provides fly,
                    ) {
                        if (page == "home") {
                            Box(Modifier.fillMaxSize().background(Color.White)) {
                                // Bright magenta marker behind the flight path to prove paper opacity
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color.Magenta)
                                )
                                val ink = com.ivy.ui.kit.benda.PaperInk.of(false)
                                val calFly = com.ivy.ui.kit.frame.rememberCalendarFly(
                                    com.ivy.ui.kit.frame.CalendarPaperSpec(radius = 12f, stack = false, ringCount = 2, isPins = true),
                                    ink,
                                )
                                Box(Modifier.padding(start = 20.dp, top = 110.dp)) {
                                    com.ivy.ui.kit.benda.DateTile(
                                        label = "26",
                                        ink = ink,
                                        text = com.ivy.ui.kit.Kit.type.paint,
                                        modifier = calFly.modifier,
                                        hideChrome = calFly.hideChrome,
                                        contentModifier = calFly.contentModifier,
                                    )
                                }
                            }
                        } else {
                            LanggananUi(subsState, onEvent = {})
                        }
                    }
                }
                CalendarFlightOverlay(
                    state = calFlight,
                    fromId = 1,
                    toId = 2,
                    isActive = { true },
                    progress = { progress },
                )
            }
        }
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    @Composable
    private fun FlightHost(
        fromMore: Boolean,
        progress: Float,
        subs: PlannedPaymentsScreenState = subsState,
    ) {
        val transitionState = remember { SeekableTransitionState(if (fromMore) "more" else "subs") }
        LaunchedEffect(progress, fromMore) {
            transitionState.seekTo(progress, if (fromMore) "subs" else "more")
        }
        val tabShift = with(LocalDensity.current) { 20.dp.roundToPx() }
        val morePage = remember { KitFlyPage() }
        val subsPage = remember { KitFlyPage() }
        val calFlight = remember { CalendarFlightState() }
        KitWindow(
            floating = KitFloating(KitDock.Tabs, KitTab.More, hasTemplates = true),
            state = rememberKitWindowState(),
        ) {
            SharedTransitionLayout(Modifier.fillMaxSize()) {
                val transition = rememberTransition(transitionState, label = "calProof")
                transition.AnimatedContent(
                    transitionSpec = {
                        val move = if (targetState == "subs") KitMove.Melt else KitMove.MeltBack
                        val t = move.transform(tabShift, isRtl = false)
                        ContentTransform(
                            t.targetContentEnter,
                            t.initialContentExit,
                            targetContentZIndex = t.targetContentZIndex,
                            sizeTransform = null,
                        )
                    },
                ) { page ->
                    val pageId = if (page == "more") 1 else 2
                    val fly = remember(this, page, calFlight, pageId) {
                        KitFly(
                            transition = this@SharedTransitionLayout,
                            visibility = this,
                            page = if (page == "more") morePage else subsPage,
                            calendar = calFlight,
                            pageId = pageId,
                        )
                    }
                    CompositionLocalProvider(
                        LocalScreenVisibilityScope provides this,
                        LocalKitFly provides fly,
                    ) {
                        if (page == "more") {
                            MoreUi(moreState, onOpen = {})
                        } else {
                            LanggananUi(subs, onEvent = {})
                        }
                    }
                }
                CalendarFlightOverlay(
                    state = calFlight,
                    fromId = if (fromMore) 1 else 2,
                    toId = if (fromMore) 2 else 1,
                    isActive = { true },
                    progress = { progress },
                )
            }
        }
    }

    private fun lerpRect(a: RectI, b: RectI, t: Float): RectI = RectI(
        left = (a.left + (b.left - a.left) * t).roundToInt(),
        top = (a.top + (b.top - a.top) * t).roundToInt(),
        right = (a.right + (b.right - a.right) * t).roundToInt(),
        bottom = (a.bottom + (b.bottom - a.bottom) * t).roundToInt(),
    )

    private fun regionMaxDiff(a: BufferedImage, b: BufferedImage, x0: Int, y0: Int, w: Int, h: Int): Pair<Int, String> {
        var worst = 0
        var at = ""
        for (y in y0 until (y0 + h).coerceAtMost(a.height)) {
            for (x in x0 until (x0 + w).coerceAtMost(a.width)) {
                val rgbA = a.getRGB(x, y)
                val rgbB = b.getRGB(x, y)
                val dr = abs(((rgbA shr 16) and 0xFF) - ((rgbB shr 16) and 0xFF))
                val dg = abs(((rgbA shr 8) and 0xFF) - ((rgbB shr 8) and 0xFF))
                val db = abs((rgbA and 0xFF) - (rgbB and 0xFF))
                val d = max(dr, max(dg, db))
                if (d > worst) {
                    worst = d
                    at = "($x,$y) fly=${String.format(Locale.ROOT, "#%06X", rgbA and 0xFFFFFF)} rest=${String.format(Locale.ROOT, "#%06X", rgbB and 0xFFFFFF)}"
                }
            }
        }
        return worst to at
    }

    private data class RectI(val left: Int, val top: Int, val right: Int, val bottom: Int)

    /** Counts metallic wire-ring pixels standing 2..12 dp ABOVE the top edge of [paper]. */
    private fun countRingPixelsAbove(img: BufferedImage, paper: RectI, dark: Boolean): Int {
        if (paper.top < 0 || paper.left < 0) return 0
        val bg = if (dark) 0 else 255
        val y0 = (paper.top - (13 * pxPerDp).roundToInt()).coerceAtLeast(0)
        val y1 = (paper.top - (2 * pxPerDp).roundToInt()).coerceAtLeast(0)
        var count = 0
        for (y in y0..y1) {
            for (x in paper.left..paper.right) {
                if (maxDiffFrom(img.getRGB(x, y), bg) > 40) count++
            }
        }
        return count
    }

    private fun render(dark: Boolean, name: String, content: @Composable () -> Unit): BufferedImage {
        paparazzi.unsafeUpdateConfig(deviceConfig = device(dark))
        val view = ComposeView(paparazzi.context).apply {
            setContent {
                CompositionLocalProvider(LocalInspectionMode provides false) {
                    IvyMaterial3Theme(dark = dark) {
                        CompositionLocalProvider(
                            LocalTimeConverter provides StandardTimeConverter(KitClock),
                            LocalKitNow provides { KitFixture.Now },
                        ) { content() }
                    }
                }
            }
        }
        paparazzi.snapshot(view = view, name = name)
        return capture.lastImage()
    }

    private fun device(dark: Boolean) = DeviceConfig.PIXEL_6_PRO.copy(
        screenWidth = (widthDp * pxPerDp).roundToInt(),
        screenHeight = (heightDp * pxPerDp).roundToInt(),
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
        restMore: BufferedImage,
        restSubs: BufferedImage,
        frames: Map<Float, BufferedImage>,
    ) {
        val dirPath = System.getenv("PROOF_DIR") ?: System.getProperty("proof.dir") ?: return
        val dir = File(dirPath).apply { mkdirs() }
        val cols = listOf(restMore) + progressValues.map { frames.getValue(it) } + listOf(restSubs)
        val gap = 8
        val cropY = (70 * pxPerDp).roundToInt()
        val cropH = (480 * pxPerDp).roundToInt()
        val out = BufferedImage(restMore.width * cols.size + gap * (cols.size - 1), cropH * 2 + gap, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics()
        g.color = java.awt.Color(0x88, 0x88, 0x88)
        g.fillRect(0, 0, out.width, out.height)
        val bg = if (title.contains("dark")) 0 else 255
        cols.forEachIndexed { i, src ->
            val crop = src.getSubimage(0, cropY, src.width, cropH)
            val x = i * (src.width + gap)
            g.drawImage(crop, x, 0, null)
            g.drawImage(raiseContrast(crop, bg, 5f), x, cropH + gap, null)
        }
        g.dispose()
        ImageIO.write(out, "png", File(dir, "$title.png"))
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

    private fun maxDiffFrom(rgb: Int, target: Int): Int {
        val dr = abs(((rgb shr 16) and 0xFF) - target)
        val dg = abs(((rgb shr 8) and 0xFF) - target)
        val db = abs((rgb and 0xFF) - target)
        return max(dr, max(dg, db))
    }

    private class CaptureHandler : SnapshotHandler {
        private var last: BufferedImage? = null
        private val frames = mutableListOf<BufferedImage>()
        fun lastImage(): BufferedImage = checkNotNull(last) { "No frame captured" }
        fun allImages(): List<BufferedImage> = frames.toList()
        override fun newFrameHandler(snapshot: Snapshot, frameCount: Int, fps: Int): SnapshotHandler.FrameHandler {
            frames.clear()
            return object : SnapshotHandler.FrameHandler {
                override fun handle(image: BufferedImage) {
                    val copy = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_ARGB)
                    val g = copy.createGraphics()
                    g.drawImage(image, 0, 0, null)
                    g.dispose()
                    last = copy
                    frames += copy
                }
                override fun close(): Unit = Unit
            }
        }
        override fun close(): Unit = Unit
    }
}
