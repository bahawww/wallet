package com.ivy.design.system

import com.ivy.ui.kit.familyFor
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

private const val OpticalSize = 14f

private fun TextStyle.sans(weight: FontWeight = FontWeight.Normal) =
    copy(fontFamily = familyFor(OpticalSize), fontWeight = weight)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val WalletTypography: Typography = Typography().run {
    copy(
        displayLarge = displayLarge.sans(FontWeight.Medium),
        displayMedium = displayMedium.sans(FontWeight.Medium),
        displaySmall = displaySmall.sans(FontWeight.Medium),
        headlineLarge = headlineLarge.sans(FontWeight.Medium),
        headlineMedium = headlineMedium.sans(FontWeight.Medium),
        headlineSmall = headlineSmall.sans(FontWeight.SemiBold),
        titleLarge = titleLarge.sans(FontWeight.SemiBold),
        titleMedium = titleMedium.sans(FontWeight.Medium),
        titleSmall = titleSmall.sans(FontWeight.SemiBold),
        bodyLarge = bodyLarge.sans(),
        bodyMedium = bodyMedium.sans(),
        bodySmall = bodySmall.sans(),
        labelLarge = labelLarge.sans(FontWeight.SemiBold),
        labelMedium = labelMedium.sans(FontWeight.Medium),
        labelSmall = labelSmall.sans(FontWeight.Medium),
        displayLargeEmphasized = displayLargeEmphasized.sans(FontWeight.SemiBold),
        displayMediumEmphasized = displayMediumEmphasized.sans(FontWeight.SemiBold),
        displaySmallEmphasized = displaySmallEmphasized.sans(FontWeight.SemiBold),
        headlineLargeEmphasized = headlineLargeEmphasized.sans(FontWeight.SemiBold),
        headlineMediumEmphasized = headlineMediumEmphasized.sans(FontWeight.SemiBold),
        headlineSmallEmphasized = headlineSmallEmphasized.sans(FontWeight.SemiBold),
        titleLargeEmphasized = titleLargeEmphasized.sans(FontWeight.SemiBold),
        titleMediumEmphasized = titleMediumEmphasized.sans(FontWeight.SemiBold),
        titleSmallEmphasized = titleSmallEmphasized.sans(FontWeight.SemiBold),
        bodyLargeEmphasized = bodyLargeEmphasized.sans(FontWeight.Medium),
        bodyMediumEmphasized = bodyMediumEmphasized.sans(FontWeight.Medium),
        bodySmallEmphasized = bodySmallEmphasized.sans(FontWeight.Medium),
        labelLargeEmphasized = labelLargeEmphasized.sans(FontWeight.SemiBold),
        labelMediumEmphasized = labelMediumEmphasized.sans(FontWeight.SemiBold),
        labelSmallEmphasized = labelSmallEmphasized.sans(FontWeight.SemiBold),
    )
}
