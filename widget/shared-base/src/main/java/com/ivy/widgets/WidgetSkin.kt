package com.ivy.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.DisplayMetrics
import android.util.LruCache
import android.util.SizeF
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import com.ivy.ui.kit.benda.WidgetLeather
import com.ivy.ui.kit.benda.widgetLeather
import com.ivy.ui.kit.benda.widgetScale

/** The leather behind a widget, see [widgetLeather]. All lengths are in dp. */
data class WidgetSkin(
    val kind: WidgetLeather,
    val cards: List<Color>,
    val pocketTop: Float,
    val step: Float,
)

/** Leather without cards: the buttons of the input widgets and a widget that is too low for a wallet. */
val StripSkin: WidgetSkin = WidgetSkin(WidgetLeather.Strip, emptyList(), 0f, 0f)

private data class SkinKey(val width: Float, val height: Float, val skin: WidgetSkin)

private const val CachedSkins = 4
private const val DefaultRadius = 28f

private val skins = LruCache<SkinKey, Bitmap>(CachedSkins)

/** Corners of the widgets of the system, in dp. */
fun widgetRadius(context: Context): Float = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    val resources = context.resources
    resources.getDimension(android.R.dimen.system_app_widget_background_radius) /
        resources.displayMetrics.density
} else {
    DefaultRadius
}

/** The sizes in dp at which the launcher shows this widget: upright and on its side. */
@Suppress("DEPRECATION")
fun widgetSizes(context: Context, appWidgetId: Int): List<DpSize> {
    val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(appWidgetId)
    val exact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
    } else {
        null
    }
    if (!exact.isNullOrEmpty()) return exact.map { DpSize(it.width.dp, it.height.dp) }
    val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    val maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
    val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
    return listOf(DpSize(minWidth.dp, maxHeight.dp), DpSize(maxWidth.dp, minHeight.dp))
        .filter { it.width.value > 0 && it.height.value > 0 }
        .distinct()
}

/**
 * Drawn once per size and look. Call it for every size before the content, so it does not flicker.
 * [count] is how many pictures the widget holds, to stay under the memory limit of RemoteViews.
 */
fun skinBitmap(context: Context, skin: WidgetSkin, size: DpSize, count: Int): Bitmap {
    val key = SkinKey(size.width.value, size.height.value, skin)
    return skins.get(key) ?: run {
        val metrics = context.resources.displayMetrics
        val density = widgetScale(
            density = metrics.density,
            w = key.width,
            h = key.height,
            bitmaps = count.coerceAtLeast(1),
            screenPx = metrics.widthPixels.toLong() * metrics.heightPixels,
        )
        widgetLeather(
            kind = skin.kind,
            w = key.width,
            h = key.height,
            density = density,
            radius = widgetRadius(context),
            cards = skin.cards,
            pocketTop = skin.pocketTop,
            step = skin.step,
        ).asAndroidBitmap().also { skins.put(key, it) }
    }
}

/** A widget on leather. [content] lies on the picture. */
@Composable
fun SkinWidget(
    skin: WidgetSkin,
    count: Int,
    modifier: GlanceModifier = GlanceModifier,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val size = LocalSize.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(widgetRadius(context).dp)
    ) {
        Image(
            provider = ImageProvider(skinBitmap(context, skin, size, count)),
            contentDescription = null,
            modifier = GlanceModifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
        content()
    }
}

/**
 * A Glance text takes only sp. This is the sp of a length in [dp] that is already scaled to the
 * font of the phone, so it is not scaled a second time.
 */
fun dpAsSp(dp: Float, metrics: DisplayMetrics, fontScale: Float): TextUnit =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        TypedValue.deriveDimension(TypedValue.COMPLEX_UNIT_SP, dp * metrics.density, metrics).sp
    } else {
        (dp / fontScale).sp
    }
