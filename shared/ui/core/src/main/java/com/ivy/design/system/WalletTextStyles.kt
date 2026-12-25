package com.ivy.design.system

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Title of a tab. A screen that opens on top of the tabs has a [screenTitle]. */
val Typography.tabTitle: TextStyle
    get() = headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.015).em)

val Typography.screenTitle: TextStyle
    get() = titleLarge.copy(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.015).em
    )

/** The one number that a screen is about. */
val Typography.bigNumber: TextStyle
    get() = displayMedium.copy(
        fontSize = 52.sp,
        lineHeight = 58.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.045).em
    )

/** The number of a card. */
val Typography.cardNumber: TextStyle
    get() = bigNumber.copy(fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.035).em)

/** Two numbers next to each other. */
val Typography.pairNumber: TextStyle
    get() = titleMedium.copy(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.015).em
    )

/** What a number is, above it. */
val Typography.numberLabel: TextStyle
    get() = bodyMedium.copy(fontSize = 15.sp, letterSpacing = 0.sp)

val Typography.rowTitle: TextStyle
    get() = bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 21.sp, letterSpacing = 0.sp)

val Typography.rowDetail: TextStyle
    get() = bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 18.sp, letterSpacing = 0.sp)

val Typography.rowAmount: TextStyle
    get() = bodyLarge.copy(
        fontWeight = FontWeight.SemiBold,
        lineHeight = 21.sp,
        letterSpacing = (-0.01).em
    )

/** The setting or the count at the end of a row. */
val Typography.rowValue: TextStyle
    get() = bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp)

/** Buttons, chips and choices. */
val Typography.action: TextStyle
    get() = labelLarge.copy(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp
    )

/**
 * Text that is large already grows only a little with the font size of the system. Otherwise one
 * number takes the screen from everything that the setting is meant for.
 */
@Composable
fun TextStyle.growsLess(): TextStyle {
    val fontScale = LocalDensity.current.fontScale
    if (fontScale <= 1f) return this
    val shrink = (1f + (fontScale - 1f) * LargeTextGrowth) / fontScale
    return copy(fontSize = fontSize * shrink, lineHeight = lineHeight * shrink)
}

private const val LargeTextGrowth = 0.3f
