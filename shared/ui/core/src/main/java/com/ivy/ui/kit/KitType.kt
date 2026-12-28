package com.ivy.ui.kit

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ivy.ui.R
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private val Medium = FontWeight(500)
private val Semi = FontWeight(600)

/** Inter draws small and large text differently. One family for each size on the display, 14 to 32. */
@OptIn(ExperimentalTextApi::class)
private fun inter(opticalSize: Float): FontFamily = FontFamily(
    listOf(Medium, Semi).map { weight ->
        Font(
            resId = R.font.inter_variable,
            weight = weight,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight.weight),
                FontVariation.Setting("opsz", opticalSize),
            )
        )
    }
)

private val Families = ConcurrentHashMap<Float, FontFamily>()

internal fun familyFor(size: Float): FontFamily =
    // In steps of a half, so that the sizes of a moving text don't each make a font
    ((size.coerceIn(SmallestOptical, LargestOptical) * 2).roundToInt() / 2f).let { optical ->
        Families.getOrPut(optical) { inter(optical) }
    }

private const val SmallestOptical = 14f
private const val LargestOptical = 32f

/** The whole scale. Colors are given where the text is used. */
@Immutable
class KitType internal constructor(private val density: Density, private val width: Dp, private val tight: Boolean) {
    /** The font size of the phone: 1 is normal. Texts follow it fully. */
    val k: Float = density.fontScale

    /** Large and bar texts follow it by 30 percent. */
    val kb: Float = 1f + (k - 1f) * 0.3f

    /** For the objects of ui.kit.benda, which take `font = Kit.type.font` or `text = Kit.type.paint` and set the size themselves. */
    val font: FontFamily = familyFor(16f)
    val paint: TextStyle = TextStyle(fontFamily = font, textMotion = Exact)

    // The amount and its currency
    val hero = style(50, kb, 1.06f, Semi, -.048f, cap = .126f, tabular = true)
    val heroUnit = style(25, kb, 1f, Semi, -.03f, cap = .063f)

    // Titles and digits that stay in fixed places
    val title = style(30, kb, 1.1f, Semi, -.045f)
    val key = style(25, kb, 1.3f, Semi, -.03f)
    val headline = style(24, kb, 1.15f, Semi, -.04f)
    val sheet = style(22, kb, 1.3f, Semi, -.035f)
    val popup = style(21, kb, 1.22f, Semi, -.03f)
    val number = style(19, kb, 1.3f, Semi, -.03f, tabular = true)
    val bar = style(17, kb, 1.3f, Semi, -.02f)
    val cell = style(16, kb, 1.3f, Medium, -.015f, tabular = true)

    // Texts
    val section = style(19, k, 1.3f, Semi, -.023f)
    val menu = style(17, k, 1.3f, Medium, -.02f)
    val field = style(17, k, 1.2f, Medium, -.02f, min = 16)
    val row = style(16, k, 1.25f, Semi, -.02f)
    val body = style(16, k, 1.3f, Medium, -.015f)
    val amount = style(16, k, 1.3f, Medium, -.025f, tabular = true)
    val button = style(16, k, 1.3f, Semi, -.015f)
    val card = style(16, k, 1.3f, Semi, -.02f, cap = .055f, tabular = true)
    val label = style(15, k, 1.3f, Medium, -.016f)
    val para = style(15, k, 1.4f, Medium, -.016f)
    val segment = style(14.5f, k, 1.3f, Semi, -.0166f, cap = .05f)
    val toast = style(14.5f, k, 1.25f, Semi, -.015f)
    val pill = style(14, k, 1.3f, Semi, -.017f)
    val meta = style(14, k, 1.3f, Medium, -.017f, tabular = true)
    val sub = style(13.5f, k, 1.3f, Medium, -.01f, tabular = true)
    val caption = style(13, k, 1.35f, Medium, -.0185f)
    val axis = style(12.5f, k, 1f, Medium, -.019f, tabular = true)
    val dock = style(12, k, 1.2f, Semi, -.01f, cap = .049f)

    /**
     * A size of its own, for what is drawn as an object. [scale] is [k], [kb] or 1 for a fixed size.
     * [cap] is the largest part of the width of the window that the size may take.
     */
    fun style(
        size: Number,
        scale: Float,
        lineHeight: Float,
        weight: FontWeight,
        spacing: Float,
        cap: Float = 0f,
        min: Int = 0,
        tabular: Boolean = false,
    ): TextStyle {
        val px = size.toFloat()
        val scaled = (px * scale).coerceAtLeast(min.toFloat())
        val dp = if (cap > 0f) scaled.coerceAtMost(cap * width.value) else scaled
        return TextStyle(
            // From dp, because sp already has the font size of the phone in it, and not evenly since Android 14
            fontSize = with(density) { dp.dp.toSp() },
            lineHeight = lineHeight.em,
            letterSpacing = if (tight) spacing.em else 0.em,
            fontWeight = weight,
            fontFamily = familyFor(dp),
            fontFeatureSettings = if (tabular) "calt,tnum" else "calt",
            lineHeightStyle = interLine(dp, lineHeight, density.density),
            textMotion = Exact,
        )
    }
}

/**
 * [value] sp of the design, which grows in a straight line with the font size. Android 14 makes `sp` over about 15 grow
 * less by itself.
 */
internal fun Density.linearSp(value: Float): TextUnit = (value * fontScale).dp.toSp()

/**
 * Puts the letters as high in their line as the design does: there the font is rounded to whole dp, and here to
 * pixels. In the middle of the line they would be up to 1 dp too high. [size] in dp, [density] = pixels of a dp.
 */
internal fun interLine(size: Float, lineHeight: Float, density: Float): LineHeightStyle {
    if (lineHeight < InterHeight) return Squeezed
    val inDesign = (InterAscent * size).roundToInt() + (InterDescent * size).roundToInt()
    val baseline = (InterAscent * size).roundToInt() + floor((lineHeight * size - inDesign) / 2)
    val font = size * density
    val ascent = (InterAscent * font).roundToInt()
    val free = ceil(lineHeight * font) - ascent - (InterDescent * font).roundToInt()
    val above = if (free > 0f) ((baseline * density - ascent) / free).coerceIn(0f, 1f) else .5f
    return LineHeightStyle(LineHeightStyle.Alignment(above), LineHeightStyle.Trim.None)
}

/** The height of a line of Inter by itself. */
private const val InterHeight = 1.21f
private const val InterAscent = .96875f
private const val InterDescent = .2412f

/** Letters stay where the font puts them. Moved to whole pixels, a line is up to 2 dp off from the design. */
private val Exact = TextMotion.Animated

/** Compose makes the first and the last line less high than the font only with both of these. */
private val Squeezed = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both,
    mode = LineHeightStyle.Mode.Tight,
)

/** These scripts are drawn by a font of the phone, and connected letters must not be pushed together. */
internal fun isTightLanguage(language: String): Boolean = language !in setOf("ar", "hi", "kn", "zh")
