package com.ivy.design.system

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.runtime.Composable
import com.ivy.ui.kit.KitTheme
import com.ivy.ui.kit.kitColorScheme
import com.ivy.ui.motion.WalletMotion

/** What little of Material the system draws takes the colors of the kit. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IvyMaterial3Theme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialExpressiveTheme(
        colorScheme = kitColorScheme(dark),
        motionScheme = WalletMotion,
        typography = WalletTypography,
        content = { KitTheme(dark, content) },
    )
}
