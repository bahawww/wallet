package com.ivy.transaction

import androidx.annotation.DrawableRes
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.legacy.ui.kit.categoryTile
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitShadow
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.ShadowLayerRoom
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.kitPressScale
import com.ivy.ui.kit.css
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.kitCurrencyName
import com.ivy.ui.kit.frame.rememberKitFlyState
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.frame.sharedFlyOverlay
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitInners
import com.ivy.ui.kit.kitShadowLayer
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.motion.LocalScreenVisibilityScope
import java.time.ZoneId
import java.util.UUID
import kotlin.math.roundToInt

private val Big = 92.dp
private val BigShape = RoundedCornerShape(26.dp)
private val TileSpace = 18.dp
private const val IconPart = .55f
private const val Tilt = -5f
private val TileInk = Color(0xFF141418) // kit-ok: the shadow of layar/transaksi 1
private val LightTile = KitShadow(
    drops = listOf(css(1, 2, 0, TileInk, .12f), css(16, 24, -8, TileInk, .30f)),
    inners = listOf(css(1, 0, 0, Color.White, .28f)) // kit-ok: layar 1
)
private val DarkTile = KitShadow(drops = listOf(css(16, 24, -8, Color.Black, .70f))) // kit-ok: layar 1
private val InnerLine = .5.dp
private const val InnerLineAlpha = .10f
private const val Gloss = .16f
private const val GlossEnd = .55f

private val LabelWidth = 34.dp
private val LabelHeight = 28.dp
private val LabelShape = RoundedCornerShape(10.dp)
private val LabelRight = 9.dp
private val LabelBottom = 7.dp
private const val LabelRest = .7f
private const val DaySize = 14
private const val NameSize = 17
private const val TextHeight = 1.3f
private const val DaySpacing = -.017f
private const val NameSpacing = -.02f
private const val DayFixedPart = .6f
private const val LabelDelay = KitTime.Fly * 45 / 100

private val NumberTop = 14.dp
private val NumberSide = 30.dp
private val NameOverlap = 4.dp
private val NameHeight = 44.dp
private val NameSide = 26.dp
private val NameBottom = 16.dp
private val PencilSize = 16.dp

private val NumberWidth = 180.dp
private val NumberHeight = 40.dp
private val NameWidth = 140.dp
private val RowHeight = 54.dp
private val LeftWidth = 64.dp
private val RightWidth = 88.dp
private val LineHeight = 11.dp
private const val SkeletonRows = 5

/** The tile of a transaction, as in every list. */
internal fun EditTransactionViewState.tile(): TileUi.Icon = if (transactionType == TransactionType.TRANSFER) {
    TileUi.Icon(R.drawable.kit_cat_transfer)
} else {
    categoryTile(category?.let { it.icon?.id ?: "kit_cat_tag" }, title) as TileUi.Icon
}

/** The big tile, the amount and the name. */
@Composable
internal fun DetailHead(
    id: UUID?,
    state: EditTransactionViewState,
    onAmount: () -> Unit,
    onName: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        val at = state.dateTime ?: state.dueDate
        val day = at?.atZone(ZoneId.systemDefault())?.dayOfMonth ?: kitNow().dayOfMonth
        BigTile(id, state.tile().res, day)
        Amount(state, onAmount)
        Name(state.shownName(), onName)
    }
}

/** Upright while it flies from a list, tilted once it has landed. Neither is read aloud. */
@Composable
private fun BigTile(id: UUID?, @DrawableRes icon: Int, day: Int) {
    val visibility = LocalScreenVisibilityScope.current
    val rest = remember { mutableFloatStateOf(1f) }
    val tilt: State<Float> = visibility?.transition?.animateFloat(
        transitionSpec = { kitTween(KitTime.Fly) },
        label = "tilt"
    ) { if (it == EnterExitState.Visible) 1f else 0f } ?: rest
    // The day comes after the tile has almost landed, and leaves first
    val label: State<Float> = visibility?.transition?.animateFloat(
        transitionSpec = {
            if (targetState == EnterExitState.Visible) {
                kitTween(KitTime.Fly - LabelDelay, LabelDelay)
            } else {
                kitFade(KitTime.TabOut)
            }
        },
        label = "day"
    ) { if (it == EnterExitState.Visible) 1f else 0f } ?: rest
    val flyState = rememberKitFlyState()
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = TileSpace)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(Big)) {
            TileFace(
                icon = icon,
                modifier = Modifier
                    .sharedFly(id?.let { "tx-$it" }, state = flyState)
                    .graphicsLayer { rotationZ = Tilt * tilt.value }
            )
            DayLabel(
                day = day,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = LabelRight, y = LabelBottom)
                    .sharedFlyOverlay(state = flyState, enabled = id != null)
                    .kitShadowLayer(ShadowLayerRoom) {
                        val shown = label.value
                        alpha = shown
                        scaleX = LabelRest + (1f - LabelRest) * shown
                        scaleY = LabelRest + (1f - LabelRest) * shown
                    }
            )
        }
    }
}

@Composable
private fun TileFace(@DrawableRes icon: Int, modifier: Modifier = Modifier) {
    val colors = Kit.colors
    val shadow = if (colors.isDark) DarkTile else LightTile
    val line = if (colors.isDark) Color.Transparent else Color.Black.copy(alpha = InnerLineAlpha) // kit-ok: layar 1
    val gloss = Brush.verticalGradient(
        0f to Color.White.copy(alpha = Gloss), // kit-ok: layar 1
        GlossEnd to Color.Transparent // kit-ok: layar 1
    )
    Box(
        modifier
            .size(Big)
            .kitDrops(shadow, BigShape)
            .background(colors.tb, BigShape)
            .background(gloss, BigShape)
            .kitInners(shadow, BigShape)
            .border(InnerLine, line, BigShape),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(Big * IconPart),
            colorFilter = ColorFilter.tint(colors.on)
        )
    }
}

@Composable
private fun DayLabel(day: Int, modifier: Modifier = Modifier) {
    val type = Kit.type
    Box(
        modifier
            .defaultMinSize(LabelWidth, LabelHeight)
            .kitDrops(Kit.shadow.soft, LabelShape)
            .background(Kit.colors.paper, LabelShape)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = day.toString(),
            style = type.style(DaySize, dayScale(type.k), TextHeight, FontWeight.SemiBold, DaySpacing) // kit-ok: 1
                .copy(color = Kit.colors.on)
        )
    }
}

/** The day follows the font size of the phone by less than half. */
private fun dayScale(k: Float): Float = DayFixedPart + (1f - DayFixedPart) * k

/** The line of the big number, see BigNumber. */
@Composable
private fun numberLine(): Dp {
    val hero = Kit.type.hero
    return with(LocalDensity.current) { (hero.fontSize.toPx() * hero.lineHeight.value).roundToInt().toDp() }
}

/** The node is measured whole and takes only [height]. */
private fun Modifier.takes(height: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, height.roundToPx()) { placeable.place(0, 0) }
}

@Composable
private fun Amount(state: EditTransactionViewState, onClick: () -> Unit) {
    val amount = spokenMoney(kitAmount(state.amount, state.currency, kitLocale()))
    val currency = kitCurrencyName(state.currency).replaceFirstChar { it.lowercase() }
    val description = stringResource(R.string.k3_transaction_edit_amount, "$amount $currency")
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxWidth()
            // Its label is empty, the name stands where that would be
            .takes(NumberTop + numberLine() - NameOverlap)
            .kitPressScale(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description }
    ) {
        BigNumber(
            value = state.amount,
            label = "",
            modifier = Modifier.padding(horizontal = NumberSide),
            currency = state.currency,
            unit = BigUnit.Symbol,
            sign = KitSign.None,
            isIncome = state.transactionType == TransactionType.INCOME,
            top = NumberTop,
            bottom = 0.dp,
            end = { Pencil(Modifier.offset(x = NumberSide)) }
        )
    }
}

@Composable
private fun Name(name: String, onClick: () -> Unit) {
    val description = stringResource(R.string.k3_common_a11y_edit_name, name)
    val interaction = remember { MutableInteractionSource() }
    val type = Kit.type
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = NameBottom)
            .heightIn(min = NameHeight)
            .kitPressScale(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = name,
            modifier = Modifier.padding(horizontal = NameSide),
            style = type.style(NameSize, type.k, TextHeight, FontWeight.SemiBold, NameSpacing) // kit-ok: 3
                .copy(color = Kit.colors.on, textAlign = TextAlign.Center)
        )
        Pencil(Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
private fun Pencil(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.kit_b_edit),
        contentDescription = null,
        modifier = modifier.size(PencilSize),
        colorFilter = ColorFilter.tint(Kit.colors.on4)
    )
}

/** The same for every type: the tile, the number, the name and five rows. */
@Composable
internal fun DetailSkeleton() {
    val line = numberLine()
    Skeleton {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = TileSpace),
            contentAlignment = Alignment.Center
        ) {
            SkeletonBox(Big, Big, radius = 26.dp)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(NumberTop + line - NameOverlap),
            contentAlignment = Alignment.BottomCenter
        ) {
            SkeletonBox(NumberWidth, NumberHeight, radius = 8.dp)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(bottom = NameBottom)
                .height(NameHeight),
            contentAlignment = Alignment.Center
        ) {
            SkeletonBox(NameWidth, 16.dp, radius = 8.dp)
        }
        repeat(SkeletonRows) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(RowHeight),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeletonBox(LeftWidth, LineHeight)
                SkeletonBox(RightWidth, LineHeight)
            }
        }
    }
}
