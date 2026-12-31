package com.ivy.wallet

import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitTime

/** Per-frame values of the cold-start splash exit, driven linearly from 0 to 1. */
internal data class SplashExitFrame(
    val iconAlpha: Float,
    val iconScale: Float,
    val bgAlpha: Float,
    val pageAlpha: Float,
)

/**
 * Two-stage handoff from the system splash to the first screen:
 * 1. The splash icon shrinks slightly and fades out completely on its own layer.
 * 2. Only once the icon is gone does the splash background yield to the finished page.
 */
internal object SplashExitPlan {
    const val IconMillis = KitTime.MeltOut
    const val TotalMillis = KitTime.Page
    const val IconEndScale = 0.90f
    const val OverlapLimit = 0.15f

    private val iconEndFraction = IconMillis.toFloat() / TotalMillis.toFloat()

    fun frameAt(progress: Float, hasIcon: Boolean = true): SplashExitFrame {
        val clamped = progress.coerceIn(0f, 1f)
        if (!hasIcon) {
            val revealed = KitCurve.Out.transform(clamped)
            return SplashExitFrame(
                iconAlpha = 0f,
                iconScale = IconEndScale,
                bgAlpha = 1f - revealed,
                pageAlpha = revealed,
            )
        }
        val iconT = (clamped / iconEndFraction).coerceIn(0f, 1f)
        val iconGone = KitCurve.Out.transform(iconT)
        val bgT = ((clamped - iconEndFraction) / (1f - iconEndFraction)).coerceIn(0f, 1f)
        val revealed = KitCurve.Out.transform(bgT)
        return SplashExitFrame(
            iconAlpha = 1f - iconGone,
            iconScale = 1f - (1f - IconEndScale) * iconGone,
            bgAlpha = 1f - revealed,
            pageAlpha = revealed,
        )
    }

    /**
     * Milliseconds left in the launcher/system splash icon animation, clamped to [0, maxWaitMillis]
     * so an invalid OEM timestamp can never hang app startup.
     */
    fun remainingIconAnimationMillis(
        startMillis: Long?,
        durationMillis: Long?,
        nowMillis: Long,
        maxWaitMillis: Long,
    ): Long {
        if (startMillis == null || durationMillis == null || durationMillis <= 0L) return 0L
        val endMillis = startMillis + durationMillis
        return (endMillis - nowMillis).coerceIn(0L, maxWaitMillis.coerceAtLeast(0L))
    }
}
