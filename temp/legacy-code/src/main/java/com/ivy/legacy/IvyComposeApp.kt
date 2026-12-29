package com.ivy.legacy

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.ivy.domain.RootScreen

@Suppress("CompositionLocalAllowlist")
val LocalWalletCtx = staticCompositionLocalOf<IvyWalletCtx> { error("No LocalWalletCtx") }

@Composable
fun ivyWalletCtx(): IvyWalletCtx = LocalWalletCtx.current

@Composable
fun rootScreen(): RootScreen = LocalContext.current.findRootScreen()

/** Dialogs and bottom sheets wrap the activity in their own context. */
private tailrec fun Context.findRootScreen(): RootScreen = when (this) {
    is RootScreen -> this
    is ContextWrapper -> baseContext.findRootScreen()
    else -> error("No RootScreen in this context")
}
