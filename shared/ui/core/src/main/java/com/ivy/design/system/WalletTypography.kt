package com.ivy.design.system

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.ivy.ui.R

private const val ROUND = 100f
private const val PLAIN = 0f
private val Weights = listOf(400, 500, 600, 700)

/** Titles, labels and amounts: rounded terminals. */
private val RoundedFamily = googleSansFlex(ROUND)

/** Running text. */
private val PlainFamily = googleSansFlex(PLAIN)

@OptIn(ExperimentalTextApi::class)
private fun googleSansFlex(roundness: Float) = FontFamily(
    Weights.map { weight ->
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.Setting("ROND", roundness)
            )
        )
    }
)

private fun TextStyle.rounded(weight: FontWeight) =
    copy(fontFamily = RoundedFamily, fontWeight = weight)

private fun TextStyle.plain(weight: FontWeight = FontWeight.Normal) =
    copy(fontFamily = PlainFamily, fontWeight = weight)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val WalletTypography: Typography = Typography().run {
    copy(
        displayLarge = displayLarge.rounded(FontWeight.Medium),
        displayMedium = displayMedium.rounded(FontWeight.Medium),
        displaySmall = displaySmall.rounded(FontWeight.Medium),
        headlineLarge = headlineLarge.rounded(FontWeight.Medium),
        headlineMedium = headlineMedium.rounded(FontWeight.Medium),
        headlineSmall = headlineSmall.rounded(FontWeight.Medium),
        titleLarge = titleLarge.rounded(FontWeight.Medium),
        titleMedium = titleMedium.rounded(FontWeight.Medium),
        titleSmall = titleSmall.rounded(FontWeight.SemiBold),
        bodyLarge = bodyLarge.plain(),
        bodyMedium = bodyMedium.plain(),
        bodySmall = bodySmall.plain(),
        labelLarge = labelLarge.rounded(FontWeight.Medium),
        labelMedium = labelMedium.rounded(FontWeight.Medium),
        labelSmall = labelSmall.rounded(FontWeight.Medium),
        displayLargeEmphasized = displayLargeEmphasized.rounded(FontWeight.Bold),
        displayMediumEmphasized = displayMediumEmphasized.rounded(FontWeight.Bold),
        displaySmallEmphasized = displaySmallEmphasized.rounded(FontWeight.Bold),
        headlineLargeEmphasized = headlineLargeEmphasized.rounded(FontWeight.Bold),
        headlineMediumEmphasized = headlineMediumEmphasized.rounded(FontWeight.Bold),
        headlineSmallEmphasized = headlineSmallEmphasized.rounded(FontWeight.Bold),
        titleLargeEmphasized = titleLargeEmphasized.rounded(FontWeight.Bold),
        titleMediumEmphasized = titleMediumEmphasized.rounded(FontWeight.Bold),
        titleSmallEmphasized = titleSmallEmphasized.rounded(FontWeight.Bold),
        bodyLargeEmphasized = bodyLargeEmphasized.plain(FontWeight.Medium),
        bodyMediumEmphasized = bodyMediumEmphasized.plain(FontWeight.Medium),
        bodySmallEmphasized = bodySmallEmphasized.plain(FontWeight.Medium),
        labelLargeEmphasized = labelLargeEmphasized.rounded(FontWeight.Bold),
        labelMediumEmphasized = labelMediumEmphasized.rounded(FontWeight.Bold),
        labelSmallEmphasized = labelSmallEmphasized.rounded(FontWeight.Bold),
    )
}
