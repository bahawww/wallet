package com.ivy.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode

private val Levels = HashMap<String, Animatable<Float, AnimationVector1D>>()

/**
 * The level of a progress or chart bar. It grows from zero the first time that [key] is shown and
 * springs to every new [target]. A scroll or a return to the screen does not replay the growth.
 * Read it while drawing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun animatedLevel(key: String, target: Float): () -> Float {
    if (LocalInspectionMode.current) return { target }
    val level = remember(key) { Levels.getOrPut(key) { Animatable(0f) } }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(level, target) { level.animateTo(target, spec) }
    return { level.value.coerceIn(0f, 1f) }
}
