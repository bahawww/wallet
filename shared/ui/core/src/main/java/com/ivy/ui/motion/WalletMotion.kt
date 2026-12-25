package com.ivy.ui.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme

/** The pace of everything that moves: it starts at once, slows down for long and never bounces. */
val MovementEasing: Easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/** A movement at the pace of the app. A new one takes over from where the last one is. */
fun <T> movement(millis: Int = PageMillis, delayMillis: Int = 0): TweenSpec<T> =
    tween(durationMillis = millis, delayMillis = delayMillis, easing = MovementEasing)

/** How long a page takes to come in or to go. */
const val PageMillis = 420

/** Gives the components of Material the pace of the app. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object WalletMotion : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = movement(millis = 400)
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = movement(millis = 300)
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = movement(millis = 500)
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = movement(millis = 250)

    // Material also closes its sheets with this one
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = movement(millis = 280)
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = movement(millis = 500)
}
