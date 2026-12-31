package com.ivy.ui.kit.frame

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.benda.PaperCache
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.PaperShade
import com.ivy.ui.kit.benda.bake
import com.ivy.ui.kit.benda.blurred
import com.ivy.ui.kit.benda.dpSpace
import com.ivy.ui.kit.benda.hGrad
import com.ivy.ui.kit.benda.ring
import com.ivy.ui.kit.benda.rrect
import com.ivy.ui.kit.benda.set
import com.ivy.ui.kit.benda.softShadow
import com.ivy.ui.kit.benda.vGrad
import com.ivy.ui.kit.benda.withOrigin
import kotlin.math.roundToInt

/** Visual geometry of a resting calendar paper that participates in the `"cal"` flight. */
@Suppress("DataClassDefaultValues")
@Immutable
data class CalendarPaperSpec(
    val radius: Float,
    val stack: Boolean,
    val ringCount: Int,
    val ringSide: Float = 0f,
    val isPins: Boolean = false,
    val alignTop: Boolean = false,
)

@Stable
internal class CalendarSlot(val spec: CalendarPaperSpec, val ink: PaperInk) {
    val boundsInRoot = mutableStateOf(Rect.Zero)
}

/** Shared state inside [NavigationRoot]'s [SharedTransitionLayout] for one unclipped flying calendar paper. */
@Stable
class CalendarFlightState {
    internal val originInRoot = mutableStateOf(Offset.Zero)
    private val slots = mutableStateMapOf<Int, CalendarSlot>()
    private val owners = HashMap<Int, Any>()

    internal var fromId: Int by mutableIntStateOf(-1)
    internal var toId: Int by mutableIntStateOf(-1)
    internal var isActive: () -> Boolean by mutableStateOf({ false })
    internal var progress: () -> Float by mutableStateOf({ 0f })

    internal fun claim(pageId: Int, owner: Any, slot: CalendarSlot): Boolean {
        val current = owners.getOrPut(pageId) { owner }
        if (current !== owner) return false
        slots[pageId] = slot
        return true
    }

    internal fun leave(pageId: Int, owner: Any) {
        if (owners[pageId] === owner) {
            owners -= pageId
            slots -= pageId
        }
    }

    /** Returns the recorded root bounds for [pageId], if currently registered. */
    fun boundsOf(pageId: Int): Rect? = slots[pageId]?.boundsInRoot?.value

    internal fun slotOf(pageId: Int): CalendarSlot? = slots[pageId]

    internal fun isReady(): Boolean {
        val from = slots[fromId]?.boundsInRoot?.value
        val to = slots[toId]?.boundsInRoot?.value
        return isActive() && fromId != toId &&
            from != null && to != null &&
            from.width > 0f && from.height > 0f &&
            to.width > 0f && to.height > 0f
    }

    internal fun isFlyingPage(pageId: Int): Boolean = isReady() && (pageId == fromId || pageId == toId)

    internal fun currentRectInOverlay(): Rect? {
        val from = slots[fromId]?.boundsInRoot?.value
        val to = slots[toId]?.boundsInRoot?.value
        return if (from == null || to == null) {
            null
        } else {
            val origin = originInRoot.value
            val eased = KitCurve.Move.transform(progress().coerceIn(0f, 1f))
            Rect(
                left = lerp(from.left, to.left, eased) - origin.x,
                top = lerp(from.top, to.top, eased) - origin.y,
                right = lerp(from.right, to.right, eased) - origin.x,
                bottom = lerp(from.bottom, to.bottom, eased) - origin.y,
            )
        }
    }

    internal fun currentRadiusDp(): Float {
        val from = slots[fromId]?.spec?.radius
        val to = slots[toId]?.spec?.radius
        return if (from == null || to == null) {
            22f
        } else {
            lerp(from, to, KitCurve.Move.transform(progress().coerceIn(0f, 1f)))
        }
    }
}

/** Returned by [rememberCalendarFly] so the resting calendar hides only its paper/rings while flying. */
@Stable
class CalendarFlyBinding internal constructor(
    val modifier: Modifier,
    val contentModifier: Modifier,
    val hideChrome: () -> Boolean,
)

private const val CalPaperZIndex = 10f
private const val CalExitContentZIndex = 11f
private const val CalEnterContentZIndex = 12f
private const val CalKey = "cal"
private val Lift = Color(0xFF151719)

/**
 * Registers a calendar (`MoreTab`, `HomeDoor`, or `BillCalendar`) for the single unclipped opaque
 * flying paper. Falls back seamlessly to [Modifier.sharedFly] when no [CalendarFlightState] is provided.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Suppress("ReturnCount")
@Composable
fun rememberCalendarFly(spec: CalendarPaperSpec, ink: PaperInk): CalendarFlyBinding {
    val fly = LocalKitFly.current
    val flight = fly?.calendar
    if (fly == null || flight == null) {
        val fallback = remember { CalendarFlyBinding(Modifier, Modifier) { false } }
        return if (fly == null) fallback else CalendarFlyBinding(Modifier.sharedFly(CalKey), Modifier) { false }
    }
    val pageId = fly.pageId
    val owner = remember(fly.page, pageId) { Any() }
    val slot = remember(pageId, spec, ink) { CalendarSlot(spec, ink) }
    val claimed = flight.claim(pageId, owner, slot) && fly.page.claim(CalKey, owner)
    DisposableEffect(fly.page, flight, pageId, owner) {
        onDispose {
            flight.leave(pageId, owner)
            fly.page.leave(CalKey, owner)
        }
    }
    if (!claimed) {
        return remember { CalendarFlyBinding(Modifier, Modifier) { false } }
    }
    val rootModifier = Modifier.onGloballyPositioned { coords ->
        val b = coords.boundsInRoot()
        slot.boundsInRoot.value = b
        fly.page.place(CalKey, b.width > 0f && b.height > 0f)
    }
    val hideChrome: () -> Boolean = remember(flight, pageId) { { flight.isFlyingPage(pageId) } }
    val clipPath = remember { Path() }
    val contentModifier = with(fly.transition) {
        Modifier
            .renderInSharedTransitionScopeOverlay(
                renderInOverlay = { flight.isFlyingPage(pageId) },
                zIndexInOverlay = if (flight.toId == pageId) CalEnterContentZIndex else CalExitContentZIndex,
            )
            .graphicsLayer {
                if (!flight.isFlyingPage(pageId)) return@graphicsLayer
                val cur = flight.currentRectInOverlay() ?: return@graphicsLayer
                val my = slot.boundsInRoot.value.translate(-flight.originInRoot.value)
                val raw = flight.progress().coerceIn(0f, 1f)
                val elapsedMs = raw * KitTime.Fly
                val isEntering = flight.toId == pageId
                val a = if (isEntering) {
                    KitCurve.Out.transform(((elapsedMs - KitTime.MeltInDelay) / KitTime.MeltIn).coerceIn(0f, 1f))
                } else {
                    1f - KitCurve.Out.transform((elapsedMs / KitTime.MeltOut).coerceIn(0f, 1f))
                }
                alpha = a
                translationX = cur.center.x - my.center.x
                translationY = if (spec.alignTop) cur.top - my.top else cur.center.y - my.center.y
            }
            .drawWithContent {
                if (!flight.isFlyingPage(pageId)) {
                    drawContent()
                    return@drawWithContent
                }
                val cur = flight.currentRectInOverlay() ?: return@drawWithContent
                val my = slot.boundsInRoot.value.translate(-flight.originInRoot.value)
                val tx = cur.center.x - my.center.x
                val ty = if (spec.alignTop) cur.top - my.top else cur.center.y - my.center.y
                val localLeft = cur.left - (my.left + tx)
                val localTop = cur.top - (my.top + ty)
                val radiusPx = flight.currentRadiusDp() * density
                clipPath.reset()
                clipPath.addRoundRect(
                    RoundRect(
                        left = localLeft,
                        top = localTop,
                        right = localLeft + cur.width,
                        bottom = localTop + cur.height,
                        cornerRadius = CornerRadius(radiusPx),
                    )
                )
                clipPath(clipPath) { this@drawWithContent.drawContent() }
            }
    }
    return remember(rootModifier, contentModifier, hideChrome) {
        CalendarFlyBinding(rootModifier, contentModifier, hideChrome)
    }
}

/**
 * Draws the single opaque flying calendar paper, shadow, bottom peek sheets, continuous 1 dp
 * outline, and unclipped wire rings/pins above both pages and below the dock.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.CalendarFlightOverlay(
    state: CalendarFlightState,
    fromId: Int,
    toId: Int,
    isActive: () -> Boolean,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    state.fromId = fromId
    state.toId = toId
    state.isActive = isActive
    state.progress = progress
    val backA = remember { Path() }
    val backB = remember { Path() }
    val ringA = remember { Path() }
    val ringB = remember { Path() }
    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { state.originInRoot.value = it.positionInRoot() }
            .renderInSharedTransitionScopeOverlay(
                renderInOverlay = { state.isReady() },
                zIndexInOverlay = CalPaperZIndex,
            )
            .drawBehind {
                if (!state.isReady()) return@drawBehind
                val from = state.slotOf(state.fromId) ?: return@drawBehind
                val to = state.slotOf(state.toId) ?: return@drawBehind
                val cur = state.currentRectInOverlay() ?: return@drawBehind
                val raw = state.progress().coerceIn(0f, 1f)
                val e = KitCurve.Move.transform(raw)
                val ink = to.ink
                val w = cur.width / density
                val h = cur.height / density
                val x = cur.left / density
                val y = cur.top / density
                val radius = lerp(from.spec.radius, to.spec.radius, e)

                // Exact resting DateTile bitmap at endpoint so frame 0 / 1 matches pixel-for-pixel
                if (from.spec.isPins && e == 0f) {
                    drawDateTileBase(ink, x, y)
                    return@drawBehind
                }
                if (to.spec.isPins && e == 1f) {
                    drawDateTileBase(ink, x, y)
                    return@drawBehind
                }

                val stackAlpha = lerp(if (from.spec.stack) 1f else 0f, if (to.spec.stack) 1f else 0f, e)
                val liftShades = if (ink.dark) {
                    listOf(PaperShade(18f, 34f, -10f, Color.Black.copy(.7f)))
                } else {
                    listOf(
                        PaperShade(14f, 30f, -10f, Lift.copy(.14f)),
                        PaperShade(1f, 2f, 0f, Lift.copy(.05f)),
                    )
                }
                val liftTag = if (ink.dark) "liftD" else "lift"
                val shadowPad = liftShades.maxOf {
                    it.blur * 1.5f + kotlin.math.abs(it.dy) + it.spread.coerceAtLeast(0f)
                } + 1f
                val shadowRefW = maxOf(w, 148f)
                val shadowRefH = maxOf(h, 130f)
                val shadow = softShadow(shadowRefW, shadowRefH, radius, liftShades, liftTag)
                val px = density

                // 1. Bottom peek sheets (drawn outside bounds, unclipped)
                dpSpace {
                    if (stackAlpha > 0.001f) {
                        val line = Stroke(1f)
                        backA.set(rrect(x + 9f, y + h - 30f, x + w - 9f, y + h + 10f, 0f, 21f))
                        backB.set(rrect(x + 4f, y + h - 35f, x + w - 4f, y + h + 5f, 0f, 21f))
                        ringA.set(rrect(x + 8.5f, y + h - 30.5f, x + w - 8.5f, y + h + 10.5f, 0f, 21.5f))
                        ringB.set(rrect(x + 3.5f, y + h - 35.5f, x + w - 3.5f, y + h + 5.5f, 0f, 21.5f))
                        drawPath(backA, ink.paper2, alpha = stackAlpha)
                        drawPath(ringA, ink.edge, alpha = stackAlpha, style = line)
                        drawPath(backB, ink.paper2, alpha = stackAlpha)
                        drawPath(ringB, ink.edge, alpha = stackAlpha, style = line)
                    }
                }

                // 2. Soft lift shadow (drawn outside bounds, unclipped)
                if (shadow.canDrawAt(w, h)) {
                    with(shadow) { draw(w, h, x, y) }
                } else {
                    val sx = (w + 2f * shadowPad) / (shadowRefW + 2f * shadowPad)
                    val sy = (h + 2f * shadowPad) / (shadowRefH + 2f * shadowPad)
                    val pivot = Offset((x - shadowPad) * px, (y - shadowPad) * px)
                    withTransform({ scale(sx, sy, pivot = pivot) }) {
                        with(shadow) { draw(shadowRefW, shadowRefH, x, y) }
                    }
                }

                // 3. Continuous 1 dp outline on ALL 4 sides + 100% OPAQUE paper body
                val ringColor = if (ink.dark) Color.White.copy(.11f) else Lift.copy(.07f)
                dpSpace {
                    ring(x, y, x + w, y + h, radius, ringColor)
                    drawRoundRect(ink.paper, Offset(x, y), Size(w, h), CornerRadius(radius))
                }

                // 4. Whole crisp rings / pins standing above the paper (unclipped, zero doubling)
                drawFlyingRings(from.spec, to.spec, x, y, w, e)
            },
    )
}

private fun DrawScope.drawDateTileBase(ink: PaperInk, xDp: Float, yDp: Float) {
    val base = PaperCache.get("tgl${ink.dark}$density") {
        bake(82f, 82f) {
            withOrigin(20f, 20f) {
                val r = rrect(0f, 0f, 42f, 42f, 12f)
                if (ink.dark) {
                    blurred(r, PaperShade(10f, 26f, -6f, Color.Black.copy(.6f)))
                    ring(0f, 0f, 42f, 42f, 12f, Color.White.copy(.11f))
                } else {
                    val c = Color(0xFF151719)
                    blurred(r, PaperShade(8f, 24f, -6f, c.copy(.12f)))
                    blurred(r, PaperShade(1f, 2f, 0f, c.copy(.04f)))
                    ring(0f, 0f, 42f, 42f, 12f, c.copy(.06f))
                }
                drawRoundRect(ink.paper, size = Size(42f, 42f), cornerRadius = CornerRadius(12f))
                for (px in floatArrayOf(11f, 27f)) {
                    drawRoundRect(
                        Color(0xFF2A2A2D).copy(.82f),
                        Offset(px - 1, 2.5f),
                        Size(6f, 5f),
                        CornerRadius(3f, 2.5f),
                    )
                    blurred(rrect(px, -3f, px + 4, 6f, 2f), PaperShade(1f, 1f, 0f, Color.Black.copy(.25f)))
                    drawRoundRect(
                        hGrad(
                            px,
                            px + 4,
                            0f to Color(0xFF77777C),
                            .46f to Color.White,
                            1f to Color(0xFF6D6D72),
                        ),
                        Offset(px, -3f),
                        Size(4f, 9f),
                        CornerRadius(2f),
                    )
                }
            }
        }
    }
    drawImage(base, Offset((xDp - 20f) * density, (yDp - 20f) * density))
}

private fun DrawScope.drawFlyingRings(
    from: CalendarPaperSpec,
    to: CalendarPaperSpec,
    x: Float,
    y: Float,
    w: Float,
    e: Float,
) {
    val ringImg = PaperCache.get("ring$density") {
        bake(17f, 32f) {
            withOrigin(4f, 3f) {
                drawRoundRect(Color(0xFF2A2A2D).copy(.82f), Offset(-2f, 14f), Size(13f, 11f), CornerRadius(5.5f))
                blurred(rrect(0f, 0f, 9f, 22f, 4.5f), PaperShade(1f, 1.5f, 0f, Color.Black.copy(.28f)))
                drawRoundRect(
                    hGrad(
                        0f,
                        9f,
                        0f to Color(0xFF77777C),
                        .28f to Color(0xFFD9D9DD),
                        .46f to Color.White,
                        .66f to Color(0xFFB9B9BE),
                        1f to Color(0xFF6D6D72),
                    ),
                    size = Size(9f, 22f),
                    cornerRadius = CornerRadius(4.5f),
                )
                drawRoundRect(
                    vGrad(
                        0f,
                        22f,
                        0f to Color.White.copy(.55f),
                        .3f to Color.White.copy(0f),
                        .62f to Color.Black.copy(0f),
                        1f to Color.Black.copy(.42f),
                    ),
                    size = Size(9f, 22f),
                    cornerRadius = CornerRadius(4.5f),
                )
            }
        }
    }

    if (from.isPins || to.isPins) {
        val t = if (from.isPins) e else 1f - e
        val wallSpec = if (from.isPins) to else from
        val count = wallSpec.ringCount
        val extraAlpha = if (from.isPins) {
            KitCurve.Out.transform(((e - 0.2f) / 0.55f).coerceIn(0f, 1f))
        } else {
            1f - KitCurve.Out.transform((e / 0.5f).coerceIn(0f, 1f))
        }
        // Inner rings fade calmly in place
        if (extraAlpha > 0.001f) {
            for (i in 1 until count - 1) {
                val rx = ringX(i, count, w, wallSpec.ringSide)
                drawImage(ringImg, Offset((x + rx) * density, (y - 12f) * density), alpha = extraAlpha)
            }
        }
        // Outer 2 anchor pins morph continuously into the outer 2 wire rings
        val rw = lerp(4f, 9f, t)
        val rh = lerp(9f, 22f, t)
        val rr = lerp(2f, 4.5f, t)
        val ry = lerp(-3f, -9f, t)
        val leftX = lerp(11f, ringX(0, count, w, wallSpec.ringSide) + 4f, t)
        val rightX = lerp(w - 15f, ringX(count - 1, count, w, wallSpec.ringSide) + 4f, t)
        dpSpace {
            for (rx in floatArrayOf(leftX, rightX)) {
                drawRoundRect(
                    Color(0xFF2A2A2D).copy(.82f),
                    Offset(x + rx - lerp(1f, 2f, t), y + lerp(2.5f, 5f, t)),
                    Size(rw + lerp(2f, 4f, t), lerp(5f, 11f, t)),
                    CornerRadius(lerp(2.5f, 5.5f, t)),
                )
                drawRoundRect(
                    hGrad(
                        x + rx,
                        x + rx + rw,
                        0f to Color(0xFF77777C),
                        .28f to Color(0xFFD9D9DD),
                        .46f to Color.White,
                        .66f to Color(0xFFB9B9BE),
                        1f to Color(0xFF6D6D72),
                    ),
                    Offset(x + rx, y + ry),
                    Size(rw, rh),
                    CornerRadius(rr),
                )
            }
        }
        return
    }

    val growing = to.ringCount >= from.ringCount
    val small = if (growing) from else to
    val big = if (growing) to else from
    val side = lerp(from.ringSide, to.ringSide, e)
    val anchorCount = small.ringCount.coerceAtLeast(2)
    val bigCount = big.ringCount.coerceAtLeast(2)
    val anchorSet = HashSet<Int>(anchorCount)
    for (j in 0 until anchorCount) {
        val targetIdx = (j * (bigCount - 1f) / (anchorCount - 1f)).roundToInt()
        anchorSet += targetIdx
        val smallX = ringX(j, anchorCount, w, side)
        val bigX = ringX(targetIdx, bigCount, w, side)
        val rx = if (growing) lerp(smallX, bigX, e) else lerp(bigX, smallX, e)
        drawImage(ringImg, Offset((x + rx) * density, (y - 12f) * density), alpha = 1f)
    }
    val extraAlpha = if (growing) {
        KitCurve.Out.transform(((e - 0.15f) / 0.55f).coerceIn(0f, 1f))
    } else {
        1f - KitCurve.Out.transform((e / 0.55f).coerceIn(0f, 1f))
    }
    if (extraAlpha > 0.001f) {
        for (i in 0 until bigCount) {
            if (i in anchorSet) continue
            val rx = ringX(i, bigCount, w, side)
            drawImage(ringImg, Offset((x + rx) * density, (y - 12f) * density), alpha = extraAlpha)
        }
    }
}

private fun ringX(index: Int, count: Int, widthDp: Float, sideDp: Float): Float =
    sideDp + 24f + index * (widthDp - 2f * sideDp - 65f) / (count - 1).coerceAtLeast(1)

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
