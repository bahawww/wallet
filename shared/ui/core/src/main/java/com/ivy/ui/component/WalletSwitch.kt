package com.ivy.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/** A flat switch. The row around it is the button and tells screen readers about the state. */
@Composable
fun WalletSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val spec = tween<Color>(SwitchMillis)
    val track by animateColorAsState(if (checked) colors.primary else SwitchOff, spec, label = "Track")
    val thumb by animateColorAsState(if (checked) colors.onPrimary else Color.White, spec, label = "Thumb")
    val offset by animateDpAsState(if (checked) 20.dp else 0.dp, tween(SwitchMillis), label = "Thumb place")
    Box(
        modifier = modifier
            .size(width = 50.dp, height = 30.dp)
            .background(track, CircleShape)
            .padding(3.dp)
    ) {
        Box(
            Modifier
                .offset { IntOffset(offset.roundToPx(), 0) }
                .size(24.dp)
                .drawBehind { drawCircle(thumb) }
        )
    }
}

private const val SwitchMillis = 220

// 3:1 on a card in light and dark
private val SwitchOff = Color(0xFF7E818C)
