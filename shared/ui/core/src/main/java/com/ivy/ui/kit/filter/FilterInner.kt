package com.ivy.ui.kit.filter

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.ivy.domain.money.TransactionFilter
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.kitPressScale
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.input.Keypad
import com.ivy.ui.kit.input.SheetField
import com.ivy.ui.kit.input.toggleCalculator
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.KitKey
import java.math.BigDecimal
import java.util.Locale

private val BoxGap = 8.dp
private val BoxTop = 4.dp
private val BoxSide = 16.dp
private val BoxPadding = 14.dp
private val ActiveLine = 1.5.dp
private val NumberHeight = 28.dp
private val NumberFade = 22.dp
private const val SmallestNumber = .68f
private const val WordMax = 24
private val PlusRoom = 52.dp
private val PlusSide = 4.dp
private val WordGap = 8.dp
private val WordsTop = 12.dp
private val GroupGap = 20.dp
private val SearchBelow = 18.dp
private const val TagsBeforeSearch = 8

/** The entry of one box: what it reads after a key goes into the draft. */
private class WrittenEntry(private val entry: KitEntry, private val write: (Double) -> Unit) : KitEntry by entry {
    override fun press(key: KitKey) {
        entry.press(key)
        entry.value?.let(write)
    }

    override fun calculate(on: Boolean): Boolean = entry.calculate(on).also { entry.value?.let(write) }
}

/** [entry] with its results in the draft: 0 and a minus are no limit. */
@Composable
internal fun written(
    entry: KitEntry,
    isTo: Boolean,
    filter: TransactionFilter,
    onChange: (TransactionFilter) -> Unit,
): KitEntry {
    val draft by rememberUpdatedState(filter)
    val change by rememberUpdatedState(onChange)
    return remember(entry, isTo) {
        WrittenEntry(entry) { value ->
            val limit = value.takeIf { it > 0 }?.let(BigDecimal::valueOf)
            val old = if (isTo) draft.maxAmount else draft.minAmount
            if (limit != old) {
                change(if (isTo) draft.copy(maxAmount = limit) else draft.copy(minAmount = limit))
            }
        }
    }
}

/** The number of the box that is opened or left: the next digit starts a new one. */
internal fun KitEntry.sync(limit: BigDecimal?): Unit = set(limit?.toDouble() ?: 0.0)

/** Two boxes, the keys at the bottom. */
@Composable
internal fun AmountPart(
    memory: SheetMemory,
    filter: TransactionFilter,
    report: ReportRows,
    onChange: (TransactionFilter) -> Unit,
) {
    val active = if (memory.isTo) report.to else report.from
    val entry = written(active, memory.isTo, filter, onChange)

    fun pick(isTo: Boolean) {
        if (isTo == memory.isTo) return
        if (active.isCalculating) entry.toggleCalculator()
        if (isTo) report.to.sync(filter.maxAmount) else report.from.sync(filter.minAmount)
        memory.isTo = isTo
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val room = maxHeight
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Column(Modifier.heightIn(min = room), verticalArrangement = Arrangement.SpaceBetween) {
                Row(
                    Modifier.fillMaxWidth().padding(top = BoxTop),
                    horizontalArrangement = Arrangement.spacedBy(BoxGap),
                ) {
                    AmountBox(
                        label = stringResource(R.string.k3_common_from),
                        limit = filter.minAmount,
                        entry = report.from,
                        isActive = !memory.isTo,
                        modifier = Modifier.weight(1f),
                    ) { pick(false) }
                    AmountBox(
                        label = stringResource(R.string.k3_common_until),
                        limit = filter.maxAmount,
                        entry = report.to,
                        isActive = memory.isTo,
                        modifier = Modifier.weight(1f),
                    ) { pick(true) }
                }
                Keypad(entry, hasUse = false)
            }
        }
    }
}

/** "Dari" and its number, "Bebas" without one. The active box shows what is typed, also a calculation. */
@Composable
private fun AmountBox(
    label: String,
    limit: BigDecimal?,
    entry: KitEntry,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = Kit.colors
    val locale: Locale = kitLocale()
    val isTyped = isActive && (entry.isCalculating || entry.isTouched && entry.text.isNotEmpty())
    val number = if (isTyped) {
        limitSymbol(entry.currency) + entry.text
    } else {
        limit?.let { filterAmount(it, entry.currency, locale) }
    }
    val shown = number ?: stringResource(R.string.k3_filter_any_amount)
    Column(
        modifier
            .background(colors.sf, KitRadius.Row)
            .then(if (isActive) Modifier.border(ActiveLine, colors.on, KitRadius.Row) else Modifier)
            .clickable(role = Role.Button, indication = null, interactionSource = null, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = "$label, $shown"
                selected = isActive
            }
            // Both boxes keep room for the line above and below, also without it
            .padding(horizontal = BoxSide, vertical = BoxPadding + ActiveLine),
    ) {
        BasicText(label, style = Kit.type.meta.copy(color = colors.on2), maxLines = 1)
        ShrinkingNumber(shown, Kit.type.popup.copy(color = if (number == null) colors.on2 else colors.on))
    }
}

/** One line that gets smaller down to .68, then shows its right end and fades at the left. */
@Composable
private fun ShrinkingNumber(text: String, style: TextStyle) {
    val measurer = rememberTextMeasurer()
    val natural = remember(measurer, text, style) { measurer.measure(text, style, maxLines = 1).size.width }
    val density = LocalDensity.current
    val height = NumberHeight * Kit.type.kb
    BoxWithConstraints(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.CenterStart) {
        val room = constraints.maxWidth
        val scale = (room / natural.toFloat()).coerceIn(SmallestNumber, 1f)
        val isCut = natural * SmallestNumber > room
        // Through dp, because sp does not grow evenly
        val size = with(density) { (style.fontSize.toDp() * scale).toSp() }
        BasicText(
            text = text,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isCut) Modifier.fadedLeft() else Modifier)
                .clipToBounds()
                .layout { measurable, limits ->
                    val placeable = measurable.measure(limits.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                    layout(limits.maxWidth, placeable.height) {
                        placeable.place(minOf(0, limits.maxWidth - placeable.width), 0)
                    }
                },
            style = style.copy(fontSize = size), // kit-ok: shrinks to .68, 9.3
            maxLines = 1,
            softWrap = false,
        )
    }
}

private fun Modifier.fadedLeft(): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}.drawWithContent {
    drawContent()
    drawRect(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, Color.Black), // kit-ok: a mask, not a color
            endX = NumberFade.toPx(),
        ),
        blendMode = BlendMode.DstIn,
    )
}

/** Without spaces at the ends and in small letters; adding it to one list takes it out of the other. */
internal fun TransactionFilter.withWord(typed: String, isExcluded: Boolean): TransactionFilter {
    val word = typed.trim().lowercase()
    if (word.isEmpty()) return this
    fun List<String>.without() = filterNot { it.equals(word, ignoreCase = true) }
    return if (isExcluded) {
        copy(words = words.without(), withoutWords = withoutWords.without() + word)
    } else {
        copy(words = words.without() + word, withoutWords = withoutWords.without())
    }
}

/** "Ada kata" and "Tanpa kata". */
@Composable
internal fun WordsPart(memory: SheetMemory, filter: TransactionFilter, onChange: (TransactionFilter) -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        WordGroup(
            label = stringResource(R.string.k3_filter_with_words),
            words = filter.words,
            typed = memory.typedWith,
            onType = { memory.typedWith = it },
            onAdd = {
                onChange(filter.withWord(memory.typedWith, isExcluded = false))
                memory.typedWith = ""
            },
            onRemove = { onChange(filter.without(FilterChipKey.Word(it, isExcluded = false))) },
        )
        Spacer(Modifier.height(GroupGap))
        WordGroup(
            label = stringResource(R.string.k3_filter_without_words),
            words = filter.withoutWords,
            typed = memory.typedWithout,
            onType = { memory.typedWithout = it },
            onAdd = {
                onChange(filter.withWord(memory.typedWithout, isExcluded = true))
                memory.typedWithout = ""
            },
            onRemove = { onChange(filter.without(FilterChipKey.Word(it, isExcluded = true))) },
        )
    }
}

/** Enter and the plus add, the keyboard stays. */
@Composable
private fun WordGroup(
    label: String,
    words: List<String>,
    typed: String,
    onType: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
) {
    Box(contentAlignment = Alignment.CenterEnd) {
        SheetField(
            value = typed,
            onChange = onType,
            placeholder = label,
            isMissing = false,
            max = WordMax,
            isNote = false,
            onDone = onAdd,
            modifier = Modifier.fillMaxWidth(),
            end = PlusRoom,
        )
        PlusButton(stringResource(R.string.k3_filter_add_a11y, label), onAdd)
    }
    if (words.isNotEmpty()) {
        FlowRow(
            modifier = Modifier.padding(top = WordsTop),
            horizontalArrangement = Arrangement.spacedBy(WordGap),
            verticalArrangement = Arrangement.spacedBy(WordGap),
        ) {
            words.forEach { word ->
                KitPill(
                    text = word,
                    onClick = { onRemove(word) },
                    endIcon = R.drawable.kit_x,
                    name = stringResource(R.string.k3_filter_remove_word_a11y, word),
                )
            }
        }
    }
}

@Composable
private fun PlusButton(name: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .padding(end = PlusSide)
            .size(KitSize.Touch)
            .kitPressScale(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.kit_plus),
            contentDescription = null,
            modifier = Modifier.size(KitSize.Icon),
            colorFilter = ColorFilter.tint(Kit.colors.on),
        )
    }
}

/** "Ada tag" and "Tanpa tag", with a search above more than 8 tags. A tag is in at most one of them. */
@Composable
internal fun TagsPart(
    memory: SheetMemory,
    filter: TransactionFilter,
    choices: FilterChoices,
    onChange: (TransactionFilter) -> Unit,
) {
    val deleted = stringResource(R.string.k3_filter_tag_deleted)
    val known = choices.tags.map { it.id }.toSet()
    // A deleted tag stays in the filter, so it can still be taken off here
    val gone = (filter.tags + filter.withoutTags).filterNot { it in known }
    val tags = choices.tags.map { it.id to it.name } + gone.map { it to null }
    val search = if (choices.tags.size > TagsBeforeSearch) memory.search.trim() else ""
    val found = tags.filter { (_, name) -> name.orEmpty().contains(search, ignoreCase = true) }

    Column(Modifier.fillMaxWidth()) {
        if (choices.tags.size > TagsBeforeSearch) {
            SheetField(
                value = memory.search,
                onChange = { memory.search = it },
                placeholder = stringResource(R.string.k3_filter_tag_hint),
                isMissing = false,
                max = WordMax,
                isNote = false,
                onDone = {},
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(SearchBelow))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            listOf(false, true).forEach { isExcluded ->
                val title = stringResource(
                    if (isExcluded) R.string.k3_filter_without_tag else R.string.k3_filter_with_tag
                )
                if (isExcluded) Spacer(Modifier.height(GroupGap))
                ChoiceSection(title) {
                    found.forEach { (id, name) ->
                        val text = name?.let { stringResource(R.string.k3_filter_tag, it) } ?: deleted
                        val chosen = if (isExcluded) filter.withoutTags else filter.tags
                        ChoicePill(text, id in chosen, spoken = "$title, ${name ?: deleted}") {
                            val now = chosen.toggled(id)
                            onChange(
                                if (isExcluded) {
                                    filter.copy(withoutTags = now, tags = filter.tags - (now - chosen))
                                } else {
                                    filter.copy(tags = now, withoutTags = filter.withoutTags - (now - chosen))
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
