package com.ivy.ui.kit

import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/** The five curves of the app. */
object KitCurve {
    /** Everything that moves. */
    val Move: Easing = CubicBezierEasing(.32f, .72f, 0f, 1f)

    /** What answers a finger: a pressed button. */
    val Tap: Easing = CubicBezierEasing(.23f, 1f, .32f, 1f)

    /** Fades that come in or go. The "ease-out" of CSS. */
    val Out: Easing = CubicBezierEasing(0f, 0f, .58f, 1f)

    /** Changes of color and alpha in place. The "ease" of CSS. */
    val Fade: Easing = CubicBezierEasing(.25f, .1f, .25f, 1f)

    /** The bar of a wait and the paper of the printer. */
    val Run: Easing = CubicBezierEasing(.4f, .1f, .3f, 1f)
}

object KitTime {
    const val Page = 420
    const val PageDown = 360
    const val Fly = 440
    const val SheetIn = 400
    const val SheetOut = 280
    const val PopupIn = 320
    const val PopupOut = 280
    const val PopupFade = 180
    const val Menu = 340
    const val MenuOut = 200
    const val TabIn = 320
    const val TabInDelay = 40
    const val TabOut = 110
    const val MeltIn = 300
    const val MeltInDelay = 80
    const val MeltOut = 160
    const val Marker = 380
    const val Thumb = 340
    const val Swap = 320
    const val Drag = 260
    const val Press = 200
    const val PressAdd = 240
    const val Fade = 200
    const val EdgeSettle = 280
    const val HoldFill = 1000

    /** How long a finger rests before a hold counts, for a row and the add button, and to reorder. */
    const val Hold = 380L
    const val HoldIcon = 420L
    const val HoldReorder = 300L
}

fun <T> kitTween(millis: Int, delay: Int = 0): TweenSpec<T> = tween(millis, delay, KitCurve.Move)
fun <T> kitTap(millis: Int = KitTime.Press): TweenSpec<T> = tween(millis, 0, KitCurve.Tap)
fun <T> kitFade(millis: Int = KitTime.Fade, delay: Int = 0): TweenSpec<T> = tween(millis, delay, KitCurve.Fade)

/** The phone removes animations, or this is a preview or a snapshot: everything starts in its final state. Compose then ends every tween at once; this is for what counts its own time. */
@Composable
internal fun rememberIsCalm(): Boolean {
    if (LocalInspectionMode.current) return true
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

enum class KitHaptic {
    /** A row takes the place of another one while it is dragged. */
    Pass,

    /** A step or a target is reached: swipe from the add button, name of an icon, a hold starts. */
    Tick,

    /** A hold opens something. */
    Hold,

    /** A field is missing or the PIN is wrong. */
    Reject,

    /** A hold of one second is complete. */
    Confirm,
}

fun View.kitHaptic(what: KitHaptic) {
    val api = Build.VERSION.SDK_INT
    val constant = when (what) {
        KitHaptic.Pass ->
            if (api >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK
        KitHaptic.Tick ->
            if (api >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CONTEXT_CLICK
        KitHaptic.Hold -> HapticFeedbackConstants.LONG_PRESS
        KitHaptic.Reject ->
            if (api >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        KitHaptic.Confirm ->
            if (api >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    }
    performHapticFeedback(constant)
}
