package com.ivy.ui.kit.frame

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.benda.LocalKitInsets
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.motion.Backdrop
import kotlinx.coroutines.launch
import kotlin.math.min

/** Below the status bar. */
private val FirstTab = 11.dp
private val TabHeight = 58.dp
private val TabGap = 12.dp
private val PillWidth = 56.dp
private val PillHeight = 34.dp
private val PillShape = RoundedCornerShape(17.dp)
private val PillDark = Color(0xFF2C2C30)
private val NameGap = 3.dp
private val AddBottom = 16.dp

/** The add menu starts this far above the button. */
private val MenuGap = 12.dp

/** The centre of the pill of the swipe is level with that of the button. */
private val PillDrop = (KitSize.Dock - KitSize.RailAdd) / 2
private const val NameSize = 12f
private const val NameScaleMax = 1.3f
private const val PillFade = 200
private const val MenuTabs = .25f

/** The rail, the add button, AddMenu and AddSwipe of a window of 600 dp and more (07). No tab = no rail. */
@Composable
internal fun KitRailLayer(floating: KitFloating, state: KitWindowState, backdrop: Backdrop) {
    var plusPull by remember { mutableStateOf(Offset.Zero) }
    val selected = floating.tab
    val bottom = wideNav(rawInsets().nav) + AddBottom
    Box(Modifier.fillMaxSize()) {
        MenuVeil(state, backdrop)
        if (selected != null) {
            Tabs(floating, selected, state)
            val above = bottom + KitSize.RailAdd + MenuGap
            AddMenu(
                floating,
                state,
                Modifier.align(Alignment.BottomStart).padding(start = KitSize.RailAddSide, bottom = above),
                Alignment.Start,
            )
            SwipePill(
                state,
                RailSwipeItems,
                Modifier.align(Alignment.BottomStart).padding(start = RailWidth, bottom = bottom - PillDrop),
                fromSide = -KitSize.RailAddSide,
            )
            AddButton(
                floating = floating,
                state = state,
                isShown = true,
                isRail = true,
                pull = { plusPull },
                onPull = { plusPull = it },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = KitSize.RailAddSide, bottom = bottom)
                    .semantics { traversalIndex = -1f },
            )
        }
    }
    if (state.isMenuOpen && LocalKitInsets.current == null) {
        BackHandler { state.isMenuOpen = false }
    }
}

@Composable
private fun Tabs(floating: KitFloating, selected: KitTab, state: KitWindowState) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val faded by animateFloatAsState(if (state.isMenuOpen) MenuTabs else 1f, kitFade(), label = "rail")
    val name = stringResource(R.string.k3_frame_dock)
    Column(
        Modifier
            .padding(top = rawInsets().status + FirstTab)
            .width(RailWidth)
            .graphicsLayer { alpha = faded }
            .selectableGroup()
            .semantics {
                contentDescription = name
                isTraversalGroup = true
                traversalIndex = -1f
            },
        verticalArrangement = Arrangement.spacedBy(TabGap),
    ) {
        DockItem.entries.forEach { item ->
            RailTab(item, isSelected = item.tab == selected) {
                if (state.isMenuOpen) {
                    state.isMenuOpen = false
                } else {
                    if (item.tab == floating.tab) {
                        val scroll = state.scrolls.firstOrNull()
                        if (scroll != null) scope.launch { scroll.animateScrollToItem(0) }
                    } else {
                        view.kitHaptic(KitHaptic.Tick)
                    }
                    floating.onTab(item.tab)
                }
            }
        }
    }
}

@Composable
private fun RailTab(item: DockItem, isSelected: Boolean, onClick: () -> Unit) {
    val colors = Kit.colors
    val on by animateFloatAsState(if (isSelected) 1f else 0f, kitFade(PillFade), label = "tab")
    val ink = lerp(colors.on2, colors.on, on)
    val ground = if (colors.isDark) PillDark else colors.sf
    // The name stops growing before the phone's text does
    val size = with(LocalDensity.current) { (NameSize.dp * min(fontScale, NameScaleMax)).toSp() }
    Column(
        Modifier
            .size(RailWidth, TabHeight)
            .selectable(
                selected = isSelected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NameGap),
    ) {
        Box(
            Modifier
                .size(PillWidth, PillHeight)
                .background(ground.copy(alpha = ground.alpha * on), PillShape),
            Alignment.Center,
        ) {
            if (on < 1f) Icon(item.icon, ink, Modifier.graphicsLayer { alpha = 1f - on })
            if (on > 0f) Icon(item.filled, ink, Modifier.graphicsLayer { alpha = on })
        }
        BasicText(
            text = stringResource(item.label),
            style = Kit.type.dock.copy(color = ink, fontSize = size),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
