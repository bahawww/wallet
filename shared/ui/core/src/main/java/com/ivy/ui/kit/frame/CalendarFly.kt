package com.ivy.ui.kit.frame

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.benda.PaperCache
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.PaperShade
import com.ivy.ui.kit.benda.SoftShadow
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
    val scaleToWidth: Boolean = false,
)

@Stable
internal class CalendarSlot(spec: CalendarPaperSpec, ink: PaperInk) {
    var spec: CalendarPaperSpec by mutableStateOf(spec)
    var ink: PaperInk by mutableStateOf(ink)
    val boundsInRoot = mutableStateOf(Rect.Zero)
    val isVisible = mutableStateOf(false)

    /** True once this slot's [renderInSharedTransitionScopeOverlay] node has been promoted in placement. */
    val inOverlay = mutableStateOf(false)
}

/** Shared state inside [NavigationRoot]'s [SharedTransitionLayout] for one unclipped flying calendar paper. */
@Stable
class CalendarFlightState {
    internal val originInRoot = mutableStateOf(Offset.Zero)
    internal val paperInOverlay = mutableStateOf(false)
    private val pageOwners = HashMap<Int, LinkedHashMap<Any, CalendarSlot>>()
    private var ownerVersion by mutableIntStateOf(0)

    private var bound = false
    private var fromIdState by mutableIntStateOf(-1)
    private var toIdState by mutableIntStateOf(-1)
    private var fromIdProvider: () -> Int = { fromIdState }
    private var toIdProvider: () -> Int = { toIdState }
    private var isActiveProvider: () -> Boolean = { false }
    private var progressProvider: () -> Float = { 0f }

    /**
     * Binds live transition readers once (before sibling pages compose) so Frame 0 never reads
     * stale ids and [CalendarFlightOverlay] does not mutate state during composition.
     */
    fun bind(
        fromId: () -> Int,
        toId: () -> Int,
        isActive: () -> Boolean,
        progress: () -> Float,
    ) {
        bound = true
        fromIdProvider = fromId
        toIdProvider = toId
        isActiveProvider = isActive
        progressProvider = progress
    }

    internal fun updateUnbound(
        fromId: Int,
        toId: Int,
        isActive: () -> Boolean,
        progress: () -> Float,
    ) {
        if (bound) return
        if (fromIdState != fromId) fromIdState = fromId
        if (toIdState != toId) toIdState = toId
        isActiveProvider = isActive
        progressProvider = progress
    }

    internal fun currentFromId(): Int = fromIdProvider()
    internal fun currentToId(): Int = toIdProvider()
    internal fun currentProgress(): Float = progressProvider()

    internal fun register(pageId: Int, owner: Any, slot: CalendarSlot) {
        val map = pageOwners.getOrPut(pageId) { LinkedHashMap() }
        // Move/add at the end so the newest mounted tab (e.g. More entering over exiting Home) wins
        map.remove(owner)
        map[owner] = slot
        ownerVersion++
    }

    internal fun leave(pageId: Int, owner: Any) {
        val map = pageOwners[pageId] ?: return
        if (map.remove(owner) != null) {
            if (map.isEmpty()) pageOwners -= pageId
            ownerVersion++
        }
    }

    private fun activeEntry(pageId: Int): Map.Entry<Any, CalendarSlot>? {
        ownerVersion // subscribe snapshot readers to registration changes
        val map = pageOwners[pageId]
        var fallback: Map.Entry<Any, CalendarSlot>? = null
        var newestVisible: Map.Entry<Any, CalendarSlot>? = null
        if (map != null) {
            for (entry in map.entries) {
                fallback = entry
                if (entry.value.isVisible.value) newestVisible = entry
            }
        }
        return newestVisible ?: fallback
    }

    /** Returns the recorded root bounds for [pageId], if currently registered. */
    fun boundsOf(pageId: Int): Rect? = activeEntry(pageId)?.value?.boundsInRoot?.value

    internal fun slotOf(pageId: Int): CalendarSlot? = activeEntry(pageId)?.value

    internal fun isReady(): Boolean {
        val fId = currentFromId()
        val tId = currentToId()
        val from = if (isActiveProvider() && fId != tId) activeEntry(fId)?.value else null
        val to = if (from != null) activeEntry(tId)?.value else null
        return from != null && to != null &&
            from.isVisible.value && to.isVisible.value &&
            from.boundsInRoot.value.let { it.width > 0f && it.height > 0f } &&
            to.boundsInRoot.value.let { it.width > 0f && it.height > 0f }
    }

    internal fun isFlyingOwner(pageId: Int, owner: Any): Boolean {
        if (!isReady()) return false
        val fId = currentFromId()
        val tId = currentToId()
        return (pageId == fId && activeEntry(fId)?.key === owner) ||
            (pageId == tId && activeEntry(tId)?.key === owner)
    }

    /**
     * True only after the paper AND both endpoint content nodes have been promoted into the
     * SharedTransitionLayout overlay during placement. Prevents Frame 0 from drawing an opaque
     * flying paper over resting contents that have not been promoted to the overlay yet.
     */
    internal fun isOverlayArmed(): Boolean {
        val ready = isReady() && paperInOverlay.value
        val from = if (ready) activeEntry(currentFromId())?.value else null
        val to = if (from != null) activeEntry(currentToId())?.value else null
        return from != null && to != null && from.inOverlay.value && to.inOverlay.value
    }

    internal fun isArmedOwner(pageId: Int, owner: Any): Boolean =
        isOverlayArmed() && isFlyingOwner(pageId, owner)

    internal fun currentRectInOverlay(): Rect? {
        val from = slotOf(currentFromId())?.boundsInRoot?.value
        val to = slotOf(currentToId())?.boundsInRoot?.value
        return if (from == null || to == null) {
            null
        } else {
            val origin = originInRoot.value
            val eased = KitCurve.Move.transform(currentProgress().coerceIn(0f, 1f))
            Rect(
                left = lerp(from.left, to.left, eased) - origin.x,
                top = lerp(from.top, to.top, eased) - origin.y,
                right = lerp(from.right, to.right, eased) - origin.x,
                bottom = lerp(from.bottom, to.bottom, eased) - origin.y,
            )
        }
    }

    internal fun currentRadiusDp(): Float {
        val from = slotOf(currentFromId())?.spec?.radius
        val to = slotOf(currentToId())?.spec?.radius
        return if (from == null || to == null) {
            22f
        } else {
            lerp(from, to, KitCurve.Move.transform(currentProgress().coerceIn(0f, 1f)))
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
private const val HeaderGuardMarginDp = 4f
private val Lift = Color(0xFF151719)
private val PeekStroke = Stroke(1f)
private val LightLiftShades = listOf(
    PaperShade(14f, 30f, -10f, Lift.copy(.14f)),
    PaperShade(1f, 2f, 0f, Lift.copy(.05f)),
)
private val DarkLiftShades = listOf(
    PaperShade(18f, 34f, -10f, Color.Black.copy(.7f)),
)
private val LightDateShades = listOf(
    PaperShade(8f, 24f, -6f, Lift.copy(.12f)),
    PaperShade(1f, 2f, 0f, Lift.copy(.04f)),
)
private val DarkDateShades = listOf(
    PaperShade(10f, 26f, -6f, Color.Black.copy(.6f)),
)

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
    val owner = remember(fly.page, flight, pageId) { Any() }
    val slot = remember(fly.page, flight, pageId, owner) {
        CalendarSlot(spec, ink).also { flight.register(pageId, owner, it) }
    }
    SideEffect {
        if (slot.spec != spec) slot.spec = spec
        if (slot.ink != ink) slot.ink = ink
    }
    DisposableEffect(fly.page, flight, pageId, owner) {
        onDispose {
            flight.leave(pageId, owner)
            fly.page.leaveCal(owner)
        }
    }
    val hero = LocalKitHero.current
    val insets = kitInsets()
    val localDensity = LocalDensity.current
    val headerBottomOffset = with(localDensity) { (insets.status + KitSize.BarSpace - HeaderGuardMarginDp.dp).toPx() }
    val rootModifier = Modifier.onGloballyPositioned { coords ->
        val tl = coords.localToRoot(Offset.Zero)
        val br = coords.localToRoot(Offset(coords.size.width.toFloat(), coords.size.height.toFloat()))
        val unclipped = Rect(
            left = minOf(tl.x, br.x),
            top = minOf(tl.y, br.y),
            right = maxOf(tl.x, br.x),
            bottom = maxOf(tl.y, br.y),
        )
        val clipped = coords.boundsInRoot()
        val safeTop = if (hero != null) hero.pageTop + headerBottomOffset else Float.NEGATIVE_INFINITY
        val visible = unclipped.width > 0f &&
            unclipped.height > 0f &&
            clipped.width >= unclipped.width - 1f &&
            clipped.height >= unclipped.height - 1f &&
            unclipped.top >= safeTop
        slot.boundsInRoot.value = unclipped
        slot.isVisible.value = visible
        fly.page.placeCal(owner, visible)
    }
    val hideChrome: () -> Boolean = remember(flight, pageId, owner) { { flight.isArmedOwner(pageId, owner) } }
    val clipPath = remember { Path() }
    val contentModifier = fly.transition.calendarContentModifier(flight, pageId, owner, slot, clipPath)
    return remember(rootModifier, contentModifier, hideChrome) {
        CalendarFlyBinding(rootModifier, contentModifier, hideChrome)
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
private fun SharedTransitionScope.calendarContentModifier(
    flight: CalendarFlightState,
    pageId: Int,
    owner: Any,
    slot: CalendarSlot,
    clipPath: Path,
): Modifier = Modifier
    .renderInSharedTransitionScopeOverlay(
        renderInOverlay = {
            val promote = flight.isFlyingOwner(pageId, owner)
            if (slot.inOverlay.value != promote) slot.inOverlay.value = promote
            promote
        },
        zIndexInOverlay = if (flight.currentToId() == pageId) CalEnterContentZIndex else CalExitContentZIndex,
    )
    .graphicsLayer {
        if (!flight.isArmedOwner(pageId, owner)) return@graphicsLayer
        val cur = flight.currentRectInOverlay() ?: return@graphicsLayer
        val my = slot.boundsInRoot.value.translate(-flight.originInRoot.value)
        val raw = flight.currentProgress().coerceIn(0f, 1f)
        val elapsedMs = raw * KitTime.Fly
        val isEntering = flight.currentToId() == pageId
        alpha = if (isEntering) {
            KitCurve.Out.transform(((elapsedMs - KitTime.MeltInDelay) / KitTime.MeltIn).coerceIn(0f, 1f))
        } else {
            1f - KitCurve.Out.transform((elapsedMs / KitTime.MeltOut).coerceIn(0f, 1f))
        }
        if (slot.spec.scaleToWidth && my.width > 0f) {
            val s = cur.width / my.width
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = s
            scaleY = s
            translationX = cur.left - my.left
            translationY = cur.top - my.top
        } else {
            translationX = cur.center.x - my.center.x
            translationY = if (slot.spec.alignTop) cur.top - my.top else cur.center.y - my.center.y
        }
    }
    .drawWithContent {
        if (!flight.isArmedOwner(pageId, owner)) {
            drawContent()
            return@drawWithContent
        }
        val cur = flight.currentRectInOverlay() ?: return@drawWithContent
        val my = slot.boundsInRoot.value.translate(-flight.originInRoot.value)
        val localLeft: Float
        val localTop: Float
        val localW: Float
        val localH: Float
        val radiusPx: Float
        if (slot.spec.scaleToWidth && my.width > 0f) {
            val s = cur.width / my.width
            localLeft = 0f
            localTop = 0f
            localW = cur.width / s
            localH = cur.height / s
            radiusPx = (flight.currentRadiusDp() * density) / s
        } else {
            val tx = cur.center.x - my.center.x
            val ty = if (slot.spec.alignTop) cur.top - my.top else cur.center.y - my.center.y
            localLeft = cur.left - (my.left + tx)
            localTop = cur.top - (my.top + ty)
            localW = cur.width
            localH = cur.height
            radiusPx = flight.currentRadiusDp() * density
        }
        clipPath.reset()
        clipPath.addRoundRect(
            RoundRect(
                left = localLeft,
                top = localTop,
                right = localLeft + localW,
                bottom = localTop + localH,
                cornerRadius = CornerRadius(radiusPx),
            )
        )
        clipPath(clipPath) { this@drawWithContent.drawContent() }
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
    state.updateUnbound(fromId, toId, isActive, progress)
    val backA = remember { Path() }
    val backB = remember { Path() }
    val ringA = remember { Path() }
    val ringB = remember { Path() }
    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { state.originInRoot.value = it.positionInRoot() }
            .renderInSharedTransitionScopeOverlay(
                renderInOverlay = {
                    val promote = state.isReady()
                    if (state.paperInOverlay.value != promote) state.paperInOverlay.value = promote
                    promote
                },
                zIndexInOverlay = CalPaperZIndex,
            )
            .drawBehind {
                if (!state.isOverlayArmed()) return@drawBehind
                val from = state.slotOf(state.currentFromId()) ?: return@drawBehind
                val to = state.slotOf(state.currentToId()) ?: return@drawBehind
                val cur = state.currentRectInOverlay() ?: return@drawBehind
                val raw = state.currentProgress().coerceIn(0f, 1f)
                val e = KitCurve.Move.transform(raw)
                val ink = to.ink
                val w = cur.width / density
                val h = cur.height / density
                val x = cur.left / density
                val y = cur.top / density
                val fromBounds = from.boundsInRoot.value
                val toBounds = to.boundsInRoot.value
                val fromW = fromBounds.width / density
                val fromH = fromBounds.height / density
                val toW = toBounds.width / density
                val toH = toBounds.height / density
                val radius = lerp(from.spec.radius, to.spec.radius, e)
                val isPinFlight = from.spec.isPins || to.spec.isPins
                val wallT = when {
                    from.spec.isPins -> e
                    to.spec.isPins -> 1f - e
                    else -> 1f
                }

                // 1. Bottom peek sheets (drawn outside bounds, unclipped)
                val stackAlpha = lerp(if (from.spec.stack) 1f else 0f, if (to.spec.stack) 1f else 0f, e)
                if (stackAlpha > 0.001f) {
                    dpSpace {
                        backA.set(rrect(x + 9f, y + h - 30f, x + w - 9f, y + h + 10f, 0f, 21f))
                        backB.set(rrect(x + 4f, y + h - 35f, x + w - 4f, y + h + 5f, 0f, 21f))
                        ringA.set(rrect(x + 8.5f, y + h - 30.5f, x + w - 8.5f, y + h + 10.5f, 0f, 21.5f))
                        ringB.set(rrect(x + 3.5f, y + h - 35.5f, x + w - 3.5f, y + h + 5.5f, 0f, 21.5f))
                        drawPath(backA, ink.paper2, alpha = stackAlpha)
                        drawPath(ringA, ink.edge, alpha = stackAlpha, style = PeekStroke)
                        drawPath(backB, ink.paper2, alpha = stackAlpha)
                        drawPath(ringB, ink.edge, alpha = stackAlpha, style = PeekStroke)
                    }
                }

                // 2. Soft lift shadow using ONLY endpoint cached shadows (zero per-frame bitmap bakes)
                drawFlightShadow(
                    ink = ink,
                    isPinFlight = isPinFlight,
                    wallT = wallT,
                    fromW = fromW,
                    fromH = fromH,
                    toW = toW,
                    toH = toH,
                    fromIsPins = from.spec.isPins,
                    x = x,
                    y = y,
                    w = w,
                    h = h,
                )

                // 3. Continuous 1 dp outline on ALL 4 sides + 100% OPAQUE paper body
                val lightRingAlpha = if (isPinFlight) lerp(.06f, .07f, wallT) else .07f
                val ringColor = if (ink.dark) Color.White.copy(.11f) else Lift.copy(lightRingAlpha)
                dpSpace {
                    ring(x, y, x + w, y + h, radius, ringColor)
                    drawRoundRect(ink.paper, Offset(x, y), Size(w, h), CornerRadius(radius))
                }

                // 4. Whole crisp rings / pins standing above the paper (unclipped, zero doubling)
                drawFlyingRings(from.spec, to.spec, x, y, w, e)
            },
    )
}

@Suppress("LongParameterList")
private fun DrawScope.drawFlightShadow(
    ink: PaperInk,
    isPinFlight: Boolean,
    wallT: Float,
    fromW: Float,
    fromH: Float,
    toW: Float,
    toH: Float,
    fromIsPins: Boolean,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
) {
    val liftShades = if (ink.dark) DarkLiftShades else LightLiftShades
    val liftTag = if (ink.dark) "liftD" else "lift"
    if (isPinFlight) {
        drawPinFlightShadow(
            ink = ink,
            liftShades = liftShades,
            liftTag = liftTag,
            wallT = wallT,
            wallW = if (fromIsPins) toW else fromW,
            wallH = if (fromIsPins) toH else fromH,
            x = x,
            y = y,
            w = w,
            h = h,
        )
        return
    }
    val bigShadow = softShadow(maxOf(fromW, toW), maxOf(fromH, toH), 22f, liftShades, liftTag)
    if (bigShadow.canDrawAt(w, h)) {
        with(bigShadow) { draw(w, h, x, y) }
    } else {
        val smallW = minOf(fromW, toW)
        val smallH = minOf(fromH, toH)
        val smallShadow = softShadow(smallW, smallH, 22f, liftShades, liftTag)
        drawScaledAroundCenter(smallShadow, smallW, smallH, x, y, w, h, alpha = 1f)
    }
}

@Suppress("LongParameterList")
private fun DrawScope.drawPinFlightShadow(
    ink: PaperInk,
    liftShades: List<PaperShade>,
    liftTag: String,
    wallT: Float,
    wallW: Float,
    wallH: Float,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
) {
    val dateShades = if (ink.dark) DarkDateShades else LightDateShades
    val dateTag = if (ink.dark) "dateTileD" else "dateTile"
    val dateShadow = softShadow(42f, 42f, 12f, dateShades, dateTag)
    val wallShadow = softShadow(wallW, wallH, 22f, liftShades, liftTag)
    val wallMinPatch = if (ink.dark) 204f else 184f
    if (wallT < 0.999f) {
        drawScaledAroundCenter(dateShadow, 42f, 42f, x, y, w, h, alpha = 1f - wallT)
    }
    if (wallT <= 0.001f) return
    if (wallShadow.canDrawAt(w, h)) {
        with(wallShadow) { draw(w, h, x, y, alpha = wallT) }
    } else {
        drawScaledAroundCenter(wallShadow, wallMinPatch, wallMinPatch, x, y, w, h, alpha = wallT)
    }
}

@Suppress("LongParameterList")
private fun DrawScope.drawScaledAroundCenter(
    shadow: SoftShadow,
    refW: Float,
    refH: Float,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    alpha: Float,
) {
    val sx = if (refW > 0f) w / refW else 1f
    val sy = if (refH > 0f) h / refH else 1f
    val drawX = x + (w - refW) * 0.5f
    val drawY = y + (h - refH) * 0.5f
    val pivot = Offset((x + w * 0.5f) * density, (y + h * 0.5f) * density)
    withTransform({ scale(sx, sy, pivot = pivot) }) {
        with(shadow) { draw(refW, refH, drawX, drawY, alpha = alpha) }
    }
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
        drawPinToRingTransition(from, to, ringImg, x, y, w, e)
        return
    }

    val growing = to.ringCount >= from.ringCount
    val small = if (growing) from else to
    val big = if (growing) to else from
    val side = lerp(from.ringSide, to.ringSide, e)
    val anchorCount = small.ringCount.coerceAtLeast(2)
    val bigCount = big.ringCount.coerceAtLeast(2)
    for (j in 0 until anchorCount) {
        val targetIdx = anchorIndex(j, anchorCount, bigCount)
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
            if (isAnchorIndex(i, anchorCount, bigCount)) continue
            val rx = ringX(i, bigCount, w, side)
            drawImage(ringImg, Offset((x + rx) * density, (y - 12f) * density), alpha = extraAlpha)
        }
    }
}

private fun DrawScope.drawPinToRingTransition(
    from: CalendarPaperSpec,
    to: CalendarPaperSpec,
    ringImg: androidx.compose.ui.graphics.ImageBitmap,
    x: Float,
    y: Float,
    w: Float,
    e: Float,
) {
    val t = if (from.isPins) e else 1f - e
    val wallSpec = if (from.isPins) to else from
    val count = wallSpec.ringCount
    if (t <= 0.001f) {
        val pinImg = PaperCache.get("pin$density") {
            bake(12f, 18f) {
                withOrigin(4f, 5f) {
                    drawRoundRect(
                        Color(0xFF2A2A2D).copy(.82f),
                        Offset(-1f, 5.5f),
                        Size(6f, 5f),
                        CornerRadius(3f, 2.5f),
                    )
                    blurred(rrect(0f, 0f, 4f, 9f, 2f), PaperShade(1f, 1f, 0f, Color.Black.copy(.25f)))
                    drawRoundRect(
                        hGrad(
                            0f,
                            4f,
                            0f to Color(0xFF77777C),
                            .46f to Color.White,
                            1f to Color(0xFF6D6D72),
                        ),
                        size = Size(4f, 9f),
                        cornerRadius = CornerRadius(2f),
                    )
                }
            }
        }
        drawImage(pinImg, Offset((x + 11f - 4f) * density, (y - 3f - 5f) * density))
        drawImage(pinImg, Offset((x + w - 15f - 4f) * density, (y - 3f - 5f) * density))
        return
    }
    if (t >= 0.999f) {
        for (i in 0 until count) {
            val rx = ringX(i, count, w, wallSpec.ringSide)
            drawImage(ringImg, Offset((x + rx) * density, (y - 12f) * density))
        }
        return
    }
    val extraAlpha = if (from.isPins) {
        KitCurve.Out.transform(((e - 0.2f) / 0.55f).coerceIn(0f, 1f))
    } else {
        1f - KitCurve.Out.transform((e / 0.5f).coerceIn(0f, 1f))
    }
    if (extraAlpha > 0.001f) {
        for (i in 1 until count - 1) {
            val rx = ringX(i, count, w, wallSpec.ringSide)
            drawImage(ringImg, Offset((x + rx) * density, (y - 12f) * density), alpha = extraAlpha)
        }
    }
    // Outer 2 anchor pins morph continuously into outer 2 wire rings with matching vertical shading
    val rw = lerp(4f, 9f, t)
    val rh = lerp(9f, 22f, t)
    val rr = lerp(2f, 4.5f, t)
    val ry = lerp(-3f, -9f, t)
    val leftX = lerp(11f, ringX(0, count, w, wallSpec.ringSide) + 4f, t)
    val rightX = lerp(w - 15f, ringX(count - 1, count, w, wallSpec.ringSide) + 4f, t)
    val holeOffset = lerp(1f, 2f, t)
    val holeTop = lerp(2.5f, 5f, t)
    val holeW = rw + 2f * holeOffset
    val holeH = lerp(5f, 11f, t)
    val holeRx = lerp(3f, 5.5f, t)
    val holeRy = lerp(2.5f, 5.5f, t)
    dpSpace {
        drawMorphedAnchorRing(x + leftX, y, ry, rw, rh, rr, holeOffset, holeTop, holeW, holeH, holeRx, holeRy, t)
        drawMorphedAnchorRing(x + rightX, y, ry, rw, rh, rr, holeOffset, holeTop, holeW, holeH, holeRx, holeRy, t)
    }
}

@Suppress("LongParameterList")
private fun DrawScope.drawMorphedAnchorRing(
    rx: Float,
    y: Float,
    ry: Float,
    rw: Float,
    rh: Float,
    rr: Float,
    holeOffset: Float,
    holeTop: Float,
    holeW: Float,
    holeH: Float,
    holeRx: Float,
    holeRy: Float,
    t: Float,
) {
    drawRoundRect(
        Color(0xFF2A2A2D).copy(.82f),
        Offset(rx - holeOffset, y + holeTop),
        Size(holeW, holeH),
        CornerRadius(holeRx, holeRy),
    )
    // Subtle drop shadow matching pin/ring bake without allocating a bitmap per frame
    drawRoundRect(
        Color.Black.copy(lerp(.12f, .16f, t)),
        Offset(rx - 0.5f, y + ry + 1f),
        Size(rw + 1f, rh + 0.5f),
        CornerRadius(rr + 0.5f),
    )
    drawRoundRect(
        hGrad(
            rx,
            rx + rw,
            0f to Color(0xFF77777C),
            .28f to Color(0xFFD9D9DD),
            .46f to Color.White,
            .66f to Color(0xFFB9B9BE),
            1f to Color(0xFF6D6D72),
        ),
        Offset(rx, y + ry),
        Size(rw, rh),
        CornerRadius(rr),
    )
    if (t > 0.01f) {
        drawRoundRect(
            vGrad(
                y + ry,
                y + ry + rh,
                0f to Color.White.copy(.55f * t),
                .3f to Color.White.copy(0f),
                .62f to Color.Black.copy(0f),
                1f to Color.Black.copy(.42f * t),
            ),
            Offset(rx, y + ry),
            Size(rw, rh),
            CornerRadius(rr),
        )
    }
}

private fun anchorIndex(j: Int, anchorCount: Int, bigCount: Int): Int =
    (j * (bigCount - 1f) / (anchorCount - 1f)).roundToInt()

private fun isAnchorIndex(i: Int, anchorCount: Int, bigCount: Int): Boolean {
    for (j in 0 until anchorCount) {
        if (anchorIndex(j, anchorCount, bigCount) == i) return true
    }
    return false
}

private fun ringX(index: Int, count: Int, widthDp: Float, sideDp: Float): Float =
    sideDp + 24f + index * (widthDp - 2f * sideDp - 65f) / (count - 1).coerceAtLeast(1)

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
