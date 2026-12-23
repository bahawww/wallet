package com.ivy.main

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.ivy.legacy.data.model.MainTab
import com.ivy.ui.R
import com.ivy.ui.motion.Backdrop
import com.ivy.ui.motion.backdropBlur
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val PillPadding = 6.dp
private val TabWidth = 48.dp
private val IconSize = 24.dp
private val IconLabelGap = 6.dp
private val LabelPadding = 12.dp

// With 0.8 the text has a contrast of more than 5:1 even over pure black and white content
private const val GlassTintAlpha = 0.8f
private const val GlassBorderAlpha = 0.4f

// How far the indicator is on a tab when the label starts to show
private const val LabelCoverage = 0.75f

private enum class DockTab(
    val tab: MainTab,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val filledIcon: Int
) {
    Home(MainTab.HOME, R.string.home, R.drawable.ic_home, R.drawable.ic_home_filled),
    Accounts(MainTab.ACCOUNTS, R.string.accounts, R.drawable.ic_accounts, R.drawable.ic_accounts_filled),
    More(MainTab.MORE, R.string.more, R.drawable.ic_more, R.drawable.ic_more_filled),
}

/**
 * The glass pill with the tabs. The selected tab is as wide as the longest label needs, so the pill
 * keeps its width and the add button beside it does not move.
 */
@Composable
fun DockTabs(
    selected: MainTab,
    backdrop: Backdrop,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val indicator = rememberTabIndicator(DockTab.entries.indexOfFirst { it.tab == selected })
    Layout(
        modifier = modifier
            .dockShadow(CircleShape, colors.scrim)
            .backdropBlur(
                backdrop = backdrop,
                shape = CircleShape,
                background = colors.surface,
                tint = colors.surfaceContainerHigh.copy(alpha = GlassTintAlpha)
            )
            .border(1.dp, colors.outlineVariant.copy(alpha = GlassBorderAlpha), CircleShape)
            .selectableGroup(),
        contents = listOf(
            { Box(Modifier.background(colors.primaryContainer, CircleShape)) },
            { DockTab.entries.forEach { TabTarget(it, it.tab == selected, onSelect) } },
            {
                DockTab.entries.forEach { TabIcon(it, indicator) }
                DockTab.entries.forEach { TabLabel(it, it.tab == selected, indicator) }
            },
        )
    ) { (indicatorBox, targets, tabContent), constraints ->
        val (icons, labels) = tabContent.chunked(targets.size)
        val padding = PillPadding.roundToPx()
        val tabWidth = TabWidth.roundToPx()
        val height = DockHeight.roundToPx()
        val iconSize = IconSize.roundToPx()
        val labelStart = iconSize + IconLabelGap.roundToPx()
        val selectedExtras = labelStart + 2 * LabelPadding.roundToPx()

        val room = constraints.maxWidth - 2 * padding - (targets.size - 1) * tabWidth
        val labelConstraints = Constraints(maxWidth = (room - selectedExtras).coerceAtLeast(0))
        val labelPlaceables = labels.map { it.measure(labelConstraints) }
        val iconPlaceables = icons.map { it.measure(Constraints.fixed(iconSize, iconSize)) }
        val selectedWidth = selectedExtras + labelPlaceables.maxOf { it.width }

        val tabWidths = targets.indices.map {
            lerp(tabWidth, selectedWidth, indicator.coverage(it))
        }
        val targetPlaceables = targets.mapIndexed { index, target ->
            val edge = if (index == 0 || index == targets.lastIndex) padding else 0
            target.measure(Constraints.fixed(tabWidths[index] + edge, height))
        }
        val stretch = ((indicator.end - indicator.start) * tabWidth).roundToInt().coerceAtLeast(0)
        val indicatorPlaceable = indicatorBox.single().measure(
            Constraints.fixed(selectedWidth + stretch, height - 2 * padding)
        )

        val width = 2 * padding + (targets.size - 1) * tabWidth + selectedWidth
        layout(width, height) {
            indicatorPlaceable.placeRelative(
                x = padding + (indicator.start * tabWidth).roundToInt(),
                y = padding
            )
            var tabStart = padding
            targetPlaceables.forEachIndexed { index, target ->
                target.placeRelative(x = if (index == 0) 0 else tabStart, y = 0)

                val label = labelPlaceables[index]
                val iconX = tabStart + lerp(
                    (tabWidth - iconSize) / 2,
                    (selectedWidth - labelStart - label.width) / 2,
                    indicator.coverage(index)
                )
                iconPlaceables[index].placeRelative(x = iconX, y = (height - iconSize) / 2)
                label.placeRelative(x = iconX + labelStart, y = (height - label.height) / 2)
                tabStart += tabWidths[index]
            }
        }
    }
}

@Composable
private fun TabTarget(tab: DockTab, selected: Boolean, onSelect: (MainTab) -> Unit) {
    val name = stringResource(tab.label)
    val interactions = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .testTag(name.lowercase())
            .selectable(
                selected = selected,
                interactionSource = interactions,
                indication = null,
                role = Role.Tab,
                onClick = { onSelect(tab.tab) }
            )
            .semantics { contentDescription = name }
    ) {
        // The whole height can be touched, the ripple has the shape of the indicator
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (tab.ordinal == 0) PillPadding else 0.dp,
                    top = PillPadding,
                    end = if (tab.ordinal == DockTab.entries.lastIndex) PillPadding else 0.dp,
                    bottom = PillPadding
                )
                .clip(CircleShape)
                .indication(interactions, ripple(color = MaterialTheme.colorScheme.onPrimaryContainer))
        )
    }
}

/** Fills up from the bottom while the indicator comes over the tab, and empties when it leaves. */
@Composable
private fun TabIcon(tab: DockTab, indicator: TabIndicator) {
    val color = MaterialTheme.colorScheme.onSurface
    val selectedColor = MaterialTheme.colorScheme.onPrimaryContainer
    val tint = { lerp(color, selectedColor, indicator.coverage(tab.ordinal)) }
    Box {
        Icon(
            modifier = Modifier
                .size(IconSize)
                .drawWithContent {
                    val fillTop = size.height * (1 - indicator.coverage(tab.ordinal))
                    clipRect(bottom = fillTop) { this@drawWithContent.drawContent() }
                },
            painter = painterResource(tab.icon),
            tint = tint,
            contentDescription = null
        )
        Icon(
            modifier = Modifier
                .size(IconSize)
                .drawWithContent {
                    val fillTop = size.height * (1 - indicator.coverage(tab.ordinal))
                    clipRect(top = fillTop) { this@drawWithContent.drawContent() }
                },
            painter = painterResource(tab.filledIcon),
            tint = tint,
            contentDescription = null
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TabLabel(tab: DockTab, selected: Boolean, indicator: TabIndicator) {
    val style = MaterialTheme.typography.labelLarge
    val alpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "tab label"
    )
    Text(
        modifier = Modifier
            // The target of the tab already says the name
            .clearAndSetSemantics {}
            .graphicsLayer {
                // Not visible before the indicator is behind all of it
                val room = (indicator.coverage(tab.ordinal) - LabelCoverage) / (1 - LabelCoverage)
                this.alpha = minOf(alpha, room).coerceIn(0f, 1f)
            },
        text = stringResource(tab.label),
        style = style,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(
            minFontSize = 8.sp,
            maxFontSize = style.fontSize,
            stepSize = 0.5.sp
        )
    )
}

/** Edges of the indicator, counted in tabs. The front edge is faster, so it stretches on the way. */
@Stable
private class TabIndicator(selected: Int) {
    val startEdge = Animatable(selected.toFloat())
    val endEdge = Animatable(selected.toFloat())
    val start get() = startEdge.value
    val end get() = endEdge.value

    /** 1 when the indicator is on the tab, 0 when it does not touch it. */
    fun coverage(tab: Int): Float {
        val center = ((start + end) / 2).coerceIn(0f, DockTab.entries.lastIndex.toFloat())
        return (1f - abs(center - tab)).coerceAtLeast(0f)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rememberTabIndicator(selected: Int): TabIndicator {
    val indicator = remember { TabIndicator(selected) }
    val front = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val back = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(selected) {
        val target = selected.toFloat()
        val forward = target > indicator.start
        launch { indicator.startEdge.animateTo(target, if (forward) back else front) }
        launch { indicator.endEdge.animateTo(target, if (forward) front else back) }
    }
    return indicator
}
