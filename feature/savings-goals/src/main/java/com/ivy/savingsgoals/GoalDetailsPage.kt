package com.ivy.savingsgoals

import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight // kit-ok: for the styles below
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.JAR_MS
import com.ivy.ui.kit.benda.JarMotion
import com.ivy.ui.kit.benda.rememberObjectClock
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitButtonKind
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.model.AccountUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

private const val JarWidth = 284
private const val ValueLine = 1.25f
private const val ValueSize = 17
private const val ValueSpacing = -.025f
private const val JarShrink = 200
private const val SmallestJar = 200
private const val CellHeight = 34
private const val CellHeightPerFont = 18
private const val AfterSheet = 240
private const val LoadingSample = "0.000.000"
private val ValueWeight = FontWeight.SemiBold // kit-ok: of the numbers under the jar
private val JarTop = 8.dp
private val CellsTop = 12.dp
private val CellsBottom = 18.dp
private val CellGap = 4.dp
private val ColumnGap = 12.dp
private val TallGap = 14.dp
private val CellSide = 6.dp
private val CellPadding = 4.dp
private val CellSpare = 12.dp
private val ButtonGap = 8.dp
private val ButtonSpare = 32.dp

/** What the page of one goal does outside itself. */
internal class GoalActions(
    val back: () -> Unit,
    val change: ((SavingsGoalEntity) -> SavingsGoalEntity) -> Unit,
    val delete: (SavingsGoalEntity) -> Unit,
    /** After money was taken: of this account, this much. */
    val taken: (UUID, Double) -> Unit,
    /** A new transfer from, to, amount. */
    val transfer: (UUID, UUID, Double?) -> Unit,
)

/** What can be open over the page. */
internal enum class GoalSheet { None, Money, Name, Icon, Target, Deadline, PerMonth, Account, Delete }

/** How the sheet of Nabung and Ambil opens. */
internal data class MoneyStart(val isTaking: Boolean, val amount: Double)

/** One number under the jar. [onClick] null = it cannot be changed. */
internal data class CellUi(
    val label: String,
    val value: String,
    val isQuiet: Boolean,
    val isMoney: Boolean,
    val onClick: (() -> Unit)?,
)

/** [goal] null = still loading. [opened] and [start] are for the pictures. */
@Composable
internal fun GoalDetailsPage(
    data: GoalsData?,
    goal: SavingsGoalEntity?,
    actions: GoalActions,
    opened: GoalSheet = GoalSheet.None,
    start: MoneyStart = MoneyStart(isTaking = false, amount = 0.0),
) {
    var sheet by rememberSaveable { mutableStateOf(opened) }
    var isTaking by rememberSaveable { mutableStateOf(start.isTaking) }
    var prefill by rememberSaveable { mutableDoubleStateOf(start.amount) }
    var runs by remember { mutableIntStateOf(0) }
    var oldPart by remember { mutableDoubleStateOf(0.0) }
    val clock = rememberObjectClock(key = runs, total = JAR_MS, play = runs > 0, wait = AfterSheet)
    val run = if (runs > 0 && !Kit.calm) {
        JarRun(JarMotion(oldPart) { clock() }, oldPart)
    } else {
        null
    }
    val account = goal?.let { data?.account(it.accountId) }
    val currency = account?.currency ?: data?.base.orEmpty()

    fun open(next: GoalSheet) {
        if (goal != null) sheet = next
    }

    fun openMoney(taking: Boolean) {
        isTaking = taking
        prefill = if (taking) goal?.kept ?: 0.0 else 0.0
        open(GoalSheet.Money)
    }

    KitPage(
        bar = {
            KitBar(
                title = goal?.name.orEmpty(),
                onBack = actions.back,
                mini = goal?.let { money(it.kept, currency) },
                onTitle = { open(GoalSheet.Name) },
                hasArrow = false,
            ) {
                BarIcon(
                    icon = R.drawable.kit_b_trash,
                    description = stringResource(
                        R.string.k3_goal_a11y_delete,
                        goal?.name.orEmpty()
                    ),
                    onClick = { open(GoalSheet.Delete) },
                )
            }
        }
    ) {
        if (data == null || goal == null || account == null) {
            item(key = "number") {
                BigNumber(
                    value = null,
                    label = stringResource(R.string.k3_goal_saved),
                    loadingText = LoadingSample,
                    isLabelLoading = true
                )
            }
            item(key = "jar") { BigJar(null, currency, run, onClick = {}) }
        } else {
            item(key = "number") { SavedNumber(data, afterSheet(goal), account) }
            item(key = "jar") { BigJar(goal, currency, run) { openMoney(taking = false) } }
            item(key = "cells") { Cells(afterSheet(goal), account, ::open) }
            buttons(goal, onSave = { openMoney(false) }, onUse = { openMoney(true) })
        }
    }

    if (data != null && goal != null && account != null) {
        GoalSheets(
            data = data,
            goal = goal,
            account = account,
            sheet = sheet,
            isTaking = isTaking,
            prefill = prefill,
            actions = actions,
            onSheet = { sheet = it },
            onSwap = { isTaking = !isTaking },
            onMoney = {
                oldPart = goal.part()
                runs++
            },
        )
    }
}

/** The number and the cells change together with the jar, when the sheet of Nabung is down. */
@Composable
private fun afterSheet(goal: SavingsGoalEntity): SavingsGoalEntity {
    val isCalm = Kit.calm
    var kept by remember(goal.id) { mutableDoubleStateOf(goal.kept) }
    LaunchedEffect(goal.kept) {
        if (kept != goal.kept && !isCalm) delay(AfterSheet.toLong())
        kept = goal.kept
    }
    return if (kept == goal.kept) goal else goal.copy(saved = kept)
}

@Composable
private fun SavedNumber(data: GoalsData, goal: SavingsGoalEntity, account: AccountUi) {
    val balance = account.balance ?: 0.0
    val isShort = data.savedIn(account.id).toDouble() - balance >= 1
    val label = when {
        LocalAmountsHidden.current -> stringResource(R.string.k3_goal_saved)
        isShort -> stringResource(
            R.string.k3_goal_short_account,
            account.name,
            money(balance.coerceAtLeast(0.0), account.currency)
        )

        goal.kept >= goal.amount -> stringResource(R.string.k3_goal_done)
        else -> stringResource(R.string.k3_goal_saved)
    }
    BigNumber(value = goal.kept, label = label, currency = account.currency, rises = true)
}

@Composable
private fun BigJar(
    goal: SavingsGoalEntity?,
    currency: String,
    run: JarRun?,
    onClick: () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val width = max(SmallestJar.dp, (JarWidth - JarShrink * (fontScale - 1)).dp)
    val spoken = goal?.let {
        val title = stringResource(R.string.k3_goal_a11y_save_to, it.name)
        if (LocalAmountsHidden.current) {
            title
        } else {
            stringResource(
                R.string.k3_goal_a11y_item,
                title,
                percentOf(it.part()),
                money(it.kept, currency),
                money(it.amount, currency),
            )
        }
    }.orEmpty()
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = JarTop),
        contentAlignment = Alignment.Center,
    ) {
        GoalJar(
            goal = goal,
            z = singleStickerScale(fontScale),
            modifier = Modifier
                .width(width)
                .sharedFly(goal?.let { "tg-${it.id}" })
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                )
                .clearAndSetSemantics {
                    contentDescription = spoken
                    onClick {
                        onClick()
                        true
                    }
                },
            run = run,
        )
    }
}

@Composable
private fun Cells(
    goal: SavingsGoalEntity,
    account: AccountUi,
    open: (GoalSheet) -> Unit,
) {
    val cells = persistentListOf(
        CellUi(
            label = stringResource(R.string.k3_goal_target),
            value = money(goal.amount, account.currency),
            isQuiet = false,
            isMoney = true,
            onClick = { open(GoalSheet.Target) },
        ),
        deadlineCell(goal) { open(GoalSheet.Deadline) },
        paceCell(goal, account.currency) { open(GoalSheet.PerMonth) },
        CellUi(
            label = stringResource(R.string.k3_common_account),
            value = account.name,
            isQuiet = false,
            isMoney = false,
            onClick = { open(GoalSheet.Account) },
        ),
    )
    CellGrid(cells)
}

@Composable
private fun deadlineCell(goal: SavingsGoalEntity, onClick: () -> Unit): CellUi {
    val month = goal.month()
    val isPast = month != null && month < YearMonth.from(kitNow()) && goal.kept < goal.amount
    val value = when {
        month == null -> stringResource(R.string.k3_common_none)
        isPast -> stringResource(R.string.k3_goal_deadline_past, monthName(month))
        else -> monthName(month)
    }
    return CellUi(
        label = stringResource(R.string.k3_goal_deadline),
        value = value,
        isQuiet = false,
        isMoney = true,
        onClick = onClick,
    )
}

/** Hidden, a full goal reads like one that is not full. */
@Composable
private fun paceCell(goal: SavingsGoalEntity, currency: String, onClick: () -> Unit): CellUi {
    val today: LocalDate = kitNow().toLocalDate()
    val pace = pace(goal, currency, today)
    val isReached = goal.kept >= goal.amount
    val month = goal.month()
    val isCovered = LocalAmountsHidden.current && isReached
    val (label, value) = when {
        isCovered && month != null && month >= YearMonth.from(today) ->
            R.string.k3_common_per_month to 0.0

        isCovered -> R.string.k3_goal_missing to 0.0
        pace is Pace.Extra -> R.string.k3_goal_extra to pace.value
        pace is Pace.PerMonth -> R.string.k3_common_per_month to pace.value
        else -> R.string.k3_goal_missing to (pace as Pace.Missing).value
    }
    return CellUi(
        label = stringResource(label),
        value = money(value, currency),
        isQuiet = pace is Pace.Missing && pace.value == 0.0 && !isCovered,
        isMoney = true,
        onClick = onClick.takeIf { pace is Pace.PerMonth },
    )
}

/** Two columns, or one if a number does not fit in half of the page. Money never wraps. */
@Composable
private fun CellGrid(cells: ImmutableList<CellUi>) {
    val k = Kit.window.k
    val valueStyle = Kit.type.style(ValueSize, k, ValueLine, ValueWeight, ValueSpacing, tabular = true)
    val labelStyle = Kit.type.sub.copy(color = Kit.colors.on2)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(top = CellsTop, bottom = CellsBottom)
    ) {
        val column = (maxWidth - ColumnGap) / 2
        val isTall = cells.filter { it.isMoney }.any {
            val width = measurer.measure(it.value, valueStyle, maxLines = 1).size.width
            with(density) { width.toDp() } > column - CellSpare
        }
        val height = (CellHeight + CellHeightPerFont * density.fontScale).dp
        Column(verticalArrangement = Arrangement.spacedBy(CellGap)) {
            if (isTall) {
                cells.forEach { TallCell(it, height, labelStyle, valueStyle) }
            } else {
                cells.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(ColumnGap)) {
                        pair.forEach {
                            Cell(it, height, labelStyle, valueStyle, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Cell(
    cell: CellUi,
    height: Dp,
    labelStyle: TextStyle,
    valueStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val color = if (cell.isQuiet) Kit.colors.on2 else Kit.colors.on
    Column(
        modifier
            .heightIn(min = height)
            .then(tapped(cell.onClick))
            .padding(horizontal = CellSide, vertical = CellPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(text = cell.label, style = labelStyle.copy(textAlign = TextAlign.Center))
        BasicText(
            text = cell.value,
            style = valueStyle.copy(color = color, textAlign = TextAlign.Center),
            maxLines = 2,
        )
    }
}

@Composable
private fun TallCell(cell: CellUi, height: Dp, labelStyle: TextStyle, valueStyle: TextStyle) {
    val color = if (cell.isQuiet) Kit.colors.on2 else Kit.colors.on
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .then(tapped(cell.onClick))
            .padding(vertical = CellPadding),
        horizontalArrangement = Arrangement.spacedBy(TallGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text = cell.label, style = labelStyle)
        BasicText(
            text = cell.value,
            modifier = Modifier.weight(1f),
            style = valueStyle.copy(color = color, textAlign = TextAlign.End),
            maxLines = 2,
        )
    }
}

@Composable
private fun tapped(onClick: (() -> Unit)?): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return if (onClick == null) {
        Modifier.semantics(mergeDescendants = true) {}
    } else {
        Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
    }
}

/** "Nabung", and "Pakai uangnya" when the goal is full. */
private fun LazyListScope.buttons(
    goal: SavingsGoalEntity,
    onSave: () -> Unit,
    onUse: () -> Unit,
) {
    item(key = "buttons") {
        val isFull = goal.kept >= goal.amount && !LocalAmountsHidden.current
        val save = stringResource(R.string.k3_goal_save)
        if (isFull) {
            UseButtons(save, onSave, onUse)
        } else {
            KitButton(text = save, onClick = onSave)
        }
    }
}

/** Each one as wide as its text, the rest of the width split between them. Too narrow: stacked. */
@Composable
private fun UseButtons(save: String, onSave: () -> Unit, onUse: () -> Unit) {
    val use = stringResource(R.string.k3_goal_use)
    val style = Kit.type.button
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    fun widthOf(text: String): Dp = with(density) {
        measurer.measure(text, style, maxLines = 1).size.width.toDp()
    } + ButtonSpare
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val first = widthOf(save)
        val second = widthOf(use)
        val rest = maxWidth - first - second - ButtonGap
        if (rest >= 0.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(ButtonGap)) {
                KitButton(save, onSave, Modifier.width(first + rest / 2), KitButtonKind.Alt)
                KitButton(use, onUse, Modifier.width(second + rest / 2))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(ButtonGap)) {
                KitButton(save, onSave, kind = KitButtonKind.Alt)
                KitButton(use, onUse)
            }
        }
    }
}
