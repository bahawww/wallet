package com.ivy.ui.component

import android.graphics.Paint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.ivy.design.system.cardEdge
import com.ivy.design.system.cardShadow
import com.ivy.design.system.floatingShadow

val CardRadius: Dp = 24.dp

/** The shape of a row in a card of [count] rows. */
fun groupedShape(index: Int, count: Int): Shape {
    val top = if (index == 0) CardRadius else 0.dp
    val bottom = if (index == count - 1) CardRadius else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
}

/** A card that is not made of rows. */
@Composable
fun WalletCard(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .cardBackground(),
        verticalArrangement = verticalArrangement,
        content = content
    )
}

/**
 * The part of a card behind one of its rows. A row can be alone in a lazy list, so each one draws its
 * own part of the edge and of the shadow, and together they look like one card.
 */
@Composable
fun Modifier.cardBackground(
    index: Int = 0,
    count: Int = 1,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
): Modifier {
    val edge = MaterialTheme.colorScheme.cardEdge
    val shadow = MaterialTheme.colorScheme.cardShadow
    return this
        .drawWithCache {
            val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = edge.toArgb()
            }
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color.toArgb()
            }
            val shadowPaint = Paint(cardPaint).apply {
                setShadowLayer(ShadowBlur.toPx(), 0f, ShadowOffset.toPx(), shadow.toArgb())
            }
            // The edge is a card below this one that is a little larger
            val paints = if (shadow.alpha > 0f) {
                listOf(shadowPaint to 0.dp, edgePaint to EdgeWidth, cardPaint to 0.dp)
            } else {
                listOf(cardPaint to 0.dp)
            }
            onDrawBehind {
                paints.forEach { (paint, outset) ->
                    drawCardPart(
                        isFirst = index == 0,
                        isLast = index == count - 1,
                        paint = paint,
                        outset = outset
                    )
                }
            }
        }
        .clip(groupedShape(index, count))
}

private fun DrawScope.drawCardPart(
    isFirst: Boolean,
    isLast: Boolean,
    paint: Paint,
    outset: Dp,
) {
    val reach = ShadowReach.toPx()
    val out = outset.toPx()
    val radius = CardRadius.toPx() + out
    clipRect(
        left = -reach,
        top = if (isFirst) -reach else 0f,
        right = size.width + reach,
        bottom = if (isLast) size.height + reach else size.height
    ) {
        // The rows above and below are part of the same card, so it goes on past this row
        drawContext.canvas.nativeCanvas.drawRoundRect(
            -out,
            if (isFirst) -out else -reach,
            size.width + out,
            if (isLast) size.height + out else size.height + reach,
            radius,
            radius,
            paint
        )
    }
}

private val EdgeWidth = 1.dp

// A CSS blur of 20 has the deviation of a shadow layer of 17
private val ShadowBlur = 17.dp
private val ShadowOffset = 6.dp
private val ShadowReach = 40.dp

/** For what floats above the content: the tabs, the add button and its menu. */
@Composable
fun Modifier.floatingShadow(shape: Shape): Modifier = dropShadow(
    shape = shape,
    shadow = Shadow(
        radius = 30.dp,
        color = MaterialTheme.colorScheme.floatingShadow,
        offset = DpOffset(x = 0.dp, y = 10.dp)
    )
)
