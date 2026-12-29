package com.ivy.ui.kit.frame

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitDialogColors

private val TwoColumnWidth = 840.dp
private val TwoColumnHeight = 584.dp
private val OneColumnWidth = 480.dp
private val OneColumnHeight = 760.dp

/** Least space around a dialog, both sides together. */
private val TwoColumnMargin = 96.dp
private val OneColumnMargin = 48.dp
private val DialogShape = RoundedCornerShape(30.dp)

private fun dialogWidth(screen: DpSize, isFull: Boolean, isTwoColumn: Boolean): Dp = when {
    isFull -> screen.width
    isTwoColumn -> min(TwoColumnWidth, screen.width - TwoColumnMargin)
    else -> min(OneColumnWidth, screen.width - OneColumnMargin)
}

private fun dialogHeight(
    screen: DpSize,
    table: KitFold?,
    isFull: Boolean,
    isTwoColumn: Boolean,
    tableForm: Boolean,
): Dp = when {
    table != null && !tableForm -> screen.height - table.end
    isFull -> screen.height
    isTwoColumn -> min(TwoColumnHeight, screen.height - TwoColumnMargin)
    else -> min(OneColumnHeight, screen.height - OneColumnMargin)
}

/** The edge of a dialog and a sheet on a wide window, only dark. */
internal val DialogEdge = Color(0x17FFFFFF)

/**
 * A form above the panes, in the middle of the window, with the scrim over the rail too. In a window lower than 480
 * it is the whole window. [isTwoColumn]: the keys stand in a column of their own at the right. [onDismiss] = back.
 */
@Composable
fun KitDialog(
    isTwoColumn: Boolean,
    onDismiss: () -> Unit,
    tableForm: Boolean = false,
    content: @Composable () -> Unit,
) {
    KitLayer(KitLayerKind.Dialog, onDismiss) {
        val screen = kitScreenSize()
        val table = kitTable(LocalKitFold.current)
        val isFull = kitIsLow(screen) || tableForm
        val width = dialogWidth(screen, isFull, isTwoColumn)
        val height = dialogHeight(screen, table, isFull, isTwoColumn, tableForm)
        val motion = LocalKitLayer.current
        val base = Kit.colors
        val colors = remember(base, isFull) { if (isFull) base else base.inDialog() }
        val shape = if (isFull) RectangleShape else DialogShape
        val place = if (table != null && !tableForm) Alignment.BottomCenter else Alignment.Center
        Box(Modifier.fillMaxSize().imePadding(), place) {
            Box(
                Modifier
                    .size(width, height)
                    .graphicsLayer {
                        val there = motion.progress.value
                        val scale = if (motion.isLeaving) .97f + .03f * there else .94f + .06f * there
                        scaleX = scale
                        scaleY = scale
                        alpha = there
                    }
                    .clip(shape)
                    .background(colors.bg)
                    // A tap on the dialog is not a tap on the scrim
                    .pointerInput(Unit) { detectTapGestures { } }
                    .then(if (colors.isDark && !isFull) Modifier.border(1.dp, DialogEdge, shape) else Modifier)
            ) {
                KitPaneWindow(
                    side = if (isFull) KitSide.Full else KitSide.Dialog,
                    isTwoColumn = isTwoColumn && !tableForm,
                    width = if (isTwoColumn && !tableForm) width / 2 else width,
                    height = height,
                ) {
                    CompositionLocalProvider(LocalKitTableForm provides tableForm) {
                        if (isFull) content() else KitDialogColors(content)
                    }
                }
            }
        }
    }
}
