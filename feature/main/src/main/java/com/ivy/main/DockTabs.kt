package com.ivy.main

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import com.ivy.design.system.action
import com.ivy.design.system.active
import com.ivy.design.system.dock
import com.ivy.design.system.dockEdge
import com.ivy.design.system.onActive
import com.ivy.legacy.data.model.MainTab
import com.ivy.ui.R
import com.ivy.ui.component.floatingShadow
import com.ivy.ui.motion.Backdrop
import com.ivy.ui.motion.backdropBlur
import com.ivy.ui.motion.movement
import kotlin.math.abs
import kotlin.math.roundToInt

internal val DockHeight = 64.dp
private val PillPadding = 6.dp
private val TabWidth = 58.dp
private val MinTabWidth = 48.dp
private val IconSize = 24.dp
private val IconLabelGap = 9.dp
private val LabelPadding = 19.dp
private val MinLabelPadding = 12.dp

private enum class DockTab(
    val tab: MainTab,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val filledIcon: Int
) {
    Home(MainTab.HOME, R.string.home, R.drawable.ic_home, R.drawable.ic_home_filled),
    Analysis(MainTab.ANALYSIS, R.string.analysis, R.drawable.ic_analysis, R.drawable.ic_analysis_filled),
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
    val pill = rememberTabPill(DockTab.entries.indexOfFirst { it.tab == selected })
    Layout(
        modifier = modifier
            .floatingShadow(CircleShape)
            .backdropBlur(
                backdrop = backdrop,
                shape = CircleShape,
                background = colors.surface,
                tint = colors.dock
            )
            .border(1.dp, colors.dockEdge, CircleShape)
            .selectableGroup(),
        contents = listOf(
            { Box(Modifier.background(colors.active, CircleShape)) },
            { DockTab.entries.forEach { TabTarget(it, it.tab == selected, onSelect) } },
            {
                DockTab.entries.forEach { TabIcon(it, it.tab == selected) }
                DockTab.entries.forEach { TabLabel(it, it.tab == selected) }
            },
        )
    ) { (pillBox, targets, tabContent), constraints ->
        val (icons, labels) = tabContent.chunked(targets.size)
        val padding = PillPadding.roundToPx()
        val height = DockHeight.roundToPx()
        val iconSize = IconSize.roundToPx()
        val labelStart = iconSize + IconLabelGap.roundToPx()

        // On a small screen or with large text, first the tabs get narrower and then the label smaller
        val others = targets.size - 1
        val room = constraints.maxWidth - 2 * padding
        val labelRoom = room - others * MinTabWidth.roundToPx() - labelStart - 2 * MinLabelPadding.roundToPx()
        val labelConstraints = Constraints(maxWidth = labelRoom.coerceAtLeast(0))
        val labelPlaceables = labels.map { it.measure(labelConstraints) }
        val labelWidth = labelPlaceables.maxOf { it.width }
        val iconPlaceables = icons.map { it.measure(Constraints.fixed(iconSize, iconSize)) }
        val selectedWidth = (labelStart + labelWidth + 2 * LabelPadding.roundToPx())
            .coerceAtMost(room - others * MinTabWidth.roundToPx())
            // A window can be too narrow for all of it
            .coerceAtLeast(0)
        val tabWidth = TabWidth.roundToPx().coerceIn(0, ((room - selectedWidth) / others).coerceAtLeast(0))

        val tabWidths = targets.indices.map {
            lerp(tabWidth, selectedWidth, pill.coverage(it))
        }
        val targetPlaceables = targets.mapIndexed { index, target ->
            val edge = if (index == 0 || index == targets.lastIndex) padding else 0
            target.measure(Constraints.fixed(tabWidths[index] + edge, height))
        }
        val pillPlaceable = pillBox.single().measure(Constraints.fixed(selectedWidth, height - 2 * padding))

        val width = 2 * padding + (targets.size - 1) * tabWidth + selectedWidth
        layout(width, height) {
            pillPlaceable.placeRelative(
                x = padding + (pill.place.value * tabWidth).roundToInt(),
                y = padding
            )
            var tabStart = padding
            targetPlaceables.forEachIndexed { index, target ->
                target.placeRelative(x = if (index == 0) 0 else tabStart, y = 0)

                val label = labelPlaceables[index]
                val iconX = tabStart + lerp(
                    (tabWidth - iconSize) / 2,
                    (selectedWidth - labelStart - label.width) / 2,
                    pill.coverage(index)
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
        // The whole height can be touched, the ripple has the shape of the pill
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
                .indication(interactions, ripple(color = MaterialTheme.colorScheme.onActive))
        )
    }
}

@Composable
private fun TabIcon(tab: DockTab, selected: Boolean) {
    val filled = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(IconFadeMillis),
        label = "tab icon"
    )
    val color = MaterialTheme.colorScheme.onSurface
    val selectedColor = MaterialTheme.colorScheme.onActive
    val tint = { lerp(color, selectedColor, filled.value) }
    Box {
        Icon(
            modifier = Modifier
                .size(IconSize)
                .graphicsLayer { alpha = 1f - filled.value },
            painter = painterResource(tab.icon),
            tint = tint,
            contentDescription = null
        )
        Icon(
            modifier = Modifier
                .size(IconSize)
                .graphicsLayer { alpha = filled.value },
            painter = painterResource(tab.filledIcon),
            tint = tint,
            contentDescription = null
        )
    }
}

/** Comes once the pill is on its way, and goes at once. */
@Composable
private fun TabLabel(tab: DockTab, selected: Boolean) {
    val style = MaterialTheme.typography.action
    val alpha = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (selected) {
            tween(LabelInMillis, delayMillis = LabelInDelayMillis)
        } else {
            tween(LabelOutMillis)
        },
        label = "tab label"
    )
    Text(
        modifier = Modifier
            // The target of the tab already says the name
            .clearAndSetSemantics {}
            .graphicsLayer { this.alpha = alpha.value },
        text = stringResource(tab.label),
        style = style,
        color = MaterialTheme.colorScheme.onActive,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(
            minFontSize = 8.sp,
            maxFontSize = style.fontSize,
            stepSize = 0.5.sp
        )
    )
}

/** Where the pill is, counted in tabs. */
@Stable
private class TabPill(selected: Int) {
    val place = Animatable(selected.toFloat())

    /** 1 when the pill is on the tab, 0 when it does not touch it. */
    fun coverage(tab: Int): Float = (1f - abs(place.value - tab)).coerceAtLeast(0f)
}

@Composable
private fun rememberTabPill(selected: Int): TabPill {
    val pill = remember { TabPill(selected) }
    LaunchedEffect(selected) { pill.place.animateTo(selected.toFloat(), movement(PillMillis)) }
    return pill
}

private const val PillMillis = 380
private const val IconFadeMillis = 200
private const val LabelInMillis = 240
private const val LabelInDelayMillis = 100
private const val LabelOutMillis = 120
