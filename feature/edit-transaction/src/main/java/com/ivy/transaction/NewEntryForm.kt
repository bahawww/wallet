package com.ivy.transaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.ivy.ui.kit.input.KeypadState
import com.ivy.ui.kit.input.MissingField
import com.ivy.ui.kit.input.rememberKeypadState
import com.ivy.ui.kit.input.rememberMissingField

internal enum class NewEntrySheet { Account, Destination, Templates, Name, Date, Note, Tags, Category, Fee, Rate }

/** Names of [MissingField]. */
internal const val MissingAmount = "amount"
internal const val MissingRate = "rate"

/** What the form of a new entry keeps apart from the entry itself. */
@Stable
internal class NewEntryForm(
    sheet: MutableState<NewEntrySheet?>,
    side: MutableState<AccountSide>,
    away: MutableState<Boolean>,
    val keypad: KeypadState,
    val missing: MissingField,
    /** The question about leaving is open from the start, for a snapshot. */
    val isAsking: Boolean,
) {
    var sheet: NewEntrySheet? by sheet

    /** Of the account that a new one is added for. */
    var side: AccountSide by side

    /** Another screen was opened from here, which can bring something back. */
    var isAway: Boolean by away

    /** A row or an icon: the keypad goes down and stays down. */
    fun open(sheet: NewEntrySheet) {
        keypad.isUp = false
        this.sheet = sheet
    }

    fun close() {
        sheet = null
    }
}

@Composable
internal fun rememberNewEntryForm(
    sheet: NewEntrySheet? = null,
    isKeypadUp: Boolean = true,
    missing: String? = null,
    isAsking: Boolean = false,
): NewEntryForm {
    val open = rememberSaveable { mutableStateOf(sheet) }
    val side = rememberSaveable { mutableStateOf(AccountSide.Source) }
    val away = rememberSaveable { mutableStateOf(false) }
    val keypad = rememberKeypadState(isKeypadUp)
    val field = rememberMissingField(missing)
    return remember(open, side, away, keypad, field) {
        NewEntryForm(open, side, away, keypad, field, isAsking)
    }
}
