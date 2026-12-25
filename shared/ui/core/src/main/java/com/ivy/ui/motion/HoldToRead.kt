package com.ivy.ui.motion

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.abs

/**
 * Reads a chart: hold a finger on it and drag. [onRead] gets the horizontal place of the finger, and
 * null when it is lifted. A quick drag is left to the list and to the swipe between the tabs.
 */
@Suppress("ModifierComposable")
@Composable
fun Modifier.holdToRead(onRead: (x: Float?) -> Unit): Modifier {
    val latestOnRead by rememberUpdatedState(onRead)
    val haptics = LocalHapticFeedback.current
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (!staysFor(HoldMillis, down)) return@awaitEachGesture
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            try {
                latestOnRead(down.position.x)
                followUntilUp(down.id) { latestOnRead(it) }
            } finally {
                latestOnRead(null)
            }
        }
    }
}

@Suppress("ComplexCondition")
private suspend fun AwaitPointerEventScope.staysFor(millis: Long, down: PointerInputChange): Boolean {
    val moved = withTimeoutOrNull(millis) {
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
            val offset = change?.position?.minus(down.position)
            if (change == null || offset == null || change.changedToUp() || change.isConsumed ||
                abs(offset.x) > viewConfiguration.touchSlop || abs(offset.y) > viewConfiguration.touchSlop
            ) {
                break
            }
        }
        true
    }
    return moved == null
}

private suspend fun AwaitPointerEventScope.followUntilUp(id: PointerId, onMove: (Float) -> Unit) {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == id } ?: return
        // Neither the list nor the tabs get this drag
        event.changes.forEach { it.consume() }
        if (!change.pressed) return
        onMove(change.position.x)
    }
}

private const val HoldMillis = 260L
