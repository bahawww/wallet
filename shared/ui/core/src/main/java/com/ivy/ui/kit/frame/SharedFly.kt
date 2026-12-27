package com.ivy.ui.kit.frame

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The object flies between two pages that have the same [key] ("Kunci SharedFly" in 02-peta). Null, a snapshot, two panes: nothing. */
@Suppress("ModifierComposable")
@Composable
fun Modifier.sharedFly(key: String?): Modifier = this

/** The big number of Beranda and Akun: the same label and amount on both = it flies. For `BigNumber(flyKey)`. */
fun heroKey(label: String, amount: Double, currency: String): String = "hd-$label-$currency-$amount"
