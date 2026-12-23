package com.ivy.ui.motion

import androidx.compose.ui.graphics.TransformOrigin

private const val Middle = 0.5f

/** For content that grows from the side where the line starts. */
fun startOrigin(rtl: Boolean): TransformOrigin = TransformOrigin(if (rtl) 1f else 0f, Middle)
