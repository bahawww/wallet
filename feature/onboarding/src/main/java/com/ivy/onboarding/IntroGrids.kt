package com.ivy.onboarding

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight // kit-ok: w600 of intro.md
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize

private const val NarrowWidth = 380

/** Sizes of intro.md: normal and width 380 or less. */
private class GridSizes(
    val accountSide: Dp,
    val accountEnd: Dp,
    val boxWidth: Dp,
    val boxHeight: Dp,
    val boxRadius: Dp,
    val columns: Int,
    val rowGap: Dp,
    val tile: Dp,
    val tileRadius: Dp,
    val nameGap: Dp,
    val fade: Dp,
)

private val Wide = GridSizes(18.dp, 16.dp, 24.dp, 16.dp, 4.dp, 4, 14.dp, 54.dp, 16.dp, 7.dp, 44.dp)
private val Narrow = GridSizes(14.dp, 12.dp, 18.dp, 12.dp, 3.dp, 3, 2.dp, 48.dp, 14.dp, 4.dp, 22.dp)
private val ContentEnd = 30.dp
private val ButtonHeight = 56.dp
private val ButtonShape = RoundedCornerShape(18.dp)
private val ButtonGap = 8.dp
private val ColumnGap = 6.dp
private val CellPad = 2.dp
private const val IconPart = .55f

@Composable
private fun sizes(): GridSizes =
    if (LocalConfiguration.current.screenWidthDp <= NarrowWidth) Narrow else Wide

@Composable
internal fun AccountGrid(
    state: IntroState,
    onEvent: (OnboardingEvent) -> Unit,
    onSheet: (IntroSheet) -> Unit,
) {
    val sizes = sizes()
    // Tunai, BCA, GoPay, Dana darurat, then the others
    val accounts = state.accounts.filter { it.kind != null }.sortedBy { it.kind } +
        state.accounts.filter { it.kind == null }.sortedBy { it.orderNum }
    Faded(sizes.fade) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(ButtonGap),
            verticalArrangement = Arrangement.spacedBy(ButtonGap),
            contentPadding = PaddingValues(start = KitSize.Side, end = KitSize.Side, bottom = ContentEnd),
        ) {
            items(accounts, key = { it.key }) { account ->
                AccountButton(
                    account = account,
                    sizes = sizes,
                    onClick = {
                        if (account.isUsed) {
                            onSheet(IntroSheet.Balance(account.key))
                        } else {
                            onEvent(OnboardingEvent.ToggleAccount(account.key))
                        }
                    },
                    onHold = {
                        if (account.kind == null) {
                            onEvent(OnboardingEvent.OtherAccount(account.id))
                        } else {
                            onEvent(OnboardingEvent.PickAccount(account.key))
                            onSheet(IntroSheet.Balance(account.key))
                        }
                    },
                )
            }
            items(listOf(OtherKey), key = { it }) { OtherButton { onEvent(OnboardingEvent.OtherAccount(null)) } }
        }
    }
}

private const val OtherKey = "other"

@Suppress("MagicNumber") // sizes of intro.md
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountButton(
    account: IntroAccount,
    sizes: GridSizes,
    onClick: () -> Unit,
    onHold: () -> Unit,
) {
    val colors = Kit.colors
    val type = Kit.type
    val isLarge = type.k >= 1.5f
    val scale = if (sizes === Narrow) type.kb else type.k
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ButtonHeight)
            .background(if (account.isPicked) colors.pri else colors.sf, ButtonShape)
            .combinedClickable(role = Role.Checkbox, onLongClick = onHold, onClick = onClick)
            .semantics { toggleableState = ToggleableState(account.isPicked) }
            .padding(start = sizes.accountSide, end = sizes.accountEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = account.name,
            style = type.style(16, scale, 1.25f, FontWeight.SemiBold, -.02f) // kit-ok: 16 of intro.md
                .copy(color = if (account.isPicked) colors.onpri else colors.on),
            maxLines = if (isLarge) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(ButtonGap))
        Box(
            Modifier
                .size(sizes.boxWidth, sizes.boxHeight)
                .background(Color(account.color), RoundedCornerShape(sizes.boxRadius))
        )
    }
}

@Suppress("MagicNumber") // sizes of intro.md
@Composable
private fun OtherButton(onClick: () -> Unit) {
    val colors = Kit.colors
    val type = Kit.type
    val scale = if (sizes() === Narrow) type.kb else type.k
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ButtonHeight)
            .background(colors.sf, ButtonShape)
            .combinedClickable(role = Role.Button, onClick = onClick)
            .padding(start = sizes().accountSide, end = sizes().accountEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = stringResource(R.string.k3_intro_other_account),
            style = type.style(16, scale, 1.25f, FontWeight.SemiBold, -.02f) // kit-ok: 16 of intro.md
                .copy(color = colors.on),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Glyph(R.drawable.kit_plus, 20.dp, colors.on2)
    }
}

@Composable
private fun Glyph(res: Int, size: Dp, tint: Color) {
    androidx.compose.foundation.Image(
        painter = painterResource(res),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = Modifier.size(size),
    )
}

@Composable
internal fun CategoryGrid(
    state: IntroState,
    onEvent: (OnboardingEvent) -> Unit,
    onSheet: (IntroSheet) -> Unit,
) {
    val sizes = sizes()
    val context = LocalContext.current
    val used = stringResource(R.string.k3_intro_in_use)
    val overlay = com.ivy.ui.kit.frame.LocalKitOverlay.current
    Faded(sizes.fade) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(sizes.columns),
            horizontalArrangement = Arrangement.spacedBy(ColumnGap),
            verticalArrangement = Arrangement.spacedBy(sizes.rowGap),
            contentPadding = PaddingValues(start = KitSize.Side, end = KitSize.Side, bottom = ContentEnd),
        ) {
            items(state.categories, key = { it.key }) { category ->
                CategoryTile(
                    name = category.name,
                    icon = kitIconOf(category.icon)?.res ?: R.drawable.kit_cat_question,
                    isPicked = category.isPicked,
                    sizes = sizes,
                    onClick = {
                        if (category.isUsed) {
                            overlay.show(com.ivy.ui.kit.frame.KitToast(used))
                        } else {
                            onEvent(OnboardingEvent.ToggleCategory(category.key))
                        }
                    },
                    onHold = { onSheet(IntroSheet.EditCategory(category.key)) },
                )
            }
            items(listOf(OtherKey), key = { it }) {
                CategoryTile(
                    name = context.getString(R.string.k3_common_more),
                    icon = R.drawable.kit_plus,
                    isPicked = false,
                    sizes = sizes,
                    onClick = { onSheet(IntroSheet.EditCategory(null)) },
                    onHold = null,
                )
            }
        }
    }
}

@Suppress("MagicNumber") // sizes of intro.md
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryTile(
    name: String,
    icon: Int,
    isPicked: Boolean,
    sizes: GridSizes,
    onClick: () -> Unit,
    onHold: (() -> Unit)?,
) {
    val colors = Kit.colors
    val type = Kit.type
    Column(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                role = if (onHold == null) Role.Button else Role.Checkbox,
                indication = null,
                interactionSource = null,
                onLongClick = onHold,
                onClick = onClick,
            )
            .padding(vertical = CellPad)
            .then(
                if (onHold == null) Modifier else Modifier.semantics { toggleableState = ToggleableState(isPicked) }
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(sizes.tile)
                .background(if (isPicked) colors.pri else colors.tb, RoundedCornerShape(sizes.tileRadius)),
            contentAlignment = Alignment.Center,
        ) {
            Glyph(icon, sizes.tile * IconPart, if (isPicked) colors.onpri else colors.on2)
        }
        Spacer(Modifier.height(sizes.nameGap))
        BasicText(
            text = name,
            style = type.style(13.5f, type.k, 1.3f, FontWeight.SemiBold, -.015f) // kit-ok: 13.5 of intro.md
                .copy(color = if (isPicked) colors.on else colors.on2, textAlign = TextAlign.Center),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The list fades into the page above the button. */
@Composable
private fun Faded(fade: Dp, list: @Composable () -> Unit) {
    val bg = Kit.colors.bg
    Box(Modifier.fillMaxSize()) {
        list()
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(fade)
                .background(Brush.verticalGradient(listOf(bg.copy(alpha = 0f), bg)))
        )
    }
}
