package com.ivy.ui.kit.filter

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.domain.money.TransactionFilter
import com.ivy.ui.R
import com.ivy.ui.kit.frame.kitNarrowsButtons
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.SheetLink
import com.ivy.ui.kit.frame.kitInsets
import com.ivy.ui.kit.input.toggleCalculator
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.FixedEntry
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.TagUi
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.roundToInt

private val PartShift = 18.dp
private val TitleRow = 44.dp
private val CalculatorIcon = 23.dp
private val LinkToIcon = 4.dp
private const val PartMillis = 260
private const val SpokenAfter = 600L

/** The inner parts of [FilterSheet]. */
enum class FilterPage { All, Amount, Words, Tags }

/** What can be chosen, in the order of the user. The sheet adds "Tanpa kategori" at the end of [categories] itself. No [tags] = no row for them. */
@Immutable
class FilterChoices(
    val categories: List<CategoryUi>,
    val accounts: List<AccountUi>,
    val tags: List<TagUi> = emptyList(),
)

/**
 * The rows that only Laporan has. [period] = its name, [onPeriod] opens PeriodSheet in the place of this sheet. [from] and [to] = the two
 * amounts, `rememberKitEntry(draft id, value, currency, replaces = true)` of the page; the sheet presses them and writes each result through `onChange`.
 */
@Immutable
class ReportRows(
    val period: String,
    val onPeriod: () -> Unit,
    val countsTransfers: Boolean,
    val onCountsTransfers: (Boolean) -> Unit,
    val from: KitEntry = FixedEntry(),
    val to: KitEntry = FixedEntry(),
)

/** What the sheet keeps while it is open: the part shown, the box of Jumlah, what is typed and not added yet. */
@Stable
internal class SheetMemory(part: FilterPage, isTo: Boolean, with: String, without: String, search: String) {
    var part: FilterPage by mutableStateOf(part)
    var isTo: Boolean by mutableStateOf(isTo)
    var typedWith: String by mutableStateOf(with)
    var typedWithout: String by mutableStateOf(without)
    var search: String by mutableStateOf(search)

    /** A part that was changed comes in from the side, the first one is just there. */
    var hasMoved = false

    /** Changes the part. Jumlah starts on "Dari", or on "Sampai" when only that is filled. */
    fun open(next: FilterPage, filter: TransactionFilter, report: ReportRows?) {
        if (report != null) {
            val shown = if (isTo) report.to else report.from
            if (part == FilterPage.Amount && shown.isCalculating) shown.toggleCalculator()
            if (next == FilterPage.Amount) {
                isTo = filter.minAmount == null && filter.maxAmount != null
                if (isTo) report.to.sync(filter.maxAmount) else report.from.sync(filter.minAmount)
            }
        }
        hasMoved = true
        part = next
    }

    /** What is typed in "Kata" and not added yet counts too. */
    fun withTyped(filter: TransactionFilter): TransactionFilter {
        val typed = filter.withWord(typedWith, isExcluded = false).withWord(typedWithout, isExcluded = true)
        forgetTyped()
        return typed
    }

    fun forgetTyped() {
        typedWith = ""
        typedWithout = ""
    }

    companion object {
        val Saver = listSaver<SheetMemory, Any>(
            save = { listOf(it.part.ordinal, it.isTo, it.typedWith, it.typedWithout, it.search) },
            restore = {
                SheetMemory(
                    part = FilterPage.entries[it[0] as Int],
                    isTo = it[1] as Boolean,
                    with = it[2] as String,
                    without = it[3] as String,
                    search = it[4] as String,
                )
            },
        )
    }
}

/**
 * [filter] = the draft, kept by the ViewModel: every change comes through [onChange], [onUse] applies it, [onDismiss] throws it away.
 * Its `range` is not used here. [report] null = Kategori and Tren: only categories and accounts.
 * [button] = "Lihat 28 transaksi", "Nggak ketemu" ([canUse] false) or "Pakai". [page] = open on an inner part, for a snapshot.
 */
@Composable
fun FilterSheet(
    filter: TransactionFilter,
    choices: FilterChoices,
    button: String,
    onChange: (TransactionFilter) -> Unit,
    onUse: () -> Unit,
    onDismiss: () -> Unit,
    canUse: Boolean = true,
    report: ReportRows? = null,
    page: FilterPage = FilterPage.All,
) {
    val memory = rememberSaveable(saver = SheetMemory.Saver) {
        SheetMemory(page, filter.minAmount == null && filter.maxAmount != null, "", "", "")
    }
    val draft by rememberUpdatedState(filter)
    val allScroll = rememberScrollState()

    fun open(part: FilterPage) = memory.open(part, draft, report)

    KitSheet(
        title = partTitle(memory.part),
        onDismiss = onDismiss,
        scrolls = false,
        onBack = if (memory.part == FilterPage.All) null else ({ open(FilterPage.All) }),
        afterBack = 2.dp,
        action = { PartActions(memory, filter, onChange, report) },
        button = {
            UseButton(button, canUse) {
                val typed = memory.withTyped(draft)
                if (typed != draft) onChange(typed)
                onUse()
            }
        },
    ) {
        // A snapshot has nobody to go back with
        if (memory.part != FilterPage.All && !LocalInspectionMode.current) {
            BackHandler { open(FilterPage.All) }
        }
        SamePlace(
            isMain = memory.part == FilterPage.All,
            modifier = comingIn(memory),
            main = { FilterAll(filter, choices, report, allScroll, onChange, ::open) },
            inner = {
                when (memory.part) {
                    FilterPage.All -> Unit
                    FilterPage.Amount -> if (report != null) AmountPart(memory, filter, report, onChange)
                    FilterPage.Words -> WordsPart(memory, filter, onChange)
                    FilterPage.Tags -> TagsPart(memory, filter, choices, onChange)
                }
            },
        )
    }
}

@Composable
private fun partTitle(part: FilterPage): String = stringResource(
    when (part) {
        FilterPage.All -> R.string.k3_common_filter
        FilterPage.Amount -> R.string.k3_common_amount
        FilterPage.Words -> R.string.k3_filter_words
        FilterPage.Tags -> R.string.k3_common_tag
    }
)

/** "Hapus semua", or "Hapus" of one part and the calculator. A link is only there while there is something to clear. */
@Composable
private fun PartActions(
    memory: SheetMemory,
    filter: TransactionFilter,
    onChange: (TransactionFilter) -> Unit,
    report: ReportRows?,
) {
    if (hasSomething(memory.part, filter, report)) {
        val all = memory.part == FilterPage.All
        SheetLink(
            text = stringResource(if (all) R.string.k3_common_clear_all else R.string.k3_common_delete),
            onClick = { clearPart(memory, filter, onChange, report) },
            // Before the calculator the two touch areas share 4
            modifier = if (memory.part == FilterPage.Amount) Modifier.offset(x = LinkToIcon) else Modifier,
            isSmall = true,
        )
    }
    if (memory.part == FilterPage.Amount && report != null) {
        val entry = written(if (memory.isTo) report.to else report.from, memory.isTo, filter, onChange)
        BarIcon(
            icon = R.drawable.kit_b_calc,
            description = stringResource(R.string.k3_input_calculator),
            onClick = { entry.toggleCalculator() },
            size = CalculatorIcon,
            isOn = entry.isCalculating,
        )
    }
}

/** Whether the part has anything to clear; the period is not cleared. */
private fun hasSomething(part: FilterPage, filter: TransactionFilter, report: ReportRows?): Boolean =
    when (part) {
        FilterPage.All -> filter.copy(range = null) != TransactionFilter() || report?.countsTransfers == true
        FilterPage.Amount -> filter.minAmount != null || filter.maxAmount != null
        FilterPage.Words -> filter.words.isNotEmpty() || filter.withoutWords.isNotEmpty()
        FilterPage.Tags -> filter.tags.isNotEmpty() || filter.withoutTags.isNotEmpty()
    }

private fun clearPart(
    memory: SheetMemory,
    filter: TransactionFilter,
    onChange: (TransactionFilter) -> Unit,
    report: ReportRows?,
) {
    if (memory.part == FilterPage.All || memory.part == FilterPage.Amount) {
        report?.from?.sync(null)
        report?.to?.sync(null)
    }
    if (memory.part == FilterPage.All || memory.part == FilterPage.Words) memory.forgetTyped()
    if (memory.part == FilterPage.All) report?.onCountsTransfers?.invoke(false)
    onChange(
        when (memory.part) {
            FilterPage.All -> TransactionFilter(range = filter.range)
            FilterPage.Amount -> filter.copy(minAmount = null, maxAmount = null)
            FilterPage.Words -> filter.copy(words = emptyList(), withoutWords = emptyList())
            FilterPage.Tags -> filter.copy(tags = emptySet(), withoutTags = emptySet())
        }
    )
}

/** "Lihat 28 transaksi". TalkBack hears the new number once it has settled. */
@Composable
private fun UseButton(text: String, canUse: Boolean, onUse: () -> Unit) {
    var spoken by remember { mutableStateOf(text) }
    LaunchedEffect(text) {
        if (spoken != text) {
            delay(SpokenAfter)
            spoken = text
        }
    }
    val said = Modifier.semantics {
        liveRegion = LiveRegionMode.Polite
        contentDescription = spoken
    }
    if (canUse) {
        KitButton(text, onUse, said)
    } else {
        // "Nggak ketemu": darker words than a button that is only off
        val narrowed = if (kitNarrowsButtons()) {
            said.fillMaxWidth().wrapContentWidth().widthIn(max = KitSize.MaxButton)
        } else {
            said
        }
        Box(
            narrowed
                .fillMaxWidth()
                .heightIn(min = KitSize.Button)
                .background(Kit.colors.sf, KitRadius.Button)
                .semantics {
                    role = Role.Button
                    disabled()
                }
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = text,
                style = Kit.type.button.copy(color = Kit.colors.on2, textAlign = TextAlign.Center),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A part comes in from 18 at the right, the way back from the left. */
@Composable
private fun comingIn(memory: SheetMemory): Modifier {
    val part = memory.part
    val there = remember(part) { Animatable(if (memory.hasMoved) 0f else 1f) }
    LaunchedEffect(there) { there.animateTo(1f, kitTween(PartMillis)) }
    return Modifier.graphicsLayer {
        val side = if (part == FilterPage.All) -1 else 1
        translationX = side * (1f - there.value) * PartShift.toPx()
        alpha = there.value
    }
}

/**
 * [main] or [inner] in a sheet of one height: [main] is measured also while it is not placed, and [inner] gets its
 * height. Less the 4 that a title with the arrow back is higher, and less the keyboard, which [main] never has.
 */
@Composable
private fun SamePlace(
    isMain: Boolean,
    main: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    inner: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val title = Kit.type.sheet
    val navigation = kitInsets().nav
    val keyboard = (WindowInsets.ime.getBottom(density) - with(density) { navigation.roundToPx() }).coerceAtLeast(0)
    val higher = with(density) {
        val line = (title.fontSize.toPx() * title.lineHeight.value).roundToInt()
        max(KitSize.Touch.roundToPx(), line) - max(TitleRow.roundToPx(), line)
    }
    Layout(contents = listOf(main, { Box { inner() } }), modifier = modifier) { (mains, inners), constraints ->
        val less = if (isMain) 0 else higher + keyboard
        val whole = mains.first().measure(constraints.copy(minHeight = 0, maxHeight = constraints.maxHeight + less))
        val shown = if (isMain) {
            whole
        } else {
            val height = (whole.height - less).coerceAtLeast(0)
            inners.first().measure(constraints.copy(minHeight = height, maxHeight = height))
        }
        layout(shown.width, shown.height) { shown.place(0, 0) }
    }
}
