package com.ivy.accounts

import androidx.compose.runtime.Composable
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.CardMetrics
import com.ivy.ui.kit.benda.rememberCardMetrics

@Composable
internal fun cardMetrics(isCompact: Boolean = false): CardMetrics =
    rememberCardMetrics(Kit.window.size.width, Kit.window.size.height, isCompact)
