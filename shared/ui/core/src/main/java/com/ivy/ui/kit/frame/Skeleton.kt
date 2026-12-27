package com.ivy.ui.kit.frame

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Shows [content] after 250 ms and lets it pulse, read once as "Memuat". In a snapshot at once and still. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    TODO("02 Skeleton")
}

/** One gray block, inside [Skeleton]. */
@Composable
fun SkeletonBox(width: Dp, height: Dp, modifier: Modifier = Modifier, radius: Dp = 6.dp) {
    TODO("02 Skeleton")
}

/** [hasTile] false = loan notes, prices. */
@Composable
fun SkeletonRows(count: Int, modifier: Modifier = Modifier, hasTile: Boolean = true, minHeight: Dp = 62.dp) {
    TODO("02 Skeleton")
}

/** A search or a filter without a result: "Nggak ketemu". A period without transactions is a plain line of the page itself. */
@Composable
fun KitEmpty(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    TODO("02 KitEmpty")
}

/** The content of a page could not load: stands in the place of its object. */
@Composable
fun KitFailed(title: String, text: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    TODO("02 KitEmpty")
}
