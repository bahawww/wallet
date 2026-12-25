package com.ivy.wallet.ui.theme.modal.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.design.system.growsLess
import com.ivy.design.system.tabularNumbers
import com.ivy.domain.di.FeaturesEntryPoint
import com.ivy.legacy.ui.component.edit.AmountEntry
import com.ivy.legacy.ui.component.edit.AmountKey
import com.ivy.legacy.ui.component.edit.usesDecimals
import com.ivy.legacy.utils.localDecimalSeparator
import com.ivy.ui.R
import dagger.hilt.android.EntryPointAccessors

internal val KeyHeight = 54.dp
private const val Thousands = "000"

/**
 * The keys of an [entry]. They only write to it, so none of them recomposes while the user types.
 * A long press on 000 is the decimal separator, for the rare amount that has decimals anyway.
 */
@Composable
internal fun AmountKeypad(
    entry: AmountEntry,
    amount: Double,
    currency: String,
    modifier: Modifier = Modifier,
    keyHeight: Dp = KeyHeight,
    decimalCountMax: Int = 2,
) {
    val press: (AmountKey) -> Unit = { entry.press(it, amount, currency, decimalCountMax) }
    val separator = localDecimalSeparator()
    KeypadRows(modifier) {
        keypadNumberRows().forEach { numbers ->
            KeypadRow {
                numbers.forEach { number ->
                    KeypadKey(
                        text = number,
                        testTag = "key_$number",
                        height = keyHeight,
                        onClick = { press(AmountKey.Digits(number)) }
                    )
                }
            }
        }
        KeypadRow {
            if (usesDecimals(currency)) {
                KeypadKey(
                    text = separator,
                    testTag = "key_decimal_separator",
                    height = keyHeight,
                    onClick = { press(AmountKey.Decimal) }
                )
            } else {
                KeypadKey(
                    text = Thousands,
                    testTag = "key_$Thousands",
                    height = keyHeight,
                    longClickLabel = separator,
                    onLongClick = { press(AmountKey.Decimal) },
                    onClick = { press(AmountKey.Digits(Thousands)) }
                )
            }
            KeypadKey(
                text = "0",
                testTag = "key_0",
                height = keyHeight,
                onClick = { press(AmountKey.Digits("0")) }
            )
            BackspaceKey(
                height = keyHeight,
                onClear = { press(AmountKey.Clear) },
                onClick = { press(AmountKey.Backspace) }
            )
        }
    }
}

/** Keypad digit rows, top to bottom. Follows the user's keypad layout setting. */
@Composable
internal fun keypadNumberRows(): List<List<String>> = numberRows(isStandardKeypad())

/** Standard is 1-2-3 on top; the calculator-like layout is 7-8-9 on top. */
private fun numberRows(isStandardLayout: Boolean): List<List<String>> {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
    )
    return if (isStandardLayout) rows else rows.reversed()
}

@Composable
private fun isStandardKeypad(): Boolean {
    // Previews have no Hilt application
    if (LocalInspectionMode.current) return true
    val context = LocalContext.current
    val features = remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            FeaturesEntryPoint::class.java
        ).getFeatures()
    }
    return features.standardKeypadLayout.asEnabledState()
}

@Composable
internal fun KeypadRows(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
}

@Composable
internal fun KeypadRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
internal fun RowScope.KeypadKey(
    text: String,
    testTag: String,
    height: Dp = KeyHeight,
    containerColor: Color = Color.Transparent,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    longClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Key(testTag, height, containerColor, longClickLabel, onLongClick, onClick) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge
                .copy(fontSize = 24.sp, fontWeight = FontWeight.Medium)
                .tabularNumbers()
                .growsLess(),
            color = contentColor,
            maxLines = 1
        )
    }
}

/** A long press removes the whole number. */
@Composable
internal fun RowScope.BackspaceKey(
    onClick: () -> Unit,
    onClear: () -> Unit,
    height: Dp = KeyHeight,
) {
    Key(
        testTag = "key_del",
        height = height,
        containerColor = Color.Transparent,
        longClickLabel = stringResource(R.string.clear_all),
        onLongClick = onClear,
        onClick = onClick
    ) {
        Icon(
            modifier = Modifier.size(26.dp),
            painter = painterResource(com.ivy.legacy.R.drawable.ic_entry_backspace),
            contentDescription = stringResource(R.string.backspace)
        )
    }
}

@Composable
private fun RowScope.Key(
    testTag: String,
    height: Dp,
    containerColor: Color,
    longClickLabel: String?,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .weight(1f)
            .height(height)
            .clip(CircleShape)
            .background(containerColor)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = longClickLabel,
                // It has its own haptic feedback
                onLongClick = onLongClick,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                    onClick()
                }
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
