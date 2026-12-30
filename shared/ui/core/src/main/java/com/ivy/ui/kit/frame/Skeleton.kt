package com.ivy.ui.kit.frame

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.KitPill
import kotlinx.coroutines.delay

private const val Wait = 250L
private const val Appear = 300
private const val Pulse = 1800
private const val PulseLow = .5f
private val SkeletonDark = Color(0xFF242427) // kit-ok: the gray of 02, one step above sf

/** Counts the children of a [Skeleton], a day header too: every second row has longer lines. */
private class SkeletonOrder {
    private var next = 0
    fun take(count: Int): Int = next.also { next += count }
}

private val LocalSkeletonOrder = compositionLocalOf<SkeletonOrder?> { null }

/**
 * Shows [content] after 250 ms and lets it pulse, read once as "Memuat". In a snapshot at once and still.
 * [wait] false shows it at once: a tab change already moves this block.
 */
@Composable
fun Skeleton(
    modifier: Modifier = Modifier,
    wait: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val calm = Kit.calm
    val appear = remember { Animatable(if (calm || !wait) 1f else 0f) }
    var alive: Modifier = Modifier
    if (!calm) {
        LaunchedEffect(wait) {
            if (!wait) return@LaunchedEffect
            delay(Wait)
            appear.animateTo(1f, tween(Appear, easing = KitCurve.Out))
        }
        val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = 1f,
            targetValue = PulseLow,
            animationSpec = infiniteRepeatable(tween(Pulse, easing = KitCurve.Fade), RepeatMode.Reverse),
            label = "pulse",
        )
        alive = Modifier.graphicsLayer { alpha = appear.value * pulse }
    }
    val loading = stringResource(R.string.k3_common_loading)
    val order = remember { SkeletonOrder() }
    CompositionLocalProvider(LocalSkeletonOrder provides order) {
        Column(
            modifier
                .then(alive)
                .clearAndSetSemantics { contentDescription = loading },
            content = content,
        )
    }
}

@Composable
private fun skeletonColor(): Color = if (Kit.colors.isDark) SkeletonDark else Kit.colors.sf

/** One gray block, inside [Skeleton]. */
@Composable
fun SkeletonBox(width: Dp, height: Dp, modifier: Modifier = Modifier, radius: Dp = 6.dp) {
    val order = LocalSkeletonOrder.current
    remember(order) { order?.take(1) }
    Block(modifier.size(width, height), radius)
}

@Composable
private fun Block(modifier: Modifier, radius: Dp = 6.dp) {
    Box(modifier.background(skeletonColor(), RoundedCornerShape(radius)))
}

/** [hasTile] false = loan notes, prices. */
@Composable
fun SkeletonRows(count: Int, modifier: Modifier = Modifier, hasTile: Boolean = true, minHeight: Dp = 62.dp) {
    val order = LocalSkeletonOrder.current
    val first = remember(order) { order?.take(count) ?: 0 }
    Column(modifier.fillMaxWidth()) {
        repeat(count) { index ->
            // The second, fourth, ... child of the skeleton
            val isEven = (first + index) % 2 == 1
            Row(
                Modifier.fillMaxWidth().heightIn(min = minHeight),
                horizontalArrangement = Arrangement.spacedBy(KitSize.RowGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasTile) Box(Modifier.size(KitSize.Tile).background(skeletonColor(), KitRadius.Tile))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Block(Modifier.fillMaxWidth(if (isEven) .58f else .46f).height(11.dp))
                    Block(Modifier.fillMaxWidth(if (isEven) .22f else .28f).height(11.dp))
                }
                Block(Modifier.size(64.dp, 11.dp))
            }
        }
    }
}

/** A search or a filter without a result: "Nggak ketemu". A period without transactions is a plain line of the page itself. */
@Composable
fun KitEmpty(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 52.dp, bottom = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BasicText(text, style = Kit.type.row.copy(color = Kit.colors.on, textAlign = TextAlign.Center))
        if (action != null) KitPill(action, onAction)
    }
}

/** The content of a page could not load: stands in the place of its object. */
@Composable
fun KitFailed(title: String, text: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 52.dp, bottom = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BasicText(title, style = Kit.type.row.copy(color = Kit.colors.on, textAlign = TextAlign.Center))
            BasicText(text, style = Kit.type.para.copy(color = Kit.colors.on2, textAlign = TextAlign.Center))
        }
        KitPill(stringResource(R.string.k3_common_retry), onRetry)
    }
}
