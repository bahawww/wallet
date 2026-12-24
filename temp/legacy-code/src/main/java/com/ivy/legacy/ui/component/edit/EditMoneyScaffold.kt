package com.ivy.legacy.ui.component.edit

import android.annotation.SuppressLint
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.legacy.ui.component.pressScale
import com.ivy.legacy.utils.amountToDoubleOrNull
import com.ivy.legacy.utils.formatForInput
import com.ivy.ui.R
import com.ivy.ui.component.BackButton
import com.ivy.ui.component.ConnectedChoice
import com.ivy.wallet.ui.theme.modal.edit.AmountInput
import com.ivy.wallet.ui.theme.modal.edit.CalculatorModal

/** The one main action of an edit screen. */
data class EditAction(
    val label: String,
    @param:DrawableRes val icon: Int,
    val testTag: String,
    val onClick: () -> Unit,
)

/**
 * What [EditMoneyScaffold] shows.
 *
 * @param types an empty list hides the type switch.
 * @param actions icon buttons of an existing entry. A new entry has the type switch in their place.
 * @param isAmountKnown false while an existing entry loads. Its action does not look disabled then.
 * @param contentAlpha of a [content] that comes later than the rest.
 */
@Suppress("LongParameterList")
class EntryContent(
    val type: TransactionType,
    val types: List<TransactionType>,
    val onTypeChange: (TransactionType) -> Unit,
    val amount: Double,
    val currency: String,
    val entry: AmountEntry,
    val action: EditAction,
    val onBack: () -> Unit,
    val actions: (@Composable RowScope.() -> Unit)?,
    val convertedAmount: String? = null,
    val isAmountKnown: Boolean = true,
    val contentAlpha: () -> Float = { 1f },
    val content: @Composable ColumnScope.() -> Unit,
)

// Between the system bars. At the regular sizes the title and the date of a new entry end at 441dp and
// the open keypad takes 352dp, so below 793dp it would cut them off. The compact sizes need 697dp.
private val COMPACT_HEIGHT = 800.dp
private val LANDSCAPE_HEIGHT = 480.dp

private fun BoxWithConstraintsScope.isLandscapeEntry(): Boolean =
    maxHeight < LANDSCAPE_HEIGHT && maxWidth > maxHeight

/** Whether the first rows only fit above the keypad at the compact sizes. Never in landscape. */
@Composable
fun BoxWithConstraintsScope.isCompactEntry(): Boolean {
    val bars = WindowInsets.systemBars.asPaddingValues()
    val height = maxHeight - bars.calculateTopPadding() - bars.calculateBottomPadding()
    return height < COMPACT_HEIGHT && !isLandscapeEntry()
}

/**
 * Frame of the screens that enter money: the amount on top, the choices below it, and the keypad
 * and the main action where the thumb is. In a low window the keypad moves to the side.
 *
 * @param loadedAlpha of the parts that are not there before the entry is loaded.
 */
@Suppress("LongMethod")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoxWithConstraintsScope.EditMoneyScaffold(
    shown: EntryContent,
    modifier: Modifier = Modifier,
    loadedAlpha: () -> Float = { 1f },
) {
    // The slots below capture these and not the whole content, so that only what changed recomposes
    val type = shown.type
    val types = shown.types
    val amount = shown.amount
    val currency = shown.currency
    val entry = shown.entry
    val action = shown.action
    val onBack = shown.onBack
    val actions = shown.actions
    val convertedAmount = shown.convertedAmount
    val isAmountKnown = shown.isAmountKnown
    val contentAlpha = shown.contentAlpha
    val content = shown.content
    val latestOnTypeChange = rememberUpdatedState(shown.onTypeChange)
    val onTypeChange: (TransactionType) -> Unit = { latestOnTypeChange.value(it) }

    val isLandscape = isLandscapeEntry()
    val isCompact = isCompactEntry()
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    var calculatorVisible by remember(entry) { mutableStateOf(false) }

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
            isAmountKnown = isAmountKnown,
            action = action
        )
    }

    Row(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.weight(1f),
            contentWindowInsets = barInsets,
            topBar = {
                TopAppBar(
                    expandedHeight = if (isCompact) 56.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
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
                    actions = {
                        if (actions != null) {
                            Row(
                                modifier = Modifier.graphicsLayer { alpha = loadedAlpha() },
                                verticalAlignment = Alignment.CenterVertically,
                                content = actions
                            )
                        }
                    },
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
                    modifier = Modifier.graphicsLayer {
                        // The amount of a new entry is there from the start
                        alpha = if (actions == null) 1f else loadedAlpha()
                    },
                    type = type,
                    amount = amount,
                    currency = currency,
                    entry = entry,
                    convertedAmount = convertedAmount,
                    minHeight = when {
                        isLandscape -> 64.dp
                        isCompact -> 56.dp
                        else -> 80.dp
                    },
                    onClick = {
                        focusManager.clearFocus()
                        entry.open()
                    },
                    onCalculator = {
                        focusManager.clearFocus()
                        calculatorVisible = true
                    }
                )
                Column(
                    modifier = Modifier.graphicsLayer { alpha = loadedAlpha() * contentAlpha() },
                    content = content
                )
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
            entry.replace(it.formatForInput(currency))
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
    isAmountKnown: Boolean,
    action: EditAction,
    modifier: Modifier = Modifier,
) {
    val spacing = when {
        isLandscape -> 12.dp
        isCompact -> 8.dp
        else -> 16.dp
    }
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
                .padding(vertical = spacing)
        ) {
            AnimatedVisibility(visible = entry.isOpen) {
                AmountInput(
                    modifier = Modifier.padding(bottom = spacing),
                    currency = currency,
                    amount = entry.inputText(amount, currency),
                    isFirstInput = entry.isFirstKey,
                    keyHeight = if (isCompact || isLandscape) 48.dp else 56.dp,
                    setAmount = entry::type
                )
            }
            val interactionSource = remember { MutableInteractionSource() }
            Button(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .pressScale(interactionSource)
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag(action.testTag),
                enabled = !isAmountKnown || entry.value(amount) > 0,
                shapes = ButtonDefaults.shapes(),
                interactionSource = interactionSource,
                onClick = action.onClick
            ) {
                val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
                AnimatedContent(
                    targetState = action.icon to action.label,
                    transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
                    contentAlignment = Alignment.Center,
                    label = "action"
                ) { (icon, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            modifier = Modifier.size(ButtonDefaults.IconSize),
                            painter = painterResource(icon),
                            contentDescription = null
                        )
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(text = label, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

/**
 * What an edit screen shows of itself before its entry is loaded.
 * The type and the amount of a new entry can be entered already.
 */
@Suppress("LongParameterList")
class EntryFrame(
    val type: TransactionType,
    val types: List<TransactionType>,
    val isNew: Boolean,
    val action: EditAction,
    val onBack: () -> Unit,
    val amount: Double,
    val onAmountChange: (Double) -> Unit,
    val onTypeChange: (TransactionType) -> Unit,
    val isKeypadOpen: Boolean = isNew,
)

/**
 * The view models of the edit screens outlive them. [loaded] is null until the entry of this screen
 * is in the view model, and again once it holds another entry while this screen closes. Until then
 * the [frame] is there, so that the screen never opens empty. A closing screen keeps what it showed.
 * The frame and the [form] fill the same scaffold: a second one takes longer to build than a frame of
 * the opening movement. Only what the frame does not have fades in, and a new entry keeps what was
 * typed. The [form] returns its content and shows its dialogs itself.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@SuppressLint("ComposeModifierMissing")
@Suppress("ModifierMissing")
@Composable
fun <T : Any> BoxWithConstraintsScope.EntryForm(
    loaded: T?,
    frame: EntryFrame,
    form: @Composable BoxWithConstraintsScope.(T, AmountEntry) -> EntryContent,
) {
    val last = remember { Ref<T>() }
    loaded?.let { last.value = it }
    val state = last.value
    val entry = rememberAmountEntry(
        isNew = frame.isNew,
        openAtStart = frame.isKeypadOpen,
        onAmountChange = frame.onAmountChange
    )
    val alpha = animateFloatAsState(
        targetValue = if (state == null) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "form"
    )
    val shown = if (state != null) {
        form(state, entry)
    } else {
        EntryContent(
            type = frame.type,
            types = frame.types,
            onTypeChange = { if (frame.isNew) frame.onTypeChange(it) },
            amount = if (frame.isNew) frame.amount else 0.0,
            isAmountKnown = frame.isNew,
            currency = "",
            // The amount of an existing entry is not known yet, so nothing typed here is kept
            entry = if (frame.isNew) entry else rememberAmountEntry(isNew = false, onAmountChange = {}),
            action = frame.action,
            onBack = frame.onBack,
            // An existing entry has the type switch below the bar
            actions = if (frame.isNew) null else ({}),
            content = {}
        )
    }
    EditMoneyScaffold(
        shown = shown,
        modifier = if (state == null) Modifier.clearAndSetSemantics {} else Modifier,
        loadedAlpha = { alpha.value }
    )
}
