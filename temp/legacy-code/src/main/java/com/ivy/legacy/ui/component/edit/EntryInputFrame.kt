package com.ivy.legacy.ui.component.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.legacy.R as LegacyR
import com.ivy.ui.R
import com.ivy.ui.component.BarIconButton
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.PrimaryButton
import com.ivy.ui.component.WalletScaffold
import com.ivy.wallet.ui.theme.modal.edit.AmountKeypad
import com.ivy.wallet.ui.theme.modal.edit.CalculatorModal
import com.ivy.wallet.ui.theme.modal.edit.KeyHeight

private val PanelRadius = 28.dp
private val SmallKeyHeight = 48.dp

// Between the system bars. In a lower window the keypad would cover the row below the amount.
private val RegularHeight = 680.dp
private val LandscapeHeight = 480.dp

/** Of the width next to the keypad. The title and its icons need more than the keys. */
private const val ContentShare = 1.25f

/** The amount of the input and how it is saved. */
@Immutable
class EntryAmount(
    val entry: AmountEntry,
    val amount: Double,
    val currency: String,
    /** False while the entry loads */
    val canSave: Boolean,
    val saveTestTag: String,
    val onSave: () -> Unit,
    /** Only an amount in another currency than the totals needs to say which one it is */
    val shownCurrency: String? = null,
)

/**
 * Frame of the screens that enter money: the type and the amount on top, then a [choice] that has the
 * same height for every type, the rows, and the keypad where the thumb is. In a low window the keypad
 * is at the side.
 *
 * @param types an empty list hides the type.
 */
@Suppress("LongMethod", "LongParameterList")
@Composable
fun BoxWithConstraintsScope.EntryInputFrame(
    title: String,
    type: TransactionType,
    types: List<TransactionType>,
    amount: EntryAmount,
    rows: List<EntryRow>,
    onBack: () -> Unit,
    onTypeChange: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    choice: @Composable () -> Unit,
) {
    val entry = amount.entry
    val isLandscape = maxHeight < LandscapeHeight && maxWidth > maxHeight
    val bars = WindowInsets.systemBars.asPaddingValues()
    val height = maxHeight - bars.calculateTopPadding() - bars.calculateBottomPadding()
    val keyHeight = if (height < RegularHeight) SmallKeyHeight else KeyHeight
    var calculatorVisible by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    ) {
        WalletScaffold(
            modifier = Modifier.weight(ContentShare),
            title = title,
            onBack = onBack,
            actions = {
                actions()
                BarIconButton(
                    modifier = Modifier.testTag("btn_calculator"),
                    icon = R.drawable.ic_custom_calculator,
                    contentDescription = stringResource(R.string.calculator),
                    onClick = { calculatorVisible = true }
                )
            },
            bottomBar = {
                if (!isLandscape) {
                    KeypadPanel(
                        modifier = Modifier.fillMaxWidth(),
                        amount = amount,
                        keyHeight = keyHeight,
                        shape = RoundedCornerShape(topStart = PanelRadius, topEnd = PanelRadius),
                        bottomSpace = if (height < RegularHeight) 16.dp else 30.dp
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .padding(bottom = 24.dp)
            ) {
                if (types.isNotEmpty()) {
                    TypeChoice(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        type = type,
                        types = types,
                        onTypeChange = onTypeChange
                    )
                }
                NumberHeader(
                    modifier = Modifier
                        .padding(start = 16.dp, top = 20.dp, end = 16.dp)
                        .testTag("edit_amount_balance_row"),
                    label = stringResource(R.string.budget_amount),
                    currency = amount.shownCurrency
                ) { style, place ->
                    EnteredAmount(
                        modifier = place,
                        entry = entry,
                        amount = amount.amount,
                        currency = amount.currency,
                        style = style
                    )
                }
                choice()
                EntryRows(modifier = Modifier.padding(horizontal = 16.dp), rows = rows)
            }
        }
        if (isLandscape) {
            KeypadPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                amount = amount,
                keyHeight = SmallKeyHeight,
                shape = RoundedCornerShape(topStart = PanelRadius, bottomStart = PanelRadius),
                bottomSpace = 12.dp
            )
        }
    }

    CalculatorModal(
        initialAmount = if (calculatorVisible) {
            entry.value(amount.amount).takeIf { it != 0.0 }
        } else {
            null
        },
        visible = calculatorVisible,
        currency = amount.currency,
        dismiss = { calculatorVisible = false },
        onCalculation = { entry.replace(it.typed(amount.currency)) }
    )
}

/** Opens a new entry that has the same values. */
@Composable
fun CopyEntryButton(onClick: () -> Unit) {
    BarIconButton(
        modifier = Modifier.testTag("duplicate_button"),
        icon = LegacyR.drawable.ic_entry_copy,
        contentDescription = stringResource(R.string.duplicate),
        onClick = onClick
    )
}

@Composable
fun DeleteEntryButton(onClick: () -> Unit) {
    BarIconButton(
        modifier = Modifier.testTag("delete_button"),
        icon = LegacyR.drawable.ic_entry_trash,
        contentDescription = stringResource(R.string.delete),
        onClick = onClick
    )
}

@Composable
fun TypeChoice(
    type: TransactionType,
    types: List<TransactionType>,
    onTypeChange: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    ConnectedChoice(
        modifier = modifier,
        options = types,
        selected = type,
        onSelect = { if (it != type) onTypeChange(it) },
        testTag = { "modal_type_${it.name}" },
        label = {
            stringResource(
                when (it) {
                    TransactionType.INCOME -> R.string.income
                    TransactionType.EXPENSE -> R.string.expense
                    TransactionType.TRANSFER -> R.string.transfer
                }
            )
        }
    )
}

@Composable
private fun KeypadPanel(
    amount: EntryAmount,
    keyHeight: Dp,
    shape: RoundedCornerShape,
    bottomSpace: Dp,
    modifier: Modifier = Modifier,
) {
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val edgeSpace = if (keyHeight < KeyHeight) 8.dp else 12.dp
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.keypad, shape = shape) {
        Column(
            modifier = Modifier.padding(
                start = 16.dp,
                top = edgeSpace,
                end = 16.dp,
                bottom = maxOf(bottomSpace, navigationBar + edgeSpace)
            )
        ) {
            AmountKeypad(
                entry = amount.entry,
                amount = amount.amount,
                currency = amount.currency,
                keyHeight = keyHeight
            )
            SaveButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                amount = amount
            )
        }
    }
}

/** Follows the amount only from nothing to something. */
@Composable
private fun SaveButton(amount: EntryAmount, modifier: Modifier = Modifier) {
    val hasAmount by remember(amount.entry, amount.amount) {
        derivedStateOf { amount.entry.value(amount.amount) > 0 }
    }
    PrimaryButton(
        modifier = modifier.testTag(amount.saveTestTag),
        text = stringResource(R.string.save),
        enabled = amount.canSave && hasAmount,
        onClick = amount.onSave
    )
}
