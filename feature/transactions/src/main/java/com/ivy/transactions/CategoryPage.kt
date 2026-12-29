package com.ivy.transactions

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.legacy.ui.kit.categoryTile
import com.ivy.navigation.EditCategoryScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.isPaneSelected
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitShadow
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.txDays
import com.ivy.ui.kit.css
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitEmpty
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.PageAdd
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.input.periodName
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitInners
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.TxPlace

private val TileSize = 92.dp
private val TileRadius = 26.dp
private const val TileTurn = -5f
private val TileIcon = 44.dp
private val TileGap = 18.dp
private val NumberBottom = 28.dp
private val PartsUp = 6.dp
private const val PartSize = 17
private const val PartLine = 1.3f
private const val PartSpacing = -.025f
private const val ShineAlpha = .16f
private const val ShineEnd = .55f

/** The block of the number is as wide as this while it loads. */
private const val LoadingWidth = "1.000.000"

private val TileInk = Color(0xFF141418) // kit-ok: the shadow of the big tile, layar/satu-kategori.md

private val LightShadow = KitShadow(
    drops = listOf(css(1, 2, 0, TileInk, .12f), css(16, 24, -8, TileInk, .3f)),
    inners = listOf(
        css(1, 0, 0, Color.White, .28f), // kit-ok: the light on the upper edge
        Shadow(radius = 0.dp, color = Color.Black.copy(alpha = .1f), spread = .5.dp), // kit-ok: the hairline around
    ),
)

private val DarkShadow = KitShadow(
    drops = listOf(css(16, 24, -8, Color.Black, .7f)), // kit-ok: the shadow in the dark
    inners = LightShadow.inners,
)

@Composable
internal fun CategoryPage(
    state: TransactionsState,
    actions: PageActions,
    sheets: PageSheetState,
    toasts: PageToasts,
) {
    val content = state.category ?: return
    val title = when (content.kind) {
        CategoryKind.Normal -> content.name.orEmpty()
        CategoryKind.Unspecified -> stringResource(R.string.k3_common_no_category)
        CategoryKind.Transfer -> stringResource(R.string.k3_common_transfer)
    }
    val period = periodName(state.period, state.startDay, kitNow().toLocalDate(), kitLocale())
    val openPeriod = { sheets.openPeriod(state, actions.onEvent) }
    val id = state.screen.categoryId
    AddWith(content, state, actions)

    KitPage(
        bar = {
            KitBar(
                title = period,
                onBack = actions.onBack,
                mini = content.total?.let { money(it) },
                onTitle = openPeriod,
                right = {
                    if (content.kind == CategoryKind.Normal && id != null) {
                        BarIcon(
                            R.drawable.kit_b_edit,
                            stringResource(R.string.k3_common_edit_category),
                            onClick = { actions.onOpen(EditCategoryScreen(id, content.type, name = null)) },
                        )
                    }
                },
            )
        }
    ) {
        item(key = "tile") {
            BigTile(
                icon = content.tileIcon(),
                fly = when (content.kind) {
                    CategoryKind.Normal -> "kt-$id"
                    CategoryKind.Unspecified -> "kt-none"
                    CategoryKind.Transfer -> "kt-transfer"
                },
            )
        }
        item(key = "number") { Numbers(content, title) }
        if (state.isLoading) {
            categorySkeleton()
        } else {
            schedule(state, actions, sheets, toasts, hasAccount = true)
            txDays(
                days = state.history,
                onClick = { actions.onOpen(EditTransactionScreen(it.id, it.type)) },
                actions = { actions.txMenu(it) },
                place = if (content.kind == CategoryKind.Transfer) TxPlace.Anywhere else TxPlace.Category,
                selected = { tx ->
                    isPaneSelected { it is EditTransactionScreen && it.initialTransactionId == tx.id }
                },
            )
            empty(state)
        }
    }
}

private fun LazyListScope.empty(state: TransactionsState) {
    if (state.history.isNotEmpty() || state.late.isNotEmpty() || state.next.isNotEmpty()) return
    item(key = "empty") { KitEmpty(stringResource(R.string.k3_common_no_transactions)) }
}

/** + of this page starts with its category, and with its type. */
@Composable
private fun AddWith(content: CategoryContent, state: TransactionsState, actions: PageActions) {
    PageAdd {
        actions.onOpen(
            EditTransactionScreen(
                initialTransactionId = null,
                type = content.type,
                categoryId = state.screen.categoryId.takeIf { content.kind == CategoryKind.Normal },
            )
        )
    }
}

private fun CategoryContent.tileIcon(): Int = when (kind) {
    CategoryKind.Normal -> (categoryTile(icon ?: DefaultIcon) as TileUi.Icon).res
    CategoryKind.Unspecified -> R.drawable.kit_cat_question
    CategoryKind.Transfer -> R.drawable.kit_cat_transfer
}

/** The icon of a category without one. */
private const val DefaultIcon = "kit_cat_tag"

@Composable
private fun BigTile(icon: Int, fly: String) {
    val shape = RoundedCornerShape(TileRadius)
    val shadow = if (Kit.colors.isDark) DarkShadow else LightShadow
    val shine = Brush.verticalGradient(
        0f to Color.White.copy(alpha = ShineAlpha), // kit-ok: the shine of the big tile
        ShineEnd to Color.White.copy(alpha = 0f), // kit-ok: fades out
    )
    Box(Modifier.fillMaxWidth().padding(vertical = TileGap), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .sharedFly(fly)
                .size(TileSize)
                .graphicsLayer { rotationZ = TileTurn }
                .kitDrops(shadow, shape)
                .clip(shape)
                .background(Kit.colors.tb)
                .background(shine)
                .kitInners(shadow, shape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(TileIcon),
                colorFilter = ColorFilter.tint(Kit.colors.on),
            )
        }
    }
}

/** The total, and both sides of it when the category has both. */
@Composable
private fun Numbers(content: CategoryContent, title: String) {
    val hasParts = content.income > 0 && content.expense > 0
    val total = content.total
    Column {
        BigNumber(
            value = total,
            label = title,
            isIncome = content.type == TransactionType.INCOME,
            sign = KitSign.Minus,
            top = 0.dp,
            bottom = if (hasParts) NumberBottom - PartsUp else NumberBottom,
            loadingText = LoadingWidth,
            isLabelLoading = total == null,
        )
        if (hasParts) {
            // Its 6 below lie within the 30 above what follows, as in the design
            Row(Modifier.fillMaxWidth()) {
                Part(
                    label = stringResource(R.string.k3_common_income),
                    value = money(content.income, LocalBaseCurrency.current, KitSign.None, isIncome = true),
                    modifier = Modifier.weight(1f),
                )
                Part(
                    label = stringResource(R.string.k3_common_expense),
                    value = money(content.expense, LocalBaseCurrency.current, KitSign.None),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** A size of its own in the design. */
@Composable
private fun partStyle(): TextStyle = Kit.type.style(
    size = PartSize,
    scale = Kit.type.kb,
    lineHeight = PartLine, // kit-ok: for Kit.type.style
    weight = FontWeight.SemiBold, // kit-ok: for Kit.type.style
    spacing = PartSpacing,
    tabular = true,
)

@Composable
private fun Part(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(
            text = label,
            style = Kit.type.meta.copy(color = Kit.colors.on2, textAlign = TextAlign.Center),
            maxLines = 1,
        )
        BasicText(
            text = value,
            style = partStyle().copy(color = Kit.colors.on),
            maxLines = 1,
        )
    }
}
