package com.ivy.legacy.ui.component.edit

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ivy.design.system.sheet

private fun ColorScheme.isLight(): Boolean = surface.luminance() > 0.5f

/** The keypad stays apart from the cards that scroll below it. */
internal val ColorScheme.keypad: Color
    get() = if (isLight()) Color(0xFFF0F2F7) else sheet

/** The zero of an amount that is not entered yet. */
internal val ColorScheme.emptyNumber: Color
    get() = Color(if (isLight()) 0xFFA4A8B1 else 0xFF666B76)

/** The button that deletes. White text is readable on it in every theme. */
internal val DeleteColor = Color(0xFFB3261E)
