package com.ivy.design.api

import androidx.compose.runtime.compositionLocalOf
import com.ivy.base.time.TimeConverter

@Suppress("CompositionLocalAllowlist")
val LocalTimeConverter = compositionLocalOf<TimeConverter> { error("No LocalTimeConverter") }
