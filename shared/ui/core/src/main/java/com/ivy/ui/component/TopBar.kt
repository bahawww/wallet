package com.ivy.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.design.system.growsLess
import com.ivy.ui.R
import com.ivy.ui.motion.Backdrop
import com.ivy.ui.motion.progressiveBlur

/** Below the status bar. */
val TopBarHeight: Dp = 60.dp

/** The bar gets its background when the content is scrolled further than this. */
val BarScrimFrom: Dp = 24.dp

/** Content starts this far below the bar on every screen. */
val TopBarGap: Dp = 8.dp

/** How far the content of a screen is scrolled. Works for every scrollable inside the screen. */
@Stable
class ScrolledDistance internal constructor(start: Float = 0f) : NestedScrollConnection {
    var pixels by mutableFloatStateOf(start)
        private set

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset {
        // What is left of a scroll to the top means that the content is there
        pixels = if (available.y > 0f) 0f else (pixels - consumed.y).coerceAtLeast(0f)
        return Offset.Zero
    }
}

/** Kept like the place of a list, or the bar would be clear above a list that is back where it was. */
@Composable
fun rememberScrolledDistance(): ScrolledDistance = rememberSaveable(
    saver = Saver(save = { it.pixels }, restore = { ScrolledDistance(it) })
) { ScrolledDistance() }

/** True as soon as the content is scrolled further than [distance]. */
@Composable
fun ScrolledDistance.isPast(distance: Dp = BarScrimFrom): () -> Boolean {
    val from = with(LocalDensity.current) { distance.toPx() }
    val scrolled = remember(this, from) { derivedStateOf { pixels > from } }
    return { scrolled.value }
}

/** True as soon as the list is scrolled further than [distance]. */
@Composable
fun LazyListState.isScrolledPast(distance: Dp = BarScrimFrom): () -> Boolean {
    val pixels = with(LocalDensity.current) { distance.toPx() }
    val scrolled = remember(this, pixels) {
        derivedStateOf { firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > pixels }
    }
    return { scrolled.value }
}

/** The same for a screen with a plain scroll. */
@Composable
fun ScrollState.isScrolledPast(distance: Dp = BarScrimFrom): () -> Boolean {
    val pixels = with(LocalDensity.current) { distance.toPx() }
    val scrolled = remember(this, pixels) { derivedStateOf { value > pixels } }
    return { scrolled.value }
}

/**
 * The bar of every screen. It has no background until content [isScrolled] under it, and then the
 * content gets blurred towards the status bar. [color] is the page behind the bar.
 */
@Composable
fun TopBar(
    backdrop: Backdrop,
    isScrolled: () -> Boolean,
    modifier: Modifier = Modifier,
    color: () -> Color = pageColor(),
    content: @Composable RowScope.() -> Unit,
) {
    val alpha = animateFloatAsState(
        targetValue = if (isScrolled()) 1f else 0f,
        animationSpec = tween(BarFadeMillis),
        label = "Top bar"
    )
    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            Modifier
                .matchParentSize()
                // Reaches below the bar, where the blur fades out
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                .topBarScrimHeight()
                .graphicsLayer { this.alpha = alpha.value }
                .progressiveBlur(
                    backdrop = backdrop,
                    background = MaterialTheme.colorScheme.surface,
                    tint = color,
                    visible = { alpha.value > 0f }
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(TopBarHeight)
                .padding(start = 8.dp, end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
private fun pageColor(): () -> Color {
    val surface = MaterialTheme.colorScheme.surface
    return { surface }
}

@Composable
private fun Modifier.topBarScrimHeight(): Modifier {
    val statusBar = WindowInsets.statusBars
    return layout { measurable, constraints ->
        val height = statusBar.getTop(this) + (TopBarHeight + ScrimBelowBar).roundToPx()
        val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        layout(placeable.width, height) { placeable.place(0, 0) }
    }
}

/** Takes the free space of the bar. Use `tabTitle` on a tab and `screenTitle` on other screens. */
@Composable
fun RowScope.TopBarTitle(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier
            .weight(1f)
            .semantics { heading() },
        text = text,
        style = style.growsLess(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun BarIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(modifier = modifier.size(48.dp), onClick = onClick, enabled = enabled) {
        Icon(painter = painterResource(icon), contentDescription = contentDescription)
    }
}

@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    BarIconButton(
        modifier = modifier,
        icon = R.drawable.ic_chevron_left,
        contentDescription = stringResource(R.string.back),
        onClick = onClick
    )
}

/** Fades the end of the content into the page behind what floats at the bottom. */
@Composable
fun BoxScope.BottomFade(modifier: Modifier = Modifier) {
    val surface = MaterialTheme.colorScheme.surface
    Spacer(
        modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .requiredHeight(BottomFadeHeight)
            .background(
                Brush.verticalGradient(listOf(surface.copy(alpha = 0f), surface.copy(alpha = 0.9f)))
            )
    )
}

private val ScrimBelowBar = 52.dp
private val BottomFadeHeight = 110.dp
private const val BarFadeMillis = 220
