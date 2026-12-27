@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit.frame

import android.annotation.SuppressLint
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.ivy.ui.time.hourSeparator
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** The clock of the kit, which can't see LocalTimeProvider of old-design. KitShot gives 24 December 2026, 17.20. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalKitNow = staticCompositionLocalOf<() -> LocalDateTime> { { LocalDateTime.now() } }

/** Now; today = `kitNow().toLocalDate()`. Never `LocalDate.now()` in the kit. */
@Composable
@ReadOnlyComposable
fun kitNow(): LocalDateTime = LocalKitNow.current()

/** The setting of the phone. A snapshot has 24 hours. */
@Composable
@ReadOnlyComposable
fun kitIs24Hours(): Boolean = LocalInspectionMode.current || DateFormat.is24HourFormat(LocalContext.current)

/** "17.20", or "5:20 PM" on a phone with 12 hours: the same as TimeFormatter of 2.0. */
@Composable
@ReadOnlyComposable
fun kitTime(time: LocalTime): String {
    val locale = kitLocale()
    val pattern = if (kitIs24Hours()) "HH${hourSeparator(locale)}mm" else "h:mm a"
    return time.format(DateTimeFormatter.ofPattern(pattern, locale))
}
