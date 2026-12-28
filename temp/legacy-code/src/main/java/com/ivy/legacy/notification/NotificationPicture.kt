package com.ivy.legacy.notification

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.ContextCompat
import com.ivy.ui.kit.KitLogo
import com.ivy.ui.kit.KitLogoTint
import kotlin.math.max
import kotlin.math.roundToInt

private const val SideDp = 48f
private const val RadiusDp = 14f

// The system draws the card, so these follow the phone (uiMode), not the theme of the app
private const val LightTile = 0xFFF2F2F4.toInt()
private const val LightInk = 0xFF111112.toInt()
private const val DarkTile = 0xFF2F2F33.toInt()
private const val DarkInk = 0xFFF4F4F5.toInt()
private const val White = 0xFFFFFFFF.toInt()

/** The picture at the right of a notification: [logo] in the middle of a rounded tile of 48 dp. */
internal fun notificationPicture(context: Context, logo: KitLogo): Bitmap {
    val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    val isDark = night == Configuration.UI_MODE_NIGHT_YES
    val density = context.resources.displayMetrics.density
    val side = (SideDp * density).roundToInt()
    val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isDark) DarkTile else LightTile }
    val radius = RadiusDp * density
    canvas.drawRoundRect(RectF(0f, 0f, side.toFloat(), side.toFloat()), radius, radius, paint)

    val res = logo.darkRes?.takeIf { isDark } ?: logo.res
    val drawable = checkNotNull(ContextCompat.getDrawable(context, res)).mutate()
    when {
        logo.tint == KitLogoTint.On -> drawable.setTint(if (isDark) DarkInk else LightInk)
        logo.tint == KitLogoTint.WhiteInDark && isDark -> drawable.setTint(White)
    }
    // Fit inside the square of the logo, keeping its proportions
    val box = side * logo.part
    val intrinsicWidth = drawable.intrinsicWidth.coerceAtLeast(1)
    val intrinsicHeight = drawable.intrinsicHeight.coerceAtLeast(1)
    val scale = box / max(intrinsicWidth, intrinsicHeight)
    val width = (intrinsicWidth * scale).roundToInt()
    val height = (intrinsicHeight * scale).roundToInt()
    val left = (side - width) / 2
    val top = (side - height) / 2
    drawable.setBounds(left, top, left + width, top + height)
    drawable.draw(canvas)
    return bitmap
}
