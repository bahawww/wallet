package com.ivy.design.system

import androidx.compose.runtime.compositionLocalOf

/** Stands for an amount that the user hides. */
const val HiddenAmount = "\u2022\u2022\u2022\u2022"

/** True where the user hides the balance, because the amounts of a list give it away. */
val LocalAmountsHidden = compositionLocalOf { false }
