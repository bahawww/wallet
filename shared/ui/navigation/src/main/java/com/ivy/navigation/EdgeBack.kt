package com.ivy.navigation

import androidx.activity.BackEventCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitShadow
import com.ivy.ui.kit.css
import com.ivy.ui.kit.edgeBackPage
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitTween
import kotlinx.coroutines.Job

/** The back gesture of Android 14 while it shows the screen below ("EdgeBack" in 02-kerangka). */
@Stable
internal class EdgeBack {
    /** The screen under the finger, null = no gesture. */
    var page: ScreenEntry? by mutableStateOf(null)
        private set

    /** The screen revealed behind [page] during the gesture. */
    var below: ScreenEntry? = null
        private set
    var progress by mutableFloatStateOf(0f)
    private var side by mutableIntStateOf(1)
    private var startY = 0f
    private var dragY by mutableFloatStateOf(0f)
    private var returning: Job? = null
    val leaving = Animatable(0f)

    /** True once the finger let go to commit; [page] is fading out over [below]. */
    var isLeaving by mutableStateOf(false)
        private set

    /** The screen below is in place already: the step back that follows has no transition of its own. */
    var isDone = false
        private set

    val isOn: Boolean get() = page != null

    fun setReturn(job: Job) {
        returning?.cancel()
        returning = job
    }

    fun cancelReturn() {
        returning?.cancel()
        returning = null
    }

    suspend fun start(screen: ScreenEntry, event: BackEventCompat, below: ScreenEntry? = null) {
        cancelReturn()
        leaving.snapTo(0f)
        side = if (event.swipeEdge == BackEventCompat.EDGE_LEFT) 1 else -1
        startY = event.touchY
        dragY = 0f
        progress = 0f
        isLeaving = false
        isDone = false
        this.below = below
        page = screen
    }

    fun move(event: BackEventCompat) {
        progress = event.progress
        dragY = event.touchY - startY
    }

    /** Marks the gesture committed so the exiting page stops taking input while fading out. */
    fun commit() {
        if (page != null) isLeaving = true
    }

    /** The finger let go to go back. */
    suspend fun leave() {
        val started = page ?: return
        isLeaving = true
        leaving.animateTo(1f, kitTween(CommitMillis))
        if (page === started) isDone = true
    }

    /** The finger let go to stay. */
    suspend fun cancel() {
        val from = progress
        isLeaving = false
        isDone = false
        leaving.snapTo(0f)
        Animatable(from).animateTo(0f, kitTween(CancelMillis)) { progress = value }
    }

    fun end() {
        cancelReturn()
        page = null
        below = null
        progress = 0f
        dragY = 0f
        isLeaving = false
        isDone = false
    }

    fun movingPage(): Modifier = Modifier.edgeBackPage(
        progress = { progress },
        side = { side },
        dragY = { dragY },
        leaving = { leaving.value },
    )

    /** The same movement as [movingPage] without its clip, for the shadow around the page. */
    @Suppress("MagicNumber")
    fun movingShadow(): Modifier = Modifier.graphicsLayer {
        val p = progress.coerceIn(0f, 1f)
        val out = leaving.value.coerceIn(0f, 1f)
        if (p == 0f && out == 0f) {
            alpha = 0f
            return@graphicsLayer
        }
        val g = 1f - (1f - p) * (1f - p)
        val limit = 60.dp.toPx()
        val x = side * (size.width * 0.05f - 8.dp.toPx()) * g
        val y = dragY.coerceIn(-limit, limit) * 0.14f * g
        val scale = 1f - 0.1f * g
        translationX = x + (side * size.width * 0.14f - x) * out
        translationY = y * (1f - out)
        scaleX = scale + (0.86f - scale) * out
        scaleY = scaleX
        alpha = 1f - out
    }

    private companion object {
        const val CommitMillis = 260
        const val CancelMillis = 280
    }
}

// The shades of the edge back gesture are its own, 02 "Kembali"
private val PageShadow = KitShadow(listOf(css(18, 60, -12, Color.Black, .34f))) // kit-ok: page under the finger
private val PageShape = RoundedCornerShape(36.dp)
private val Behind = Color(0x120A0A0C) // kit-ok: shade behind it, light
private val BehindDark = Color(0x5C0A0A0C) // kit-ok: shade behind it, dark

/** The page under the finger: smaller, with its shadow and outline. */
@Composable
internal fun BoxScope.EdgePage(edge: EdgeBack, content: @Composable () -> Unit) {
    val line = Kit.colors.edge
    Spacer(
        Modifier
            .matchParentSize()
            .then(edge.movingShadow())
            .kitDrops(PageShadow, PageShape)
    )
    Box(
        edge.movingPage()
            .drawWithContent {
                drawContent()
                if (edge.progress > 0f || edge.leaving.value > 0f) {
                    drawRoundRect(line, cornerRadius = CornerRadius(36.dp.toPx()), style = Stroke(1.dp.toPx()))
                }
            }
    ) { content() }
}

/** Darkens the screen that the gesture goes to. */
@Composable
internal fun BoxScope.EdgeShade(edge: EdgeBack) {
    val color = if (Kit.colors.isDark) BehindDark else Behind
    Spacer(
        Modifier
            .matchParentSize()
            .graphicsLayer { alpha = 1f - edge.leaving.value }
            .background(color)
    )
}
