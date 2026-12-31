package com.ivy.ui.kit.benda

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize

/** Computed touch targets inside the wallet pocket, in layout-start coordinates (mirrored by placeRelative in RTL). */
data class PocketHitZones(
    val frontBottomPx: Int,
    val leftRect: IntRect?,
    val rightRect: IntRect?,
    val leftTextOffset: IntOffset,
    val rightTextOffset: IntOffset,
)

/**
 * Splits the pocket height so:
 * - each visible label+amount keeps a touch box of its own width + [marginXPx] on each side and at least [minHeightPx],
 * - the empty gap between the two labels stays inert,
 * - the notch and empty upper leather down to a little above the labels belong to the front card.
 */
@Suppress("LongParameterList")
fun computePocketHitZones(
    pocketWidthPx: Int,
    pocketHeightPx: Int,
    edgePadPx: Int,
    floorPx: Int,
    marginXPx: Int,
    marginYPx: Int,
    minHeightPx: Int,
    leftContent: IntSize?,
    rightContent: IntSize?,
): PocketHitZones {
    fun verticalBounds(contentH: Int): Pair<Int, Int> {
        val textBottom = pocketHeightPx - floorPx
        val textTop = textBottom - contentH
        val rawTop = textTop - marginYPx
        val rawBottom = (textBottom + marginYPx).coerceAtMost(pocketHeightPx)
        val needed = (minHeightPx - (rawBottom - rawTop)).coerceAtLeast(0)
        val top = (rawTop - needed).coerceAtLeast(0)
        val bottom = (rawBottom + (needed - (rawTop - top))).coerceAtMost(pocketHeightPx)
        return top to bottom
    }

    var leftStart = 0
    var leftEnd = 0
    var leftY = 0 to 0
    if (leftContent != null) {
        leftStart = (edgePadPx - marginXPx).coerceAtLeast(0)
        leftEnd = (edgePadPx + leftContent.width + marginXPx).coerceAtMost(pocketWidthPx)
        leftY = verticalBounds(leftContent.height)
    }

    var rightStart = 0
    var rightEnd = 0
    var rightY = 0 to 0
    if (rightContent != null) {
        rightEnd = (pocketWidthPx - edgePadPx + marginXPx).coerceAtMost(pocketWidthPx)
        rightStart = (pocketWidthPx - edgePadPx - rightContent.width - marginXPx).coerceAtLeast(0)
        rightY = verticalBounds(rightContent.height)
    }

    // At very large font scales on narrow phones, split any overlap at the midpoint between the two texts
    if (leftContent != null && rightContent != null && leftEnd > rightStart) {
        val leftTextEnd = edgePadPx + leftContent.width
        val rightTextStart = pocketWidthPx - edgePadPx - rightContent.width
        val midpoint = (leftTextEnd + rightTextStart) / 2
        leftEnd = midpoint.coerceIn(leftStart, pocketWidthPx)
        rightStart = midpoint.coerceIn(0, rightEnd)
    }

    val leftRect = leftContent?.let { IntRect(leftStart, leftY.first, leftEnd, leftY.second) }
    val rightRect = rightContent?.let { IntRect(rightStart, rightY.first, rightEnd, rightY.second) }
    val topOfLabels = listOfNotNull(leftRect?.top, rightRect?.top).minOrNull() ?: pocketHeightPx
    val leftTextOffset = leftContent?.let {
        IntOffset(
            x = edgePadPx - leftStart,
            y = (pocketHeightPx - floorPx - it.height) - leftY.first,
        )
    } ?: IntOffset.Zero
    val rightTextOffset = rightContent?.let {
        IntOffset(
            x = (pocketWidthPx - edgePadPx - it.width) - rightStart,
            y = (pocketHeightPx - floorPx - it.height) - rightY.first,
        )
    } ?: IntOffset.Zero

    return PocketHitZones(
        frontBottomPx = topOfLabels.coerceIn(0, pocketHeightPx),
        leftRect = leftRect,
        rightRect = rightRect,
        leftTextOffset = leftTextOffset,
        rightTextOffset = rightTextOffset,
    )
}
