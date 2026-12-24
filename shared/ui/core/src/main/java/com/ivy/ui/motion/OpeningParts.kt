package com.ivy.ui.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay

/**
 * How many parts of the content may be shown. Content that is [loaded] while its screen still opens
 * gets one more on every frame: all of it at once takes longer than a frame, and the movement would
 * stop for it. When nothing moves, all parts are there at once.
 *
 * @param loaded true from the moment that there is content that was not there on the first frame.
 * @param afterMovement true for parts that take longer than a frame each. They wait until the screen
 * has almost stopped, because a frame that is late shows most while it moves fast.
 */
@Composable
fun rememberOpeningParts(loaded: Boolean = true, afterMovement: Boolean = false): IntState {
    val transition = LocalScreenVisibilityScope.current?.transition
    val parts = remember(loaded) {
        val opens = Snapshot.withoutReadObservation {
            transition != null && transition.currentState != transition.targetState
        }
        mutableIntStateOf(if (loaded && opens) 1 else Int.MAX_VALUE)
    }
    LaunchedEffect(parts) {
        if (afterMovement && parts.intValue < MaxParts) delay(MovementMillis)
        while (parts.intValue < MaxParts) {
            withFrameNanos { parts.intValue++ }
        }
        parts.intValue = Int.MAX_VALUE
    }
    return parts
}

/** Shows the [content] once it is the turn of this [part] of [rememberOpeningParts]. */
@Composable
fun OpeningPart(parts: IntState, part: Int, content: @Composable () -> Unit) {
    val isShown by remember(parts, part) { derivedStateOf { parts.intValue >= part } }
    if (isShown) content()
}

// Then a screen that grows out of its row has 5% of its way left
private const val MovementMillis = 200L

// More rows than a phone shows at once
private const val MaxParts = 12
