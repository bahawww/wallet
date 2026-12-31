package com.ivy.ui.kit.input

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitPillSize
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitBleed
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.kit.kitTween
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

private val QuickHeight = 52.dp
private val QuickGap = 8.dp
private val QuickBelow = 10.dp
private val QuickAbove = 4.dp
private val FieldSide = 18.dp
private val FocusLine = 1.5.dp
private val NameHeight = 64.dp
private val NameGap = 14.dp
private val BeforeGap = 10.dp
private val NameField = 44.dp
private val SearchHeight = 46.dp
private val SearchShape = RoundedCornerShape(23.dp)
private val SearchRaise = 2.dp
private val SearchTextStart = 46.dp
private val SearchIconStart = 16.dp
private val NotePadding = 16.dp
private const val NoteMax = 500
private const val NoteMinLines = 4
private const val NoteMaxLines = 8
private const val NoteLine = 1.4f
private const val KeyboardAfter = 320L

/**
 * [isOptional] false: empty can't be saved. [isNote] = 4 to 8 lines, up to 500, also saved when it is closed.
 * [suggest] = QuickNames above the field, asked again for each text. [before] = left of the field, with what is typed now (icon of a goal).
 * [onSave] gets the text without spaces at the ends; the page then stops composing the sheet.
 */
@Composable
fun TextSheet(
    title: String,
    value: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    placeholder: String = "",
    max: Int = 40,
    isOptional: Boolean = false,
    isNote: Boolean = false,
    suggest: ((text: String) -> List<String>)? = null,
    ok: String = stringResource(R.string.k3_common_save),
    isMissing: Boolean = false,
    action: @Composable RowScope.() -> Unit = {},
    before: (@Composable (text: String) -> Unit)? = null,
) {
    val overlay = LocalKitOverlay.current
    val view = LocalView.current
    val focus = remember { FocusRequester() }
    var text by remember { mutableStateOf(overlay.drafts[title] as? String ?: value) }
    var missing by remember { mutableStateOf(isMissing) }
    val limit = if (isNote) NoteMax else max

    fun save(typed: String) {
        // A note stays as it was written
        val clean = if (isNote) typed else typed.trim()
        if (clean.isBlank() && !isOptional) {
            text = ""
            missing = true
            view.kitHaptic(KitHaptic.Reject)
            focus.requestFocus()
        } else {
            overlay.drafts.remove(title)
            onSave(clean)
        }
    }

    fun close() {
        if (text == value) {
            overlay.drafts.remove(title)
            onDismiss()
        } else if (isNote && (text.isNotBlank() || isOptional)) {
            overlay.drafts.remove(title)
            onSave(text)
        } else {
            overlay.drafts[title] = text
            onDismiss()
        }
    }

    KitSheet(
        title = title,
        onDismiss = ::close,
        action = action,
        button = { KitButton(ok, { save(text) }) },
    ) {
        val calm = Kit.calm
        LaunchedEffect(Unit) {
            // With names to pick the keyboard waits for a tap
            if (suggest == null) {
                if (!calm) delay(KeyboardAfter)
                focus.requestFocus()
            }
        }
        if (suggest != null) {
            Spacer(Modifier.height(QuickAbove))
            QuickNames(suggest(text), ::save)
            Spacer(Modifier.height(QuickBelow))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (before != null) {
                before(text)
                Spacer(Modifier.width(BeforeGap))
            }
            SheetField(
                value = text,
                onChange = {
                    text = it
                    missing = false
                },
                placeholder = if (missing) stringResource(R.string.k3_input_need_name) else placeholder,
                isMissing = missing,
                max = limit,
                isNote = isNote,
                onDone = { save(text) },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus),
                isDrawnFocused = LocalInspectionMode.current && suggest == null,
            )
        }
    }
}

/** 56, gray, a line inside while it has the focus. [end] = room for something that lies on it. */
@Composable
internal fun SheetField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    isMissing: Boolean,
    max: Int,
    isNote: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    end: Dp = 0.dp,
    /** For a snapshot: it is taken before the focus is there. */
    isDrawnFocused: Boolean = false,
) {
    val colors = Kit.colors
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()
    val field = Kit.type.field
    val style = if (isNote) {
        field.copy(lineHeight = field.fontSize * NoteLine) // kit-ok: 1,4 of 04 for a note
    } else {
        field
    }
    val line = with(LocalDensity.current) { (field.fontSize * NoteLine).toDp() }
    val height = if (isNote) NotePadding * 2 + line * NoteMinLines else KitSize.Field
    Input(
        value = value,
        onChange = onChange,
        placeholder = placeholder,
        max = max,
        style = style.copy(color = colors.on),
        placeholderStyle = if (isMissing) {
            style.copy(color = colors.on, fontWeight = FontWeight.SemiBold) // kit-ok: missing = w600 on of 04
        } else {
            style.copy(color = colors.on2)
        },
        interaction = interaction,
        lines = if (isNote) NoteMinLines..NoteMaxLines else 1..1,
        keyboard = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = if (isNote) ImeAction.Default else ImeAction.Done,
        ),
        actions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier,
    ) { input ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = height)
                .background(colors.sf, KitRadius.Row)
                .then(
                    if (isFocused || isDrawnFocused) {
                        Modifier.border(FocusLine, colors.on3, KitRadius.Row)
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = if (isNote) NotePadding else 0.dp)
                .padding(start = FieldSide, end = if (end > 0.dp) end else FieldSide),
            contentAlignment = if (isNote) Alignment.TopStart else Alignment.CenterStart,
        ) { input() }
    }
}

/** The list sheets with a search field (icon, currency) have it 2 closer to the title than other content, as drawn. */
internal fun Modifier.searchUp(): Modifier = layout { measurable, constraints ->
    val up = SearchRaise.roundToPx()
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height - up) { placeable.place(0, -up) }
}

/** The text field of the kit: the cursor at the end of a text that comes from outside, at most [max] letters. */
@Composable
private fun Input(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    max: Int,
    style: TextStyle,
    placeholderStyle: TextStyle,
    interaction: MutableInteractionSource,
    keyboard: KeyboardOptions,
    modifier: Modifier = Modifier,
    actions: KeyboardActions = KeyboardActions.Default,
    lines: IntRange = 1..1,
    box: @Composable (input: @Composable () -> Unit) -> Unit,
) {
    var state by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (state.text == value) state else TextFieldValue(value, TextRange(value.length))
    BasicTextField(
        value = shown,
        onValueChange = {
            val capped = if (it.text.length > max) {
                val cut = it.text.take(max)
                TextFieldValue(cut, TextRange(cut.length))
            } else {
                it
            }
            state = capped
            if (capped.text != value) onChange(capped.text)
        },
        modifier = modifier,
        textStyle = style,
        singleLine = lines.last == 1,
        minLines = lines.first,
        maxLines = lines.last,
        cursorBrush = SolidColor(Kit.colors.on),
        interactionSource = interaction,
        keyboardOptions = keyboard,
        keyboardActions = actions,
        decorationBox = { field ->
            box {
                Box {
                    if (value.isEmpty()) {
                        BasicText(
                            placeholder,
                            style = placeholderStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    field()
                }
            }
        },
    )
}

/** From edge to edge, fixed height 52. [selected] marks the matching pill and scrolls it into view. */
@Composable
fun QuickNames(
    names: List<String>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    selected: String? = null,
) {
    val scroll = rememberScrollState()
    val positions = remember { mutableStateMapOf<String, Int>() }
    val side = with(LocalDensity.current) { KitSize.Side.roundToPx() }
    val isCalm = Kit.calm
    LaunchedEffect(selected) {
        val key = selected?.lowercase() ?: return@LaunchedEffect
        val target = snapshotFlow { positions[key] }.filterNotNull().first()
        val dest = (target - side).coerceAtLeast(0)
        if (isCalm) scroll.scrollTo(dest) else scroll.animateScrollTo(dest, kitTween(KitTime.Swap))
    }
    Row(
        modifier = modifier
            .kitBleed()
            .height(QuickHeight)
            .horizontalScroll(scroll)
            .padding(horizontal = KitSize.Side),
        horizontalArrangement = Arrangement.spacedBy(QuickGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        names.forEach {
            val isSelected = selected != null && it.equals(selected, ignoreCase = true)
            KitPill(
                text = it,
                onClick = { onPick(it) },
                modifier = Modifier.onGloballyPositioned { coords ->
                    positions[it.lowercase()] = coords.positionInParent().x.roundToInt()
                },
                size = KitPillSize.Big,
                selected = isSelected,
            )
        }
    }
}

/** Tracks IME visibility so dismissing the keyboard by back gesture clears the blinking caret. */
internal class ImeFocusTracker {
    private var wasImeVisible = false

    fun onImeChanged(isImeVisible: Boolean, isFocused: Boolean): Boolean {
        return when {
            isImeVisible -> {
                wasImeVisible = true
                false
            }
            wasImeVisible && isFocused -> {
                wasImeVisible = false
                true
            }
            !isFocused -> {
                wasImeVisible = false
                false
            }
            else -> false
        }
    }
}

/** Clears focus (and the blinking caret) after the phone keyboard is dismissed via back gesture. */
@Composable
fun ClearFocusOnKeyboardHide(isFocused: Boolean) {
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val tracker = remember { ImeFocusTracker() }
    val ime = WindowInsets.ime
    val isImeVisible by remember(density, ime) {
        derivedStateOf { ime.getBottom(density) > 0 }
    }
    LaunchedEffect(isImeVisible, isFocused) {
        if (tracker.onImeChanged(isImeVisible, isFocused)) {
            focusManager.clearFocus(force = true)
        }
    }
}

/** The fixed lists of 04 (`k3_input_quick_*`) without the names in [used]. */
@Composable
internal fun quickList(id: Int, used: List<String>): List<String> =
    stringArrayResource(id).filter { name -> used.none { it.equals(name, ignoreCase = true) } }

/** Name in a form: 64 high, tile and a field without a background, text w600, placeholder w500 on2. [onTile] = icon that can be changed. */
@Composable
fun NameRow(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    tile: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    max: Int = 40,
    isMissing: Boolean = false,
    onTile: (() -> Unit)? = null,
    onFocus: () -> Unit = {},
) {
    val colors = Kit.colors
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val interaction = remember { MutableInteractionSource() }
    val row = remember { MutableInteractionSource() }
    var isFocused by remember { mutableStateOf(false) }
    ClearFocusOnKeyboardHide(isFocused)
    val field = Kit.type.field
    val typed = field.copy(color = colors.on, fontWeight = FontWeight.SemiBold) // kit-ok: w600 of NameRow
    val iconName = stringResource(R.string.k3_common_a11y_change_icon)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = NameHeight)
            .clickable(row, indication = null) { focus.requestFocus() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            if (onTile != null) {
                Modifier
                    .clickable(role = Role.Button, indication = null, interactionSource = null, onClick = onTile)
                    .semantics { contentDescription = iconName }
            } else {
                Modifier
            }
        ) { tile() }
        Spacer(Modifier.width(NameGap))
        Input(
            value = value,
            onChange = onChange,
            placeholder = if (isMissing) stringResource(R.string.k3_input_need_name) else placeholder,
            max = max,
            style = typed,
            placeholderStyle = if (isMissing) typed else field.copy(color = colors.on2),
            interaction = interaction,
            keyboard = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            actions = KeyboardActions(
                onDone = {
                    keyboard?.hide()
                    focusManager.clearFocus(force = true)
                },
            ),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focus)
                .onFocusChanged {
                    isFocused = it.isFocused
                    if (it.isFocused) onFocus()
                },
        ) { input ->
            Box(Modifier.heightIn(min = NameField), contentAlignment = Alignment.CenterStart) { input() }
        }
    }
}

/** 46 high, r 23, sf. [hasIcon] = the glass at the left. The x comes with the first letter, unless [hasClear] is false. */
@Composable
fun SearchField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    max: Int = 40,
    hasIcon: Boolean = true,
    hasClear: Boolean = true,
    spacing: Float = 0f,
    onSearch: () -> Unit = {},
) {
    val colors = Kit.colors
    val type = Kit.type
    val interaction = remember { MutableInteractionSource() }
    // Not tightened in sheets, as drawn; Cari has -.02
    val style = type.style(16, type.k, 1.3f, FontWeight.Medium, spacing, min = 16) // kit-ok: 16 w500 min 16 of 04
    Input(
        value = value,
        onChange = onChange,
        placeholder = placeholder,
        max = max,
        style = style.copy(color = colors.on),
        placeholderStyle = style.copy(color = colors.on2),
        interaction = interaction,
        keyboard = KeyboardOptions(imeAction = ImeAction.Search),
        actions = KeyboardActions(onSearch = { onSearch() }),
        modifier = modifier.fillMaxWidth(),
    ) { input ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SearchHeight)
                .background(colors.sf, SearchShape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasIcon) {
                Spacer(Modifier.width(SearchIconStart))
                Image(
                    painter = painterResource(R.drawable.kit_search),
                    contentDescription = null,
                    modifier = Modifier.size(KitSize.IconMid),
                    colorFilter = ColorFilter.tint(colors.on2),
                )
                Spacer(Modifier.width(SearchTextStart - SearchIconStart - KitSize.IconMid))
            } else {
                Spacer(Modifier.width(FieldSide))
            }
            Box(Modifier.weight(1f)) { input() }
            if (hasClear && value.isNotEmpty()) ClearSearch { onChange("") } else Spacer(Modifier.width(FieldSide))
        }
    }
}

@Composable
private fun ClearSearch(onClear: () -> Unit) {
    val name = stringResource(R.string.k3_search_clear)
    Box(
        modifier = Modifier
            .size(SearchHeight)
            .clickable(role = Role.Button, indication = null, interactionSource = null, onClick = onClear)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.kit_x),
            contentDescription = null,
            modifier = Modifier.size(KitSize.IconSmall),
            colorFilter = ColorFilter.tint(Kit.colors.on2),
        )
    }
}
