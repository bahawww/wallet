package com.ivy.transaction

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.zIndex
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.kit.categoryTile
import com.ivy.legacy.ui.kit.rememberAccountFace
import com.ivy.navigation.EditCategoryScreen
import com.ivy.ui.R
import com.ivy.ui.kit.frame.LocalKitPane
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.ShadowLayerRoom
import com.ivy.ui.kit.benda.CardMetrics
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.kit.kitShadowLayer
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.AccountUi
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.first

private val CategoryTile = 52.dp
private val CategoryRadius = RoundedCornerShape(15.dp)
private val StripSide = 18.dp
private val MinCell = 63.dp
private val NameSlack = 2.dp
private val MinStackedCell = 80.dp
private const val CellPart = .176f
private const val StackedCellPart = .24f
private const val StripHeight = 60
private const val StripPerFont = 17
private val StackedStrip = 85.dp
private val StripGap = 26.dp
private val StackedGap = 12.dp
private const val RestScale = .92f
private const val SelectMillis = 280
private const val ColorMillis = 200
private const val SwapMillis = 360
private const val SlotInMillis = 240
private val SwapSize = 44.dp
private val SwapIcon = 22.dp
private const val SkeletonTiles = 5

/** How the parts of the slot are measured. It is as high for all three types. */
private data class SlotSize(
    val strip: Dp,
    val gap: Dp,
    val card: Dp,
) {
    val height: Dp get() = strip + gap + card
}

@Composable
private fun slotSize(m: CardMetrics): SlotSize = SlotSize(
    strip = if (m.stacked) StackedStrip else (StripHeight + StripPerFont * m.k).dp,
    gap = if (m.stacked) StackedGap else StripGap,
    card = m.entryHeight
)

/** Below the number: the category and the account, or the two accounts of a transfer. */
@Composable
internal fun NewEntrySlot(
    state: EditTransactionViewState?,
    type: TransactionType,
    actions: NewEntryActions,
    modifier: Modifier = Modifier,
) {
    val size = slotSize(rememberEntryCardMetrics())
    val isTransfer = type == TransactionType.TRANSFER
    // Keep each type's last strip so an exiting strip does not swap its icons mid-fade
    val strips = remember { HashMap<TransactionType, Pair<ImmutableList<Category>, UUID?>>() }
    val lastStrip = remember { arrayOf(if (isTransfer) TransactionType.EXPENSE else type) }
    if (state != null && state.transactionType != TransactionType.TRANSFER) {
        strips[state.transactionType] = state.categories to state.category?.id?.value
    }
    if (!isTransfer) lastStrip[0] = type
    val lastStripType = lastStrip[0]

    Box(modifier.fillMaxWidth().height(size.height)) {
        if (state == null) {
            LoadingSlot(size, isTransfer)
            return@Box
        }
        TypeCrossfade(
            target = isTransfer,
            modifier = Modifier.fillMaxSize(),
            shadowRoom = ShadowLayerRoom,
        ) { transfer ->
            if (transfer) {
                TransferSlot(state, size, actions)
            } else {
                Column(Modifier.fillMaxWidth()) {
                    TypeCrossfade(
                        target = lastStripType,
                        modifier = Modifier.fillMaxWidth().height(size.strip),
                        shadowRoom = 0.dp,
                    ) { stripType ->
                        val (categories, selected) = strips[stripType]
                            ?: (state.categories to state.category?.id?.value)
                        CategoryStrip(
                            categories = categories,
                            selected = selected,
                            type = stripType,
                            actions = actions,
                            modifier = Modifier.height(size.strip)
                        )
                    }
                    Spacer(Modifier.height(size.gap))
                    AccountSlot(
                        state = state,
                        account = state.account,
                        side = AccountSide.Source,
                        isTransfer = false,
                        height = size.card,
                        actions = actions,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }
}

/** Crossfades slot content in the draw layer without recomposing the page per frame. */
@Composable
private fun <T> TypeCrossfade(
    target: T,
    modifier: Modifier = Modifier,
    shadowRoom: Dp = 0.dp,
    content: @Composable (T) -> Unit,
) {
    val calm = Kit.calm
    if (calm) {
        Box(modifier) { content(target) }
        return
    }
    val transition = updateTransition(targetState = target, label = "typeSlot")
    val items = remember { mutableStateListOf<T>() }
    if (target !in items) items.add(target)
    val current = transition.currentState
    val next = transition.targetState
    LaunchedEffect(current, next) {
        if (current == next) items.removeAll { it != next }
    }
    Box(modifier) {
        items.toList().forEach { item ->
            key(item) {
                val alpha = transition.animateFloat(
                    transitionSpec = {
                        if (targetState == item) {
                            tween(SlotInMillis, easing = KitCurve.Out) // kit-ok: ease-out of layar/transaksi-baru
                        } else {
                            tween(KitTime.TabOut, easing = KitCurve.Out) // kit-ok: ease-out of layar/transaksi-baru
                        }
                    },
                    label = "slotAlpha",
                ) { shown -> if (shown == item) 1f else 0f }
                val isTarget = item == next
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(if (isTarget) 1f else 0f)
                        .kitShadowLayer(shadowRoom) { this.alpha = alpha.value }
                        .then(
                            if (isTarget) {
                                Modifier
                            } else {
                                Modifier
                                    .clearAndSetSemantics { }
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                awaitPointerEvent(PointerEventPass.Initial)
                                                    .changes
                                                    .forEach { it.consume() }
                                            }
                                        }
                                    }
                            }
                        )
                ) {
                    content(item)
                }
            }
        }
    }
}

/** The card of one side, or the place of an account that does not exist yet. */
@Composable
private fun AccountSlot(
    state: EditTransactionViewState,
    account: Account?,
    side: AccountSide,
    isTransfer: Boolean,
    height: Dp,
    actions: NewEntryActions,
    modifier: Modifier = Modifier,
) {
    if (account == null) {
        NewAccountCard(height, modifier) { actions.addAccount(side) }
        return
    }
    val face = rememberAccountFace(account.toKit(state))
    val lead = if (isTransfer) {
        stringResource(if (side == AccountSide.Source) R.string.k3_common_from else R.string.k3_common_to)
    } else {
        null
    }
    val amount = face.amount.orEmpty()
    val description = when {
        !isTransfer -> stringResource(R.string.k3_common_pair, account.name, amount)
        side == AccountSide.Source -> stringResource(R.string.k3_entry_a11y_from, account.name, amount)
        else -> stringResource(R.string.k3_entry_a11y_to, account.name, amount)
    }
    EntryAccountCard(
        face = face,
        look = CardLook(
            lead = lead,
            height = height,
            opens = true,
            isSelected = false,
            description = description
        ),
        modifier = modifier,
        onClick = {
            actions.form.open(
                if (side == AccountSide.Source) NewEntrySheet.Account else NewEntrySheet.Destination
            )
            // Choosing an account keeps the keypad while there is no amount
            if (actions.numbers.value == 0.0) actions.form.keypad.isUp = true
        }
    )
}

/** An account without a filled balance is left out of the balances, its card says 0. */
internal fun Account.toKit(state: EditTransactionViewState): AccountUi {
    val balances = state.entry.balances
    return AccountUi(
        id = id,
        name = name,
        currency = currency ?: state.baseCurrency,
        color = color,
        icon = icon,
        balance = balances?.let { it[id] ?: 0.0 },
        converted = null,
        isInTotal = includeInBalance
    )
}

@Composable
private fun TransferSlot(
    state: EditTransactionViewState,
    size: SlotSize,
    actions: NewEntryActions,
    modifier: Modifier = Modifier,
) {
    val from = state.account
    val to = state.toAccount
    val shift = remember { Animatable(0f) }
    val before = remember { arrayOf<UUID?>(null, null) }
    LaunchedEffect(from?.id, to?.id) {
        val isSwap = before[0] != null && before[0] == to?.id && before[1] == from?.id
        before[0] = from?.id
        before[1] = to?.id
        if (isSwap) {
            shift.snapTo(1f)
            shift.animateTo(0f, kitTween(SwapMillis))
        }
    }
    // From the top of one card to the top of the other
    val distance = with(LocalDensity.current) { (size.height - size.card).toPx() }
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = size.height)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AccountSlot(
            state = state,
            account = from,
            side = AccountSide.Source,
            isTransfer = true,
            height = size.card,
            actions = actions,
            modifier = Modifier.graphicsLayer { translationY = shift.value * distance }
        )
        SwapButton(enabled = from != null && to != null) {
            to?.let { actions.onEvent(EditTransactionViewEvent.OnAccountChanged(it)) }
        }
        AccountSlot(
            state = state,
            account = to,
            side = AccountSide.Destination,
            isTransfer = true,
            height = size.card,
            actions = actions,
            modifier = Modifier.graphicsLayer { translationY = -shift.value * distance }
        )
    }
}

@Composable
private fun SwapButton(enabled: Boolean, onClick: () -> Unit) {
    val colors = Kit.colors
    val description = stringResource(R.string.k3_entry_swap)
    Box(
        modifier = Modifier
            .size(SwapSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.kit_swap),
            contentDescription = null,
            modifier = Modifier.size(SwapIcon),
            colorFilter = ColorFilter.tint(if (enabled) colors.on else colors.on3)
        )
    }
}

/** Blocks where the categories and the card come. */
@Composable
private fun LoadingSlot(size: SlotSize, isTransfer: Boolean, modifier: Modifier = Modifier) {
    val width = Kit.window.size.width - 40.dp
    val cell = cellWidth()
    Box(modifier.fillMaxWidth().height(size.height)) {
        Skeleton {
            if (isTransfer) {
                SkeletonBox(width, size.card, Modifier.padding(start = 20.dp), 15.dp)
                Box(
                    Modifier.fillMaxWidth().height(size.height - size.card - size.card),
                    contentAlignment = Alignment.Center
                ) {
                    SwapButton(enabled = false) {}
                }
                SkeletonBox(width, size.card, Modifier.padding(start = 20.dp), 15.dp)
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .wrapContentWidth(Alignment.Start, unbounded = true)
                        .height(size.strip)
                        .padding(start = StripSide)
                ) {
                    repeat(SkeletonTiles) {
                        Box(Modifier.width(cell), contentAlignment = Alignment.TopCenter) {
                            SkeletonBox(CategoryTile, CategoryTile, radius = 15.dp)
                        }
                    }
                }
                Spacer(Modifier.height(size.gap))
                SkeletonBox(width, size.card, Modifier.padding(start = 20.dp), 15.dp)
            }
        }
    }
}

private val LowCell = 76.dp

@Composable
private fun cellWidth(): Dp {
    val width = Kit.window.size.width
    // A phone on its side: the form of the left half has cells of its own
    val pane = LocalKitPane.current
    if (pane?.isTwoColumn == true) return LowCell
    return if (Kit.window.susun) {
        max(MinStackedCell, width * StackedCellPart)
    } else {
        max(MinCell, width * CellPart)
    }
}

@Composable
private fun CategoryStrip(
    categories: ImmutableList<Category>,
    selected: UUID?,
    type: TransactionType,
    actions: NewEntryActions,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    KeepVisible(list, categories.indexOfFirst { it.id.value == selected })
    val cell = cellWidth()
    val configuration = LocalViewConfiguration.current
    val held = remember(configuration) {
        object : ViewConfiguration by configuration {
            override val longPressTimeoutMillis: Long = KitTime.Hold
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides held) {
        LazyRow(
            modifier = modifier.fillMaxWidth(),
            state = list,
            contentPadding = PaddingValues(horizontal = StripSide),
            // Few of them stand in the middle
            horizontalArrangement = Arrangement.Center
        ) {
            items(categories, key = { it.id.value }) { category ->
                CategoryCell(
                    category = category,
                    isSelected = category.id.value == selected,
                    modifier = Modifier.width(cell),
                    onClick = {
                        actions.lowerForChoice()
                        val chosen = category.takeIf { it.id.value != selected }
                        actions.onEvent(EditTransactionViewEvent.OnCategoryChanged(chosen))
                    },
                    onHold = {
                        actions.open(EditCategoryScreen(category.id.value, type, name = null))
                    }
                )
            }
            item(key = "add") {
                AddCell(Modifier.width(cell)) {
                    actions.open(EditCategoryScreen(categoryId = null, type = type, name = null))
                }
            }
        }
    }
}

/** The selected one is never cut off: at once on opening, smoothly after a tap. */
@Composable
private fun KeepVisible(list: LazyListState, index: Int) {
    val margin = with(LocalDensity.current) { 20.dp.roundToPx() }
    val isFirst = remember { booleanArrayOf(true) }
    LaunchedEffect(index) {
        if (index < 0) return@LaunchedEffect
        snapshotFlow { list.layoutInfo.totalItemsCount }.first { it > index }
        val info = list.layoutInfo
        val width = info.viewportSize.width
        val item = info.visibleItemsInfo.find { it.index == index }
        val left = item?.let { it.offset - info.viewportStartOffset }
        val isInside = left != null && left >= margin && left + item.size <= width - margin
        if (!isInside) {
            val size = item?.size ?: info.visibleItemsInfo.first().size
            val offset = -((width - size) / 2 - info.beforeContentPadding)
            if (isFirst[0]) list.scrollToItem(index, offset) else list.animateScrollToItem(index, offset)
        }
        isFirst[0] = false
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryCell(
    category: Category,
    isSelected: Boolean,
    onClick: () -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1f else RestScale,
        animationSpec = kitTween(SelectMillis),
        label = "scale"
    )
    val filled by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = kitFade(ColorMillis),
        label = "color"
    )
    val tile = categoryTile(category.icon?.id ?: "kit_cat_tag")
    Column(
        modifier = modifier
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onLongClickLabel = stringResource(R.string.k3_common_edit_category),
                onLongClick = {
                    view.kitHaptic(KitHaptic.Hold)
                    onHold()
                },
                onClick = onClick
            )
            .semantics { selected = isSelected },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        ) {
            KitTile(tile, size = CategoryTile)
            KitTile(
                tile = tile,
                modifier = Modifier.graphicsLayer { alpha = filled },
                size = CategoryTile,
                selected = true
            )
        }
        CellName(category.name.value, isSelected)
    }
}

@Composable
private fun CellName(name: String, isStrong: Boolean) {
    val colors = Kit.colors
    BasicText(
        text = name,
        modifier = Modifier
            .padding(top = 8.dp)
            // A name as wide as its cell is not cut because Android rounds its width up
            .requiredWidth(cellWidth() + NameSlack),
        style = Kit.type.style(
            size = 13,
            scale = Kit.type.k,
            lineHeight = 1.3f, // kit-ok: size of transaksi-baru.md
            weight = if (isStrong) FontWeight.SemiBold else FontWeight.Medium, // kit-ok: transaksi-baru.md
            spacing = -.0185f,
            cap = .04f
        ).copy(color = if (isStrong) colors.on else colors.on2, textAlign = TextAlign.Center),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun AddCell(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val description = stringResource(R.string.k3_entry_add_category)
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    scaleX = RestScale
                    scaleY = RestScale
                }
                .size(CategoryTile)
                .border(1.5.dp, Kit.colors.ln, CategoryRadius),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.kit_plus),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                colorFilter = ColorFilter.tint(Kit.colors.on2)
            )
        }
        CellName(stringResource(R.string.k3_common_add), isStrong = false)
    }
}
