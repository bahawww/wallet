package com.ivy.legacy.ui.component.edit

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.ui.component.ConnectedChoice
import com.ivy.legacy.utils.amountToDoubleOrNull
import com.ivy.legacy.utils.formatForInput
import com.ivy.ui.R
import com.ivy.ui.component.BackButton
import com.ivy.wallet.ui.theme.modal.edit.AmountInput
import com.ivy.wallet.ui.theme.modal.edit.CalculatorModal

/** The one main action of an edit screen. */
class EditAction(
    val label: String,
    @param:DrawableRes val icon: Int,
    val testTag: String,
    val onClick: () -> Unit,
)

private val COMPACT_HEIGHT = 700.dp
private val LANDSCAPE_HEIGHT = 480.dp

/**
 * Frame of the screens that enter money: the amount on top, the choices below it, and the keypad
 * and the main action where the thumb is. In a low window the keypad moves to the side.
 *
 * @param types an empty list hides the type switch.
 * @param actions icon buttons of an existing entry. A new entry has the type switch in their place.
 */
@Suppress("LongParameterList", "LongMethod")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoxWithConstraintsScope.EditMoneyScaffold(
    type: TransactionType,
    types: List<TransactionType>,
    onTypeChange: (TransactionType) -> Unit,
    amount: Double,
    currency: String,
    entry: AmountEntry,
    action: EditAction,
    onBack: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)?,
    modifier: Modifier = Modifier,
    convertedAmount: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isLandscape = maxHeight < LANDSCAPE_HEIGHT && maxWidth > maxHeight
    val isCompact = maxHeight < COMPACT_HEIGHT
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    var calculatorVisible by remember { mutableStateOf(false) }

    LaunchedEffect(scrollState, entry) {
        scrollState.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) entry.close()
        }
    }

    // In landscape the panel is between this pane and the navigation bar
    val barInsets = if (isLandscape) {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
            .exclude(WindowInsets.ime)
    } else {
        WindowInsets.systemBars
    }

    val panel: @Composable (Modifier) -> Unit = { panelModifier ->
        EntryPanel(
            modifier = panelModifier,
            amount = amount,
            currency = currency,
            entry = entry,
            isCompact = isCompact,
            isLandscape = isLandscape,
            action = action
        )
    }

    Row(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.weight(1f),
            contentWindowInsets = barInsets,
            topBar = {
                TopAppBar(
                    windowInsets = barInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                    title = {
                        if (actions == null && types.isNotEmpty()) {
                            TypeSwitch(
                                modifier = Modifier.padding(end = 12.dp),
                                type = type,
                                types = types,
                                onTypeChange = onTypeChange
                            )
                        }
                    },
                    navigationIcon = {
                        BackButton(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            onClick = onBack
                        )
                    },
                    actions = { actions?.invoke(this) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!isLandscape) {
                    panel(Modifier.fillMaxWidth())
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .padding(bottom = 16.dp)
            ) {
                if (actions != null && types.isNotEmpty()) {
                    TypeSwitch(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        type = type,
                        types = types,
                        onTypeChange = onTypeChange
                    )
                }
                AmountHero(
                    type = type,
                    amount = amount,
                    currency = currency,
                    entry = entry,
                    convertedAmount = convertedAmount,
                    minHeight = if (isCompact) 64.dp else 80.dp,
                    onClick = {
                        focusManager.clearFocus()
                        entry.open()
                    },
                    onCalculator = {
                        focusManager.clearFocus()
                        calculatorVisible = true
                    }
                )
                content()
            }
        }
        if (isLandscape) {
            panel(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }

    CalculatorModal(
        initialAmount = entry.inputText(amount, currency).amountToDoubleOrNull(),
        visible = calculatorVisible,
        currency = currency,
        dismiss = { calculatorVisible = false },
        onCalculation = {
            entry.open()
            entry.type(it.formatForInput(currency))
        }
    )
}

@Composable
private fun TypeSwitch(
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EntryPanel(
    amount: Double,
    currency: String,
    entry: AmountEntry,
    isCompact: Boolean,
    isLandscape: Boolean,
    action: EditAction,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = if (isLandscape) {
            MaterialTheme.shapes.extraLarge
        } else {
            MaterialTheme.shapes.extraLarge.copy(
                bottomStart = CornerSize(0.dp),
                bottomEnd = CornerSize(0.dp)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .then(
                    if (isLandscape) {
                        Modifier
                            .statusBarsPadding()
                            .verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = if (isCompact) 12.dp else 16.dp)
        ) {
            AnimatedVisibility(visible = entry.isOpen) {
                AmountInput(
                    modifier = Modifier.padding(bottom = if (isCompact) 12.dp else 16.dp),
                    currency = currency,
                    amount = entry.inputText(amount, currency),
                    keyHeight = if (isCompact) 48.dp else 56.dp,
                    setAmount = entry::type
                )
            }
            Button(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag(action.testTag),
                enabled = entry.value(amount) > 0,
                shapes = ButtonDefaults.shapes(),
                onClick = action.onClick
            ) {
                Icon(
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                    painter = painterResource(action.icon),
                    contentDescription = null
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(text = action.label, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
