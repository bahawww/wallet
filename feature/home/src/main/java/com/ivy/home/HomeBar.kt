package com.ivy.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ivy.design.system.action
import com.ivy.design.system.chip
import com.ivy.design.system.growsLess
import com.ivy.design.system.hero
import com.ivy.design.system.onHero
import com.ivy.design.system.onHeroScheme
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.ui.R
import com.ivy.ui.component.TopBar
import com.ivy.ui.motion.Backdrop
import com.ivy.ui.motion.movement

/**
 * The bar of Home. It is white on the panel and gets the colors of the page as soon as the panel is
 * scrolled away under it.
 */
@Composable
internal fun HomeBar(
    panel: PanelScroll,
    isScrolled: () -> Boolean,
    backdrop: Backdrop,
    period: String,
    total: String,
    isBalanceHidden: Boolean,
    onPeriodClick: () -> Unit,
    onNextMonth: () -> Unit,
    onPreviousMonth: () -> Unit,
    onHideBalance: (Boolean) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val whiteness = panel.animatedShare(tween(ColorMillis)) { isBehindBar }
    val totalShare = panel.animatedShare(movement(TotalMillis)) { isNumberGone }
    val content = { lerp(colors.onSurface, colors.onHero, whiteness()) }
    TopBar(
        modifier = modifier,
        backdrop = backdrop,
        isScrolled = isScrolled,
        color = { lerp(colors.surface, colors.hero, panel.shareBehindBar()) }
    ) {
        MonthChip(
            text = period,
            color = content,
            whiteness = whiteness,
            onClick = onPeriodClick,
            onNextMonth = onNextMonth,
            onPreviousMonth = onPreviousMonth
        )
        BarTotal(text = total, shown = totalShare, color = content)
        IconToggleButton(
            modifier = Modifier.size(48.dp),
            checked = isBalanceHidden,
            onCheckedChange = onHideBalance
        ) {
            BarIcon(
                icon = if (isBalanceHidden) R.drawable.ic_eye_off else R.drawable.ic_eye,
                contentDescription = stringResource(R.string.hide_balance),
                color = content
            )
        }
        IconButton(modifier = Modifier.size(48.dp), onClick = onSearch) {
            BarIcon(
                icon = R.drawable.ic_search_line,
                contentDescription = stringResource(R.string.search_transactions),
                color = content
            )
        }
    }
}

/**
 * Home can open at the place where it was left. Then the bar has its look from the first frame, which
 * is drawn after the panel is measured but composed before that.
 */
@Composable
private fun PanelScroll.animatedShare(
    animation: AnimationSpec<Float>,
    isFull: PanelScroll.() -> Boolean,
): () -> Float {
    val target = { if (isFull()) 1f else 0f }
    if (!isMeasured) return target
    val share = animateFloatAsState(targetValue = target(), animationSpec = animation, label = "Look of the bar")
    return { share.value }
}

/** A `ChoiceChip` whose colors change without a new composition. A swipe on it changes the month. */
@Composable
private fun MonthChip(
    text: String,
    color: () -> Color,
    whiteness: () -> Float,
    onClick: () -> Unit,
    onNextMonth: () -> Unit,
    onPreviousMonth: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val onPage = colors.chip
    val onPanel = remember(colors) { colors.onHeroScheme().chip }
    Row(
        modifier = Modifier
            .padding(start = 12.dp)
            .minimumInteractiveComponentSize()
            .widthIn(max = MaxChipWidth)
            .clip(CircleShape)
            .drawBehind { drawRect(lerp(onPage, onPanel, whiteness())) }
            .horizontalSwipeListener(
                sensitivity = MonthSwipe,
                state = rememberSwipeListenerState(),
                onSwipeLeft = onNextMonth,
                onSwipeRight = onPreviousMonth
            )
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(start = 16.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            modifier = Modifier.weight(1f, fill = false),
            text = text,
            style = MaterialTheme.typography.action,
            color = { color() },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            modifier = Modifier.size(18.dp),
            painter = painterResource(R.drawable.ic_chevron_down),
            tint = { color() },
            contentDescription = null
        )
    }
}

/** Takes the place of the big number. It has its place from the start, so nothing in the bar moves. */
@Composable
private fun RowScope.BarTotal(text: String, shown: () -> Float, color: () -> Color) {
    val style = MaterialTheme.typography.action
        .copy(fontSize = 17.sp, letterSpacing = (-0.02).em)
        .growsLess()
        .tabularNumbers()
    Box(
        modifier = Modifier
            .weight(1f)
            .graphicsLayer {
                alpha = shown()
                translationY = (1f - shown()) * TotalRise.toPx()
            },
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = text,
            style = style,
            color = { color() },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp)
        )
    }
}

@Composable
private fun BarIcon(@DrawableRes icon: Int, contentDescription: String, color: () -> Color) {
    Icon(
        painter = painterResource(icon),
        tint = { color() },
        contentDescription = contentDescription
    )
}

private val MaxChipWidth = 200.dp
private val TotalRise = 8.dp
private const val MonthSwipe = 75
private const val ColorMillis = 200
private const val TotalMillis = 250
