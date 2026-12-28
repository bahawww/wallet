package com.ivy.categories

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight // kit-ok: the placeholder
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.legacy.ui.kit.categoryTile
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitShadow
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.benda.LocalKitInsets
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.component.rememberDraftGuard
import com.ivy.ui.kit.css
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitBleed
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.input.IconGroupStrip
import com.ivy.ui.kit.input.QuickNames
import com.ivy.ui.kit.input.iconGroupAt
import com.ivy.ui.kit.input.iconGroupStart
import com.ivy.ui.kit.input.iconGroups
import com.ivy.ui.kit.input.rememberMissingField
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitIconFor
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.kit.kitInners
import com.ivy.ui.kit.model.TileUi
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

/** A longer name from before stays whole, it only can't grow. */
private const val NameMax = 20
private const val NameSpacing = -.035f
private const val NameField = "name"
private const val DefaultIcon = "kit_cat_tag"
private const val PopupTile = 60

private val TileTop = 34.dp
private val TileBottom = 18.dp
private val TileSize = 92.dp
private val TileRadius = 26.dp
private const val TileTurn = -5f
private val TileIcon = 44.dp
private const val ShineAlpha = .16f
private const val ShineEnd = .55f
private val NameHeight = 52.dp
private val NameBottom = 22.dp
private val QuickBottom = 10.dp
private const val ItemsAboveNew = 4
private const val ItemsAboveEdit = 3
private val StripHeight = 52.dp
private val BarHeight = 56.dp

/** A group chosen on the strip stops so far below the top. */
private val GroupTop = 48.dp
private val SlotGap = 16.dp

// The fade behind "Simpan", from the lower edge of the screen: all of the page color from 58% on
private val FadeBase = 96.dp
private val FadeStep = 60.dp
private const val FadeSolidAt = .58f

private val TileInk = Color(0xFF141418) // kit-ok: the shadow of the big tile, layar/satu-kategori.md

private val LightShadow = KitShadow(
    drops = listOf(css(1, 2, 0, TileInk, .12f), css(16, 24, -8, TileInk, .3f)),
    inners = listOf(
        css(1, 0, 0, Color.White, .28f), // kit-ok: the light on the upper edge
        Shadow(radius = 0.dp, color = Color.Black.copy(alpha = .1f), spread = .5.dp), // kit-ok: the hairline
    ),
)

private val DarkShadow = KitShadow(
    drops = listOf(css(16, 24, -8, Color.Black, .7f)), // kit-ok: the shadow in the dark
    inners = LightShadow.inners,
)

/** "Kategori baru" and "Edit kategori". [asksDelete] is for a snapshot: the popup is open. */
@Composable
internal fun EditCategoryPage(
    state: EditCategoryState,
    isNew: Boolean,
    startName: String,
    onEvent: (EditCategoryEvent) -> Unit,
    onBack: () -> Unit,
    asksDelete: Boolean = false,
) {
    val title = stringResource(
        if (isNew) R.string.k3_common_new_category else R.string.k3_common_edit_category
    )
    if (state.isLoading) {
        KitPage(bar = { KitBar(title = title, onBack = onBack) }) {}
    } else {
        FormPage(state, title, startName, onEvent, onBack, asksDelete)
    }
}

@Composable
private fun FormPage(
    state: EditCategoryState,
    title: String,
    startName: String,
    onEvent: (EditCategoryEvent) -> Unit,
    onBack: () -> Unit,
    asksDelete: Boolean,
) {
    val stored = state.stored
    val isNew = stored == null
    val oldName = stored?.name?.value ?: startName
    var name by rememberSaveable { mutableStateOf(oldName) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var type by rememberSaveable { mutableStateOf(state.storedType) }
    var isAsking by rememberSaveable { mutableStateOf(asksDelete) }

    // A new one takes the icon of its name until the user picks one
    val context = LocalContext.current
    val named = remember(name) { kitIconFor(name, context::getString).id }
    val icon = picked ?: ownIcon(stored, named)
    val iconRes = (categoryTile(icon, name) as TileUi.Icon).res

    val missing = rememberMissingField()
    val focus = LocalFocusManager.current
    val scroll = rememberKitScroll()
    val nameFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val isDone = state.done != null && state.done !is EditCategoryDone.Exists
    val guard = rememberDraftGuard(
        isChanged = !isDone && (name != oldName || type != state.storedType || isNewIcon(picked, stored)),
        onLeave = onBack,
        title = stringResource(
            if (isNew) R.string.k3_category_draft_new else R.string.k3_common_draft_title_edit
        ),
    )
    val showName: () -> Unit = {
        scope.launch {
            scroll.animateScrollToItem(0)
            nameFocus.requestFocus()
        }
    }
    val save = {
        if (name.isBlank()) {
            missing.ask(NameField)
            showName()
        } else {
            focus.clearFocus()
            // Untouched: a new one gets the icon of its name, an old one keeps its own
            onEvent(EditCategoryEvent.Save(name, picked ?: named.takeIf { isNew }, type))
        }
    }
    ShowExisting(state.done.takeUnless { isNew }, showName, onEvent)

    val strip = rememberStrip(scroll, isNew)
    val pick = { id: String ->
        focus.clearFocus()
        picked = id
    }
    val deleteLabel = stringResource(R.string.k3_category_delete_a11y)

    Box {
        KitPage(
            bar = {
                KitBar(
                    title = title,
                    onBack = guard::leave,
                    right = {
                        if (!isNew) {
                            BarIcon(
                                icon = R.drawable.kit_b_trash,
                                description = deleteLabel,
                                onClick = { isAsking = true },
                            )
                        }
                    },
                )
            },
            scroll = scroll,
            bottom = { SaveButton(onClick = save) },
            hasBottomFade = false,
        ) {
            item(key = "type") {
                Segmented(
                    items = listOf(
                        stringResource(R.string.k3_common_expense),
                        stringResource(R.string.k3_common_income),
                    ),
                    selected = if (type == TransactionType.INCOME) 1 else 0,
                    onSelect = { type = if (it == 1) TransactionType.INCOME else TransactionType.EXPENSE },
                )
            }
            item(key = "tile") {
                BigTile(iconRes, stored?.let { "kt-${it.id.value}" })
            }
            item(key = "name") {
                NameInput(
                    value = name,
                    isMissing = missing.field == NameField,
                    onChange = {
                        missing.clear()
                        name = it
                    },
                    modifier = Modifier.focusRequester(nameFocus),
                )
            }
            if (isNew) {
                item(key = "quick") {
                    QuickCategories(
                        state = state,
                        type = type,
                        onPick = {
                            missing.clear()
                            name = it
                        },
                    )
                }
            }
            item(key = "strip") { Strip(strip.current, strip.onPick) }
            iconGroups(selected = icon, onPage = true, onPick = { pick(it.id) })
        }
        // The same strip, held below the bar once its own place is gone
        if (strip.isStuck) {
            Box(Modifier.padding(start = KitSize.Side, top = statusBar() + BarHeight, end = KitSize.Side)) {
                Strip(strip.current, strip.onPick)
            }
        }
    }

    if (isAsking && stored != null) {
        DeletePopup(
            name = stored.name.value,
            icon = iconRes,
            transactions = state.transactions,
            onDelete = {
                isAsking = false
                onEvent(EditCategoryEvent.Delete)
            },
            onDismiss = { isAsking = false },
        )
    }
    SaveFailure(state.failed, onEvent)
}

/** A taken name brings the field of an existing category into view. */
@Composable
private fun ShowExisting(done: EditCategoryDone?, show: () -> Unit, onEvent: (EditCategoryEvent) -> Unit) {
    val showName by rememberUpdatedState(show)
    val send by rememberUpdatedState(onEvent)
    LaunchedEffect(done) {
        if (done is EditCategoryDone.Exists) {
            showName()
            send(EditCategoryEvent.ExistsShown)
        }
    }
}

/** The strip of the groups: the lit one, whether it is held below the bar, and the way to a group. */
private class StripState(val current: Int, val isStuck: Boolean, val onPick: (Int) -> Unit)

@Composable
private fun rememberStrip(scroll: LazyListState, isNew: Boolean): StripState {
    // The items above the strip
    val index = if (isNew) ItemsAboveNew else ItemsAboveEdit
    val current by remember(index) { derivedStateOf { groupBelowStrip(scroll, index) } }
    val isStuck by remember(index) { derivedStateOf { isScrolledPast(scroll, index) } }
    val scope = rememberCoroutineScope()
    val above = with(LocalDensity.current) { GroupTop.roundToPx() }
    return StripState(current, isStuck) { group ->
        scope.launch { scroll.animateScrollToItem(index + 1 + iconGroupStart(group), -above) }
    }
}

/** A new one shows the icon of its name, an old one its own. */
private fun ownIcon(stored: Category?, named: String): String =
    if (stored == null) named else stored.icon?.id ?: DefaultIcon

private fun isNewIcon(picked: String?, stored: Category?): Boolean =
    picked != null && picked != kitIconOf(stored?.icon?.id)?.id

private fun isScrolledPast(scroll: LazyListState, index: Int): Boolean {
    val own = scroll.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    return scroll.firstVisibleItemIndex > index || own != null && own.offset < 0
}

/** The group of the first row of icons below the strip. */
private fun groupBelowStrip(scroll: LazyListState, stripIndex: Int): Int {
    val info = scroll.layoutInfo
    val strip = info.visibleItemsInfo.firstOrNull { it.index == stripIndex }
    // Below the strip in its own place or, once it sticks, at the top
    val height = strip?.size ?: info.visibleItemsInfo.firstOrNull()?.size ?: 0
    val row = info.visibleItemsInfo.firstOrNull { it.index > stripIndex && it.offset + it.size > height }
    val isPast = isScrolledPast(scroll, stripIndex)
    return if (row == null || !isPast) 0 else iconGroupAt(row.index - stripIndex - 1)
}

@Composable
private fun statusBar(): Dp = LocalKitInsets.current?.status
    ?: with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }

@Composable
private fun Strip(current: Int, onPick: (Int) -> Unit) {
    Box(
        Modifier
            .kitBleed()
            .background(Kit.colors.bg)
            .height(StripHeight),
        contentAlignment = Alignment.Center,
    ) {
        IconGroupStrip(current = current, onPick = onPick)
    }
}

@Composable
private fun BigTile(@DrawableRes icon: Int, fly: String?) {
    val shape = RoundedCornerShape(TileRadius)
    val shadow = if (Kit.colors.isDark) DarkShadow else LightShadow
    val shine = Brush.verticalGradient(
        0f to Color.White.copy(alpha = ShineAlpha), // kit-ok: the shine of the big tile
        ShineEnd to Color.White.copy(alpha = 0f), // kit-ok: fades out
    )
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = TileTop, bottom = TileBottom),
        contentAlignment = Alignment.Center,
    ) {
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

/** The name, large and in the middle, without a field around it. The keyboard does not come by itself. */
@Composable
private fun NameInput(
    value: String,
    isMissing: Boolean,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Kit.colors
    val focus = LocalFocusManager.current
    val label = stringResource(R.string.k3_common_category_name)
    val placeholder = stringResource(if (isMissing) R.string.k3_input_need_name else R.string.k3_common_name)
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // A pill of a ready name writes into the field
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    val style = Kit.type.headline.copy(
        color = colors.on,
        letterSpacing = NameSpacing.em, // kit-ok: the name of the spec
        textAlign = TextAlign.Center,
    )
    BasicTextField(
        value = field,
        onValueChange = {
            if (it.text.length <= maxOf(NameMax, value.length)) {
                field = it
                if (it.text != value) onChange(it.text)
            }
        },
        modifier = modifier
            .padding(bottom = NameBottom)
            .fillMaxWidth()
            .semantics {
                contentDescription = label
                if (isMissing) liveRegion = LiveRegionMode.Assertive
            },
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(colors.on),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        decorationBox = { input ->
            Box(Modifier.height(NameHeight), contentAlignment = Alignment.Center) {
                if (value.isEmpty()) {
                    val weight = if (isMissing) FontWeight.SemiBold else FontWeight.Medium // kit-ok: MissingField
                    BasicText(
                        placeholder,
                        style = style.copy(
                            color = if (isMissing) colors.on else colors.on2,
                            fontWeight = weight, // kit-ok: MissingField
                        ),
                    )
                }
                input()
            }
        },
    )
}

/** Ready names of the type, without those that are a category already. */
@Composable
private fun QuickCategories(
    state: EditCategoryState,
    type: TransactionType,
    onPick: (String) -> Unit,
) {
    val all = stringArrayResource(
        if (type == TransactionType.INCOME) {
            R.array.k3_input_quick_category_income
        } else {
            R.array.k3_input_quick_category_expense
        }
    )
    val used = state.others.filter { it.type == type }.map { it.name.trim().lowercase() }.toSet()
    QuickNames(
        names = all.filter { it.lowercase() !in used }.toImmutableList(),
        onPick = onPick,
        modifier = Modifier.padding(bottom = QuickBottom),
    )
}

@Composable
private fun DeletePopup(
    name: String,
    @DrawableRes icon: Int,
    transactions: Int,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    ConfirmPopup(
        title = stringResource(R.string.k3_category_delete_title, name),
        confirm = stringResource(R.string.k3_common_delete),
        onConfirm = onDelete,
        onDismiss = onDismiss,
        text = if (transactions == 0) {
            null
        } else {
            context.resources.getQuantityString(R.plurals.k3_category_delete_text, transactions, transactions)
        },
        item = { KitTile(TileUi.Icon(icon), size = PopupTile.dp) },
    )
}

/** "Belum kesimpan" with "Coba lagi", once for what [failed]. */
@Composable
private fun SaveFailure(failed: EditCategoryEvent?, onEvent: (EditCategoryEvent) -> Unit) {
    val overlay = LocalKitOverlay.current
    val send by rememberUpdatedState(onEvent)
    val message = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)
    LaunchedEffect(failed) {
        if (failed != null) {
            overlay.show(KitToast(message, retry, isError = true) { send(failed) })
            send(EditCategoryEvent.FailureShown)
        }
    }
}

/** Fixed at the bottom, the icons fade out behind it. */
@Composable
private fun SaveButton(onClick: () -> Unit) {
    val colors = Kit.colors
    val density = LocalDensity.current
    val navigation = LocalKitInsets.current?.nav
        ?: with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val keyboard = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val below = maxOf(navigation, keyboard) + SlotGap
    val fade = FadeBase + FadeStep * Kit.type.k
    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val bottom = size.height + below.toPx()
                val top = bottom - fade.toPx()
                val side = KitSize.Side.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to colors.bg.copy(alpha = 0f),
                        FadeSolidAt to colors.bg,
                        1f to colors.bg,
                        startY = top,
                        endY = bottom,
                    ),
                    topLeft = Offset(-side, top),
                    size = Size(size.width + 2 * side, bottom - top),
                )
            }
    ) {
        KitButton(text = stringResource(R.string.k3_common_save), onClick = onClick)
    }
}
