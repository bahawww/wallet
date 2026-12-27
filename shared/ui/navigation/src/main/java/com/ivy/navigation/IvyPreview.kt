package com.ivy.navigation

import androidx.compose.runtime.Composable
import com.ivy.design.system.IvyMaterial3Theme // kit-ok: preview of 2.0 screens, goes with them

@Composable
fun IvyPreview(
    dark: Boolean = false,
    content: @Composable () -> Unit,
) {
    NavigationRoot(navigation = Navigation()) {
        IvyMaterial3Theme(dark = dark, isTrueBlack = false, content = content)
    }
}
