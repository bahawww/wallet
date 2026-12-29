package com.ivy.ui.kit.frame

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/** A half-open hinge that separates the window (07). [Book] is vertical, [Table] is horizontal. */
enum class KitFoldAxis { Book, Table }

/** [start] and [end] are the hinge edges, in dp: x for a book, y for a table. */
@Stable
class KitFold(val axis: KitFoldAxis, val start: Dp, val end: Dp)

val LocalKitFold = staticCompositionLocalOf<KitFold?> { null }

/** True while a form fills a table-hinge window. */
internal val LocalKitTableForm = staticCompositionLocalOf { false }

/** A half smaller than this stays one ordinary pane. */
private val FoldHalfMin = 320.dp

/** Left half minus the rail, under this, the rail becomes the dock. */
private val FoldRailRoom = 360.dp

/** Where a book splits. [rail] is 0 when the left half uses the dock. [leftEnd] and [rightStart] are the hinge. */
class KitBook(val rail: Dp, val leftEnd: Dp, val rightStart: Dp, val usesDock: Boolean)

/** The book split, or null when the hinge does not take over the window. */
fun kitBook(window: DpSize, fold: KitFold?): KitBook? {
    val book = fold?.takeIf { it.axis == KitFoldAxis.Book }
    val half = if (book == null) 0.dp else min(book.start, window.width - book.end)
    if (book == null || half < FoldHalfMin) return null
    val usesDock = book.start - RailWidth < FoldRailRoom
    val rail = if (usesDock) 0.dp else RailWidth
    return KitBook(rail, book.start, book.end, usesDock)
}

/** Phone, rail, or two panes, with a separating book hinge in place of the width rules. */
fun kitFoldLayout(window: DpSize, fold: KitFold?): KitLayout =
    if (kitBook(window, fold) == null) kitLayout(window) else KitLayout.TwoPane

/** The layout of the window that is open now. */
@Composable
fun kitPaneLayout(): KitLayout = kitFoldLayout(kitScreenSize(), LocalKitFold.current)

/** The rail stands in for the dock. A book hinge that is too narrow for it keeps the dock. */
@Composable
fun kitUsesRail(): Boolean {
    val window = kitScreenSize()
    val book = kitBook(window, LocalKitFold.current)
    val wide = kitFoldLayout(window, LocalKitFold.current) != KitLayout.Phone
    return wide && book?.usesDock != true
}

/** A table hinge: the form fills the window and other sheets sit in the lower half. */
fun kitTable(fold: KitFold?): KitFold? = fold?.takeIf { it.axis == KitFoldAxis.Table }

/** The hinge of this activity, or null in a preview, a screenshot, or a flat window. */
@Composable
fun rememberKitFold(): KitFold? {
    val activity = LocalContext.current.findActivity() ?: return null
    val density = LocalDensity.current
    var fold by remember { mutableStateOf<KitFold?>(null) }
    LaunchedEffect(activity, density) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { info ->
            val feature = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull { feature ->
                feature.isSeparating && feature.state == FoldingFeature.State.HALF_OPENED
            }
            fold = feature?.let { open ->
                val vertical = open.orientation == FoldingFeature.Orientation.VERTICAL
                val axis = if (vertical) KitFoldAxis.Book else KitFoldAxis.Table
                val start = if (vertical) open.bounds.left else open.bounds.top
                val end = if (vertical) open.bounds.right else open.bounds.bottom
                with(density) { KitFold(axis, start.toDp(), end.toDp()) }
            }
        }
    }
    return fold
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
