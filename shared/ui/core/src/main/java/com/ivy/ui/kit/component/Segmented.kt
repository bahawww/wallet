package com.ivy.ui.kit.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitTween

private val Padding = 4.dp
private val Marker = RoundedCornerShape(20.dp)

/** [selected] -1 = none, no marker. [enabled] false = on3 and no marker (Auto backup is off). [description] = name of the group for TalkBack. [cap] = the text is at most this percent of the page width (03). */
@Composable
fun Segmented(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
    cap: Float = 5f,
    marker: State<Float>? = null,
) {
    val colors = Kit.colors
    val type = Kit.type
    val style = type.style(14.5f, type.k, 1.3f, FontWeight.SemiBold, -.0166f, cap = cap / 100) // kit-ok: cap of 03
    Box(
        modifier
            .fillMaxWidth()
            .height(KitSize.Segment)
            .background(colors.sf, KitRadius.Menu)
            .padding(Padding)
            .selectableGroup()
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
    ) {
        if (enabled && selected in items.indices) {
            val animated = animateFloatAsState(selected.toFloat(), kitTween<Float>(KitTime.Thumb), label = "marker")
            val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
            Box(
                Modifier
                    .fillMaxWidth(1f / items.size)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val at = marker?.value ?: animated.value
                        translationX = direction * at * size.width
                    }
                    .kitDrops(Kit.shadow.thumb, Marker)
                    .background(colors.thumb, Marker),
            )
        }
        Row(Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, item ->
                val color by animateColorAsState(
                    when {
                        !enabled -> colors.on3
                        index == selected -> colors.on
                        else -> colors.on2
                    },
                    kitFade(),
                    label = "segment",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = index == selected,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = enabled,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    // A word a little wider than its part reaches over it, it is not cut
                    BasicText(
                        text = item,
                        modifier = Modifier.wrapContentWidth(unbounded = true),
                        style = style.copy(color = color),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
