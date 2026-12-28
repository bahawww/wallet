package com.ivy.ui.kit.pin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.WalletIconBlack
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.input.ListSheet
import com.ivy.ui.kit.model.OptionUi

/** The choices of "Lock setelah", in seconds. */
private val LockAfter = intArrayOf(0, 60, 300)
private val RowHeight = 56.dp
private val WalletBox = 110.dp

@Immutable
data class AppLockState(
    val isOn: Boolean,
    val hasSensor: Boolean,
    /** The choice of the user, kept also while the app lock is off. */
    val isFingerprintOn: Boolean,
    val hasEnrolled: Boolean,
    val afterSeconds: Int,
)

sealed interface AppLockEvent {
    data object Back : AppLockEvent
    data class Turn(val isOn: Boolean) : AppLockEvent
    data class Fingerprint(val isOn: Boolean) : AppLockEvent
    data class After(val seconds: Int) : AppLockEvent
    data object ChangePin : AppLockEvent
    data object LockNow : AppLockEvent
}

@Composable
fun AppLockPage(
    state: AppLockState,
    onEvent: (AppLockEvent) -> Unit,
    modifier: Modifier = Modifier,
    isPicking: Boolean = false,
) {
    var picking by rememberSaveable { mutableStateOf(isPicking) }
    val on = state.isOn
    val names = listOf(
        stringResource(R.string.k3_applock_immediately),
        stringResource(R.string.k3_applock_1_min),
        stringResource(R.string.k3_applock_5_min),
    )
    val chosen = LockAfter.indexOf(state.afterSeconds).coerceAtLeast(0)
    KitPage(
        modifier = modifier,
        bar = {
            KitBar(title = stringResource(R.string.k3_common_app_lock), onBack = { onEvent(AppLockEvent.Back) })
        },
    ) {
        item {
            Box(Modifier.fillMaxWidth().padding(top = 30.dp, bottom = 40.dp), Alignment.Center) {
                // The drawing stands in a box of 110, as in the pictures
                Box(Modifier.height(WalletBox), Alignment.TopCenter) { WalletIconBlack(Kit.colors.isDark) }
            }
        }
        item {
            SwitchRow(
                title = stringResource(R.string.k3_common_app_lock),
                checked = on,
                onChange = { onEvent(AppLockEvent.Turn(it)) },
                minHeight = RowHeight,
            )
        }
        if (state.hasSensor) {
            item {
                SwitchRow(
                    title = stringResource(R.string.k3_applock_fingerprint),
                    checked = on && state.isFingerprintOn && state.hasEnrolled,
                    onChange = { if (on) onEvent(AppLockEvent.Fingerprint(it)) },
                    minHeight = RowHeight,
                    isDimmed = !on,
                )
            }
        }
        item {
            KitRow(
                title = stringResource(R.string.k3_applock_lock_after),
                value = names[chosen],
                isValueQuiet = true,
                minHeight = RowHeight,
                isDimmed = !on,
                enabled = on,
                onClick = { picking = true },
            )
        }
        item {
            KitRow(
                title = stringResource(R.string.k3_applock_change_pin),
                minHeight = RowHeight,
                isDimmed = !on,
                enabled = on,
                onClick = { onEvent(AppLockEvent.ChangePin) },
            )
        }
        item {
            KitRow(
                title = stringResource(R.string.k3_applock_lock_now),
                minHeight = RowHeight,
                isDimmed = !on,
                enabled = on,
                onClick = { onEvent(AppLockEvent.LockNow) },
            )
        }
    }
    if (picking) {
        ListSheet(
            title = stringResource(R.string.k3_applock_lock_after),
            options = names.map { OptionUi(it) },
            selected = chosen,
            onPick = {
                picking = false
                onEvent(AppLockEvent.After(LockAfter[it]))
            },
            onDismiss = { picking = false },
        )
    }
}
