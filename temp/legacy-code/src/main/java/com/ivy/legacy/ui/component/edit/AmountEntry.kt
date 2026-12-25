package com.ivy.legacy.ui.component.edit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.bigNumber
import com.ivy.design.system.growsLess
import com.ivy.design.system.income
import com.ivy.design.system.numberLabel
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.utils.amountToDoubleOrNull
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.formatForInput
import com.ivy.ui.R
import com.ivy.ui.motion.startOrigin

/**
 * The amount while it is typed on the keypad of the screen.
 * A new entry reports each key. An entry that is saved on every change reports the amount once,
 * when the keypad closes, so half of a number is never saved.
 */
@Stable
class AmountEntry internal constructor(
    private val draftState: MutableState<String?>,
    private val openState: MutableState<Boolean>,
    private val firstKeyState: MutableState<Boolean>,
    private val reportEachKey: Boolean,
    private val onAmountChange: (Double) -> Unit,
) {
    val draft: String? get() = draftState.value
    val isOpen: Boolean get() = openState.value

    /** The first key after the keypad opens starts a new number. */
    val isFirstKey: Boolean get() = firstKeyState.value

    fun open() {
        openState.value = true
    }

    fun type(text: String) {
        firstKeyState.value = false
        replace(text)
    }

    /** An amount that does not come from the keypad. */
    fun replace(text: String) {
        draftState.value = text
        if (reportEachKey) {
            onAmountChange(text.amountToDoubleOrNull() ?: 0.0)
        }
    }

    fun close() {
        val typed = draft?.amountToDoubleOrNull()
        if (!reportEachKey && typed != null && typed > 0) {
            onAmountChange(typed)
        }
        draftState.value = null
        openState.value = false
        firstKeyState.value = true
    }

    fun value(amount: Double): Double = draft?.let { it.amountToDoubleOrNull() ?: 0.0 } ?: amount
}

@Composable
fun rememberAmountEntry(
    isNew: Boolean,
    onAmountChange: (Double) -> Unit,
    openAtStart: Boolean = isNew,
): AmountEntry {
    val draft = rememberSaveable { mutableStateOf<String?>(null) }
    val open = rememberSaveable { mutableStateOf(openAtStart) }
    val firstKey = rememberSaveable { mutableStateOf(true) }
    val latestOnAmountChange = rememberUpdatedState(onAmountChange)
    return remember(isNew) {
        AmountEntry(
            draftState = draft,
            openState = open,
            firstKeyState = firstKey,
            reportEachKey = isNew,
            onAmountChange = { latestOnAmountChange.value(it) }
        )
    }
}

internal fun AmountEntry.inputText(amount: Double, currency: String): String =
    draft ?: amount.takeIf { it != 0.0 }?.formatForInput(currency).orEmpty()

private const val KickScale = 1.04f

/** The number that the screen is about. A tap opens the keypad. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AmountHeader(
    type: TransactionType,
    amount: Double,
    currency: String,
    entry: AmountEntry,
    convertedAmount: String?,
    minHeight: Dp,
    onClick: () -> Unit,
    onCalculator: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isZero = entry.value(amount) == 0.0
    val number = entry.draft?.ifEmpty { "0" } ?: if (isZero) "0" else amount.format(currency)
    val color by animateColorAsState(
        targetValue = when {
            isZero -> MaterialTheme.colorScheme.onSurfaceVariant
            type == TransactionType.INCOME -> MaterialTheme.colorScheme.income
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "amount color"
    )
    // A small kick for every new number. The first one is just shown, also when it was still loading:
    // the currency comes with it
    val kick = remember(currency) { Animatable(1f) }
    var shownNumber by remember(currency) { mutableStateOf(number) }
    val kickSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(number) {
        if (number != shownNumber) {
            shownNumber = number
            kick.snapTo(KickScale)
            kick.animateTo(1f, kickSpec)
        }
    }
    val layoutDirection = LocalLayoutDirection.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.edit),
                onClick = onClick
            )
            .testTag("edit_amount_balance_row")
            .heightIn(min = minHeight)
            .padding(start = 24.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row {
                FitAmountText(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .alignByBaseline()
                        .graphicsLayer {
                            scaleX = kick.value
                            scaleY = kick.value
                            transformOrigin = startOrigin(rtl = layoutDirection == LayoutDirection.Rtl)
                        },
                    text = number,
                    style = MaterialTheme.typography.bigNumber.growsLess(),
                    color = color
                )
                Text(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .alignByBaseline(),
                    text = currency,
                    style = MaterialTheme.typography.titleMedium.growsLess(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (convertedAmount != null) {
                Text(
                    text = convertedAmount,
                    style = MaterialTheme.typography.numberLabel.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(
            modifier = Modifier
                .padding(start = 8.dp)
                .testTag("btn_calculator"),
            onClick = onCalculator
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_custom_calculator),
                contentDescription = stringResource(R.string.calculator)
            )
        }
    }
}
