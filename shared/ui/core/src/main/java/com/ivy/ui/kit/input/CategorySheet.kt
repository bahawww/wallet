package com.ivy.ui.kit.input

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitIcon
import com.ivy.ui.kit.KitIconGroup
import com.ivy.ui.kit.KitIconGroups
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.component.advanceWidth
import com.ivy.ui.kit.component.kitPressRow
import com.ivy.ui.kit.component.kitPressScale
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.KitOverlayState
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.KitSheetHeight
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.SheetLink
import com.ivy.ui.kit.frame.kitBleed
import com.ivy.ui.kit.kitCardColor
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.kit.kitTap
import com.ivy.ui.kit.matches
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.TagUi
import com.ivy.ui.kit.model.TileUi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

private val CellTile = 58.dp
private val CellGap = 8.dp
private val GridTop = 6.dp
private val GridBottom = 4.dp
private val RowSpace = 18.dp
private val ColumnSpace = 2.dp
private const val Columns = 4
private const val ColumnPart = .25f
private const val ColumnPerFont = 70
private const val ColumnLess = 13
private const val SelectFade = 180
private const val CellPressed = .94f

/**
 * [One]: a tap picks, [Many] has "Pakai"; the page then stops composing the sheet. In CategorySheet null is "Tanpa kategori".
 * [Many.onLeave] = what is marked when "Kategori baru" opens its page: give it back as `selected`.
 */
sealed interface KitChoice {
    class One(val selected: UUID?, val hasSelection: Boolean = true, val onPick: (UUID?) -> Unit) : KitChoice
    class Many(
        val selected: Set<UUID?>,
        val onLeave: (Set<UUID?>) -> Unit = {},
        val onUse: (Set<UUID?>) -> Unit,
    ) : KitChoice
}

/** A first cell that is no category: "Semua" of a budget. */
class ExtraCell(val name: String, @DrawableRes val icon: Int, val selected: Boolean, val onClick: () -> Unit)

private class ChoiceDraft(val marked: Set<UUID?>)

/** What is marked and what a tap does. [Many] collects until "Pakai". */
private class Picking(
    private val choice: KitChoice,
    private val marked: Set<UUID?>,
    private val overlay: KitOverlayState,
    private val title: String,
    private val mark: (Set<UUID?>) -> Unit,
) {
    val button: (@Composable () -> Unit)? = (choice as? KitChoice.Many)?.let { many ->
        {
            KitButton(stringResource(R.string.k3_common_use), {
                overlay.drafts.remove(title)
                many.onUse(marked)
            })
        }
    }

    /** Closed without "Pakai": what was marked comes back with the sheet. */
    fun keep() {
        if (choice !is KitChoice.Many) return
        if (marked == choice.selected) overlay.drafts.remove(title) else overlay.drafts[title] = ChoiceDraft(marked)
    }

    /** Another page opens over the sheet. */
    fun leave() {
        (choice as? KitChoice.Many)?.onLeave?.invoke(marked)
    }

    fun isSelected(id: UUID?): Boolean = when (choice) {
        is KitChoice.One -> choice.hasSelection && choice.selected == id
        is KitChoice.Many -> id in marked
    }

    fun pick(id: UUID?) {
        when (choice) {
            is KitChoice.One -> choice.onPick(id)
            is KitChoice.Many -> mark(if (id in marked) marked - id else marked + id)
        }
    }
}

@Composable
private fun rememberPicking(choice: KitChoice, title: String): Picking {
    val overlay = LocalKitOverlay.current
    var marked by remember(choice is KitChoice.Many) {
        val many = choice as? KitChoice.Many
        mutableStateOf((overlay.drafts[title] as? ChoiceDraft)?.marked ?: many?.selected.orEmpty())
    }
    return Picking(choice, marked, overlay, title) { marked = it }
}

/** [categories] are already of the type and in the order of the user. [onNew] and [onEdit] (hold) open the page of a category; it comes back with `takeResult`. */
@Composable
fun CategorySheet(
    categories: List<CategoryUi>,
    choice: KitChoice,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.k3_common_category),
    allowsNone: Boolean = true,
    first: ExtraCell? = null,
    onNew: (() -> Unit)? = null,
    onEdit: ((UUID) -> Unit)? = null,
    action: @Composable RowScope.() -> Unit = {},
) {
    val picking = rememberPicking(choice, title)
    KitSheet(
        title = title,
        onDismiss = {
            picking.keep()
            onDismiss()
        },
        action = action,
        button = picking.button,
    ) {
        val none = stringResource(R.string.k3_common_no_category)
        val new = stringResource(R.string.k3_common_new_category)
        val cells = buildList<@Composable () -> Unit> {
            if (first != null) {
                add {
                    Cell(first.name, TileUi.Icon(first.icon), first.selected, first.onClick)
                }
            }
            categories.filter { it.id != null }.forEach { category ->
                val id = category.id
                add {
                    Cell(
                        name = category.name,
                        tile = TileUi.Icon(kitIconOf(category.icon)?.res ?: R.drawable.kit_cat_tag),
                        isSelected = picking.isSelected(id),
                        onClick = { picking.pick(id) },
                        onHold = onEdit?.let { edit -> { edit(requireNotNull(id)) } },
                    )
                }
            }
            if (allowsNone) {
                add {
                    Cell(none, TileUi.Icon(R.drawable.kit_cat_question), picking.isSelected(null), {
                        picking.pick(null)
                    })
                }
            }
            if (onNew != null) {
                add {
                    Cell(
                        name = new,
                        tile = TileUi.Plain(R.drawable.kit_plus),
                        isSelected = null,
                        onClick = {
                            picking.leave()
                            onNew()
                        },
                    )
                }
            }
        }
        KitHoldTime { CellGrid(cells) }
    }
}

/** 4 columns; 3 or 2 with a large font. */
@Composable
private fun CellGrid(cells: List<@Composable () -> Unit>) {
    val font = Kit.type.k
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = GridTop, bottom = GridBottom)) {
        val smallest: Dp = maxOf(maxWidth * ColumnPart - ColumnSpace, (ColumnPerFont * font - ColumnLess).dp)
        val columns = ((maxWidth + ColumnSpace) / (smallest + ColumnSpace)).toInt().coerceIn(1, Columns)
        Column(verticalArrangement = Arrangement.spacedBy(RowSpace)) {
            cells.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(ColumnSpace)) {
                    row.forEach { cell ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { cell() }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** [isSelected] null = not a choice. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cell(
    name: String,
    tile: TileUi,
    isSelected: Boolean?,
    onClick: () -> Unit,
    onHold: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) CellPressed else 1f, kitTap(), label = "cell")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                hapticFeedbackEnabled = false,
                onLongClick = onHold?.let {
                    {
                        view.kitHaptic(KitHaptic.Hold)
                        it()
                    }
                },
                onClick = onClick,
            )
            .semantics { if (isSelected != null) selected = isSelected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CellGap),
    ) {
        Crossfade(
            targetState = isSelected == true,
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
            animationSpec = kitFade(SelectFade),
            label = "tile",
        ) { isMarked ->
            KitTile(tile, size = CellTile, selected = isMarked)
        }
        BasicText(
            text = name,
            style = Kit.type.style(13, Kit.type.k, 1.2f, FontWeight.SemiBold, -.0185f) // kit-ok: 13 w600 of 04
                .copy(color = Kit.colors.on, textAlign = TextAlign.Center),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Rows. The cards of a new transaction are AccountCardSheet of that screen. */
@Composable
fun AccountSheet(
    accounts: List<AccountUi>,
    choice: KitChoice,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.k3_common_account),
    exclude: Set<UUID> = emptySet(),
    onNew: (() -> Unit)? = null,
    onEdit: ((UUID) -> Unit)? = null,
    action: @Composable RowScope.() -> Unit = {},
) {
    val picking = rememberPicking(choice, title)
    val base = LocalBaseCurrency.current
    KitSheet(
        title = title,
        onDismiss = {
            picking.keep()
            onDismiss()
        },
        action = action,
        button = picking.button,
    ) {
        KitHoldTime {
            accounts.filterNot { it.id in exclude }.forEach { account ->
                AccountRow(
                    account = account,
                    currency = account.currency.takeIf { it != base },
                    isSelected = picking.isSelected(account.id),
                    isOneOfMany = choice is KitChoice.Many,
                    onClick = { picking.pick(account.id) },
                    onHold = onEdit?.let { edit -> { edit(account.id) } },
                )
            }
        }
        if (onNew != null) {
            KitRow(
                title = stringResource(R.string.k3_common_new_account),
                tile = { PlainTile(R.drawable.kit_plus) },
                onClick = onNew,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountRow(
    account: AccountUi,
    currency: String?,
    isSelected: Boolean,
    isOneOfMany: Boolean,
    onClick: () -> Unit,
    onHold: (() -> Unit)?,
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    KitRow(
        title = account.name,
        modifier = Modifier
            .kitPressRow(interaction)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = if (isOneOfMany) Role.Checkbox else Role.RadioButton,
                hapticFeedbackEnabled = false,
                onLongClick = onHold?.let {
                    {
                        view.kitHaptic(KitHaptic.Hold)
                        it()
                    }
                },
                onClick = onClick,
            )
            .semantics {
                role = if (isOneOfMany) Role.Checkbox else Role.RadioButton
                selected = isSelected
            },
        tile = {
            KitTile(
                TileUi.Account(
                    kitCardColor(account.name, account.color),
                    kitIconOf(account.icon)?.res ?: R.drawable.kit_cat_dompet,
                )
            )
        },
        value = currency,
        isValueQuiet = true,
        end = { CheckPlace(isSelected) },
    )
}

private const val TagMax = 20
private const val ChipPressed = .97f
private val ChipHeight = 44.dp
private val ChipSide = 18.dp
private val ChipGap = 8.dp
private val ChipLine = 1.5.dp
private val TagFieldTop = 16.dp
private val PlusEnd = 4.dp

/** What was chosen and typed in a tag sheet that was closed without "Simpan". */
private class TagDraft(val selected: Set<UUID>, val typed: String)

/** [onSave] gets the tags and what is still in the field, null = nothing. [onRename] to a name that exists joins the two. */
@Composable
fun TagSheet(
    tags: List<TagUi>,
    selected: Set<UUID>,
    onSave: (selected: Set<UUID>, newName: String?) -> Unit,
    onCreate: (String) -> Unit,
    onRename: (UUID, String) -> Unit,
    onDelete: (UUID) -> Unit,
    onDismiss: () -> Unit,
    isEditing: Boolean = false,
) {
    val overlay = LocalKitOverlay.current
    val title = stringResource(R.string.k3_common_tag)
    val draft = remember { overlay.drafts[title] as? TagDraft }
    var marked by remember { mutableStateOf(draft?.selected ?: selected) }
    var seen by remember { mutableStateOf(selected) }
    var typed by remember { mutableStateOf(draft?.typed.orEmpty()) }
    var editing by remember { mutableStateOf(isEditing) }
    var edited by remember { mutableStateOf<UUID?>(null) }
    // A tag that the page made or dropped
    if (selected != seen) {
        marked = marked + (selected - seen) - (seen - selected)
        seen = selected
    }

    fun named(name: String): TagUi? = tags.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    fun add() {
        val name = typed.trim()
        if (name.isEmpty()) return
        val same = named(name)
        if (same != null) marked = marked + same.id else onCreate(name)
        typed = ""
    }

    val tag = tags.firstOrNull { it.id == edited }
    if (tag != null) {
        // In the place of the tags: never two sheets
        EditTag(
            tag = tag,
            onRename = { name ->
                onRename(tag.id, name)
                edited = null
            },
            onDelete = {
                onDelete(tag.id)
                marked = marked - tag.id
                edited = null
            },
            onDismiss = { edited = null },
        )
        return
    }

    KitSheet(
        title = title,
        onDismiss = {
            overlay.drafts[title] = TagDraft(marked, typed)
            onDismiss()
        },
        action = {
            if (tags.isNotEmpty()) {
                SheetLink(
                    text = stringResource(if (editing) R.string.k3_common_done else R.string.k3_common_edit),
                    onClick = { editing = !editing },
                    isStrong = editing,
                )
            }
        },
        button = {
            KitButton(stringResource(R.string.k3_common_save), {
                val name = typed.trim()
                val same = named(name)
                overlay.drafts.remove(title)
                onSave(
                    if (same != null) marked + same.id else marked,
                    name.takeIf { it.isNotEmpty() && same == null },
                )
            })
        },
    ) {
        KitHoldTime {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ChipGap),
                verticalArrangement = Arrangement.spacedBy(ChipGap),
            ) {
                tags.filter { it.name.contains(typed.trim(), ignoreCase = true) }.forEach { chip ->
                    TagChip(
                        name = chip.name,
                        isSelected = chip.id in marked,
                        isEditing = editing,
                        onClick = {
                            when {
                                editing -> edited = chip.id
                                chip.id in marked -> marked = marked - chip.id
                                else -> marked = marked + chip.id
                            }
                        },
                        onHold = { edited = chip.id },
                    )
                }
            }
        }
        Spacer(Modifier.height(if (tags.isEmpty()) 0.dp else TagFieldTop))
        TagField(
            value = typed,
            onChange = { typed = it },
            canAdd = typed.isNotBlank() && named(typed) == null,
            onAdd = ::add,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TagChip(
    name: String,
    isSelected: Boolean,
    isEditing: Boolean,
    onClick: () -> Unit,
    onHold: () -> Unit,
) {
    val colors = Kit.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) ChipPressed else 1f, kitTap(), label = "chip")
    val fill by animateColorAsState(
        when {
            isEditing -> Color.Transparent
            isSelected -> colors.pri
            else -> colors.sf
        },
        kitFade(SelectFade),
        label = "chipFill",
    )
    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = ChipHeight)
            .background(fill, CircleShape)
            .then(if (isEditing) Modifier.border(ChipLine, colors.on4, CircleShape) else Modifier)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = if (isEditing) Role.Button else Role.Checkbox,
                hapticFeedbackEnabled = false,
                onLongClick = {
                    view.kitHaptic(KitHaptic.Hold)
                    onHold()
                },
                onClick = onClick,
            )
            .semantics { if (!isEditing) selected = isSelected }
            .padding(horizontal = ChipSide, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        val style = Kit.type.label.copy(
            color = if (isSelected && !isEditing) colors.onpri else colors.on,
            fontWeight = FontWeight.SemiBold, // kit-ok: 15 w600 of 04
        )
        BasicText(
            text = name,
            modifier = Modifier.advanceWidth(name, style),
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Cari atau bikin tag" with the plus inside at the right. */
@Composable
private fun TagField(value: String, onChange: (String) -> Unit, canAdd: Boolean, onAdd: () -> Unit) {
    val colors = Kit.colors
    val name = stringResource(R.string.k3_input_tag_add)
    Box(contentAlignment = Alignment.CenterEnd) {
        SheetField(
            value = value,
            onChange = onChange,
            placeholder = stringResource(R.string.k3_input_tag_hint),
            isMissing = false,
            max = TagMax,
            isNote = false,
            onDone = onAdd,
            modifier = Modifier.fillMaxWidth(),
            end = KitSize.Touch + PlusEnd,
        )
        Box(
            modifier = Modifier
                .padding(end = PlusEnd)
                .size(KitSize.Touch)
                .clickable(
                    interactionSource = null,
                    indication = null,
                    enabled = canAdd,
                    role = Role.Button,
                    onClick = onAdd,
                )
                .semantics { contentDescription = name },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.kit_plus),
                contentDescription = null,
                modifier = Modifier.size(KitSize.Icon),
                colorFilter = ColorFilter.tint(if (canAdd) colors.on else colors.on3),
            )
        }
    }
}

/** TextSheet with "Hapus" at the title. */
@Composable
private fun EditTag(tag: TagUi, onRename: (String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val overlay = LocalKitOverlay.current
    val title = stringResource(R.string.k3_input_tag_edit)
    var isDeleting by remember { mutableStateOf(false) }
    TextSheet(
        title = title,
        value = tag.name,
        onSave = onRename,
        onDismiss = {
            // Another tag must not get this draft
            overlay.drafts.remove(title)
            onDismiss()
        },
        max = TagMax,
        action = { SheetLink(stringResource(R.string.k3_common_delete), { isDeleting = true }) },
    )
    if (isDeleting) {
        ConfirmPopup(
            title = stringResource(R.string.k3_input_tag_delete_title, tag.name),
            confirm = stringResource(R.string.k3_common_delete),
            onConfirm = onDelete,
            onDismiss = { isDeleting = false },
            text = tag.uses.takeIf { it > 0 }
                ?.let { pluralStringResource(R.plurals.k3_input_tag_delete_text, it, it) },
        )
    }
}

private const val IconsInRow = 6
private const val StripDim = .7f
private val SearchToStrip = 22.dp
private val SearchToFound = 18.dp
private val StripItem = 47.dp
private val StripHeight = 44.dp
private val StripIcon = 22.dp
private val StripSide = 12.dp
private val StripBelow = 4.dp
private val GridSide = 15.dp
private val IconCell = 58.dp
private val IconRowGap = 4.dp
private val IconBox = 50.dp
private val IconBoxShape = RoundedCornerShape(15.dp)
private val GroupTop = 14.dp
private val GroupBottom = 6.dp

/** [selected] = the saved value. [query] for a snapshot. */
@Composable
fun IconSheet(
    selected: String?,
    onPick: (KitIcon) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.k3_common_icon),
    query: String = "",
) {
    var typed by remember { mutableStateOf(query) }
    val group = remember {
        val saved = kitIconOf(selected)?.id
        KitIconGroups.indexOfFirst { it.icons.any { icon -> icon.id == saved } }.coerceAtLeast(0)
    }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = iconGroupStart(group))
    val found = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val calm = Kit.calm
    KitSheet(title = title, onDismiss = onDismiss, height = KitSheetHeight.Tall, scrolls = false) {
        SearchField(
            value = typed,
            onChange = {
                typed = it
                scope.launch { found.scrollToItem(0) }
            },
            placeholder = stringResource(R.string.k3_input_icon_hint),
            hasClear = false,
            modifier = Modifier.searchUp(),
        )
        Spacer(Modifier.height(if (typed.isBlank()) SearchToStrip else SearchToFound))
        if (typed.isBlank()) {
            val current by remember {
                derivedStateOf {
                    val isAtEnd = list.layoutInfo.totalItemsCount > 0 && !list.canScrollForward
                    if (isAtEnd) KitIconGroups.lastIndex else iconGroupAt(list.firstVisibleItemIndex)
                }
            }
            IconGroupStrip(
                current = current,
                onPick = {
                    scope.launch {
                        val item = iconGroupStart(it)
                        if (calm) list.scrollToItem(item) else list.animateScrollToItem(item)
                    }
                },
                modifier = Modifier.kitBleed(),
            )
            Spacer(Modifier.height(StripBelow))
            LazyColumn(
                state = list,
                modifier = Modifier
                    .weight(1f)
                    .kitBleed(KitSize.Side - GridSide),
            ) { iconGroups(selected, onPick = onPick) }
        } else {
            FoundIcons(typed, selected, onPick, found, Modifier.weight(1f))
        }
    }
}

@Composable
private fun FoundIcons(
    query: String,
    selected: String?,
    onPick: (KitIcon) -> Unit,
    state: LazyListState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val labels = remember(context) {
        KitIconGroups.flatMap { it.icons }.associate { it.id to context.getString(it.label) }
    }
    val groups = KitIconGroups
        .map { it.copy(icons = it.icons.filter { icon -> icon.matches(query, labels.getValue(icon.id)) }) }
        .filter { it.icons.isNotEmpty() }
    if (groups.isEmpty()) {
        NotFound(modifier.fillMaxWidth())
    } else {
        LazyColumn(state = state, modifier = modifier.kitBleed(KitSize.Side - GridSide)) {
            groupItems(groups, selected, onPick)
        }
    }
}

/** The strip of the 17 groups. On the page of a category it sticks below the bar. */
@Composable
fun IconGroupStrip(current: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = Kit.colors
    val state = rememberLazyListState()
    val calm = Kit.calm
    val density = LocalDensity.current
    LaunchedEffect(current) {
        val width = snapshotFlow { state.layoutInfo.viewportSize.width }.first { it > 0 }
        // The current group in the middle
        val offset = with(density) { -(width - StripItem.roundToPx()) / 2 + StripSide.roundToPx() }
        if (calm) state.scrollToItem(current, offset) else state.animateScrollToItem(current, offset)
    }
    val name = stringResource(R.string.k3_input_icon_groups)
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = name },
        state = state,
        contentPadding = PaddingValues(horizontal = StripSide),
    ) {
        itemsIndexed(KitIconGroups) { index, group ->
            val label = stringResource(group.label)
            val isCurrent = index == current
            // 47 is not a whole pixel on every screen: the widths share the halves, so the icons do not drift
            val width = with(density) {
                val exact = StripItem.toPx()
                (((index + 1) * exact).roundToInt() - (index * exact).roundToInt()).toDp()
            }
            Box(
                modifier = Modifier
                    .size(width, StripHeight)
                    .clickable(interactionSource = null, indication = null, role = Role.Tab) { onPick(index) }
                    .semantics {
                        contentDescription = label
                        this.selected = isCurrent
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(group.res),
                    contentDescription = null,
                    modifier = Modifier.size(StripIcon),
                    colorFilter = ColorFilter.tint(if (isCurrent) colors.on else colors.on2.copy(alpha = StripDim)),
                )
            }
        }
    }
}

/** Lazy items of [iconGroups] before the title of [group]: a title and one item for each row of 6. */
fun iconGroupStart(group: Int): Int = KitIconGroups.take(
    group
).sumOf { 1 + (it.icons.size + IconsInRow - 1) / IconsInRow }

/** The group of lazy item [item], counted from the first one of [iconGroups]. */
fun iconGroupAt(item: Int): Int = KitIconGroups.indices.last { it == 0 || iconGroupStart(it) <= item }

/**
 * The groups themselves: for each group one item for the title and one for each row of 6.
 * [onPage]: in the list of a page, whose sides are wider than the ones of the grid.
 */
fun LazyListScope.iconGroups(selected: String?, onPage: Boolean = false, onPick: (KitIcon) -> Unit) {
    groupItems(KitIconGroups, selected, onPick, if (onPage) Modifier.kitBleed(KitSize.Side - GridSide) else Modifier)
}

private fun LazyListScope.groupItems(
    groups: List<KitIconGroup>,
    selected: String?,
    onPick: (KitIcon) -> Unit,
    modifier: Modifier = Modifier,
) {
    val saved = kitIconOf(selected)?.id
    groups.forEach { group ->
        item(key = group.label) { GroupTitle(stringResource(group.label), modifier) }
        val rows = group.icons.chunked(IconsInRow)
        rows.forEachIndexed { index, row ->
            item(key = row.first().id) {
                IconRow(row, saved, onPick, gap = if (index == rows.lastIndex) 0.dp else IconRowGap, modifier)
            }
        }
    }
}

@Composable
private fun GroupTitle(text: String, modifier: Modifier) {
    val type = Kit.type
    BasicText(
        text = text,
        modifier = modifier
            .padding(start = KitSize.Side - GridSide, top = GroupTop, bottom = GroupBottom)
            .semantics { heading() },
        style = type.label.copy(
            color = Kit.colors.on2,
            fontWeight = FontWeight.SemiBold, // kit-ok: 15 w600 of 04
        ),
    )
}

@Composable
private fun IconRow(
    row: List<KitIcon>,
    saved: String?,
    onPick: (KitIcon) -> Unit,
    gap: Dp,
    modifier: Modifier,
) {
    Row(modifier.fillMaxWidth().padding(bottom = gap)) {
        row.forEach { icon -> IconChoice(icon, icon.id == saved, onPick, Modifier.weight(1f)) }
        repeat(IconsInRow - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun IconChoice(icon: KitIcon, isSelected: Boolean, onPick: (KitIcon) -> Unit, modifier: Modifier) {
    val colors = Kit.colors
    val label = stringResource(icon.label)
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(IconCell)
            .kitPressScale(interaction)
            .clickable(interaction, indication = null, role = Role.RadioButton) { onPick(icon) }
            .semantics {
                contentDescription = label
                selected = isSelected
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(IconBox)
                .background(if (isSelected) colors.pri else colors.sf, IconBoxShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(icon.res),
                contentDescription = null,
                modifier = Modifier.size(KitSize.Icon),
                colorFilter = ColorFilter.tint(if (isSelected) colors.onpri else colors.on),
            )
        }
    }
}
