package com.ivy.design.api.systems

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.design.api.IvyDesign
import com.ivy.design.l0_system.IvyColors
import com.ivy.design.l0_system.IvyShapes
import com.ivy.design.l0_system.IvyTypography
import com.ivy.design.system.WalletTypography
import com.ivy.design.system.income
import com.ivy.design.system.incomeContainer
import com.ivy.design.system.ivyColorScheme
import com.ivy.design.system.warning
import com.ivy.design.system.warningContainer

/** Serves the Material 3 theme through the old `UI.*` accessors. */
@Deprecated("Old design system. Use `:ivy-design` and Material3")
abstract class IvyWalletDesign : IvyDesign {
    @Deprecated("Old design system. Use `:ivy-design` and Material3")
    override fun typography(): IvyTypography {
        val material = WalletTypography
        return object : IvyTypography {
            override val h1 = material.displaySmall
            override val h2 = material.headlineMedium
            override val b1 = material.titleLarge
            override val b2 = material.bodyLarge
            override val c = material.labelMedium

            override val nH1 = h1.tabularNumbers()
            override val nH2 = h2.tabularNumbers()
            override val nB1 = b1.tabularNumbers()
            override val nB2 = b2.tabularNumbers()
            override val nC = c.tabularNumbers()
        }
    }

    private fun TextStyle.tabularNumbers() = copy(fontFeatureSettings = "tnum")

    @Deprecated("Old design system. Use `:ivy-design` and Material3")
    override fun colors(theme: Theme, isDarkModeEnabled: Boolean): IvyColors {
        val dark = when (theme) {
            Theme.LIGHT -> false
            Theme.DARK, Theme.AMOLED_DARK -> true
            Theme.AUTO -> isDarkModeEnabled
        }
        val scheme = ivyColorScheme(dark = dark, isTrueBlack = theme == Theme.AMOLED_DARK)
        return object : IvyColors {
            override val pure = scheme.surface
            override val pureInverse = scheme.onSurface
            override val gray = scheme.onSurfaceVariant
            override val medium = scheme.surfaceContainerHigh
            override val mediumInverse = scheme.inverseSurface

            override val primary = scheme.primary
            override val primary1 = scheme.primaryContainer

            override val green = scheme.income
            override val green1 = scheme.incomeContainer

            override val orange = scheme.warning
            override val orange1 = scheme.warningContainer

            override val red = scheme.error
            override val red1 = scheme.errorContainer
            override val red1Inverse = scheme.onErrorContainer

            override val isLight = !dark
        }
    }

    @Deprecated("Old design system. Use `:ivy-design` and Material3")
    override fun shapes(): IvyShapes {
        return object : IvyShapes() {
            override val r1 = RoundedCornerShape(28.dp)
            override val r1Top = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            override val r1Bot = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)

            override val r2 = RoundedCornerShape(28.dp)
            override val r2Top = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            override val r2Bot = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)

            override val r3 = RoundedCornerShape(16.dp)
            override val r3Top = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            override val r3Bot = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)

            override val r4 = RoundedCornerShape(12.dp)
            override val r4Top = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
            override val r4Bot = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
        }
    }
}
