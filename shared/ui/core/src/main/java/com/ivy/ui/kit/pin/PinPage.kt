package com.ivy.ui.kit.pin

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight // kit-ok: weights of 01 and 04
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitLayout
import com.ivy.ui.kit.frame.kitLayout
import com.ivy.ui.kit.frame.kitScreenSize
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.benda.WalletIconBlack
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.kitInsets
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.TileUi

const val PinLength = 6

/** The five modes of the PIN page, and [Upgrade]: an app lock of 2.0 that has no PIN yet. */
enum class PinMode { Unlock, TurnOff, Old, Create, Repeat, Upgrade }

/** The popup of "Lupa PIN". [NoPhoneLock]: the phone has no screen lock to prove who it is. */
enum class PinPopup { None, Forgot, NoPhoneLock }

/** What the PIN page shows. The digits are not in it, only how many there are. */
@Immutable
data class PinState(
    val mode: PinMode,
    val filled: Int,
    val isWrong: Boolean,
    val isMismatch: Boolean,
    val waitSeconds: Int,
    val hasForgot: Boolean,
    val hasFingerprint: Boolean,
    /** Counts the wrong tries: the dots shake when it grows. */
    val shake: Int,
    val popup: PinPopup,
)

sealed interface PinEvent {
    data class Digit(val digit: Char) : PinEvent
    data object Erase : PinEvent
    data object Fingerprint : PinEvent
    data object Forgot : PinEvent
    data object ForgotConfirm : PinEvent
    data object ForgotDismiss : PinEvent
    data object Back : PinEvent
    data object Open : PinEvent
}

private const val TallHeight = 600
private const val WalletSpace = 270
private const val SmallTitleSpace = 150
private const val Keys = 354
private const val KeysSmall = 210
private const val KeysShort = 176
private const val KeyRows = 4
private const val TitleBox = 36
private const val ShortTitleBox = 28
private const val ShakeMillis = 380
private const val ContentTop = 56
private const val ShortContentTop = 4
private const val PageBottom = 22
private const val MaxWidth = 480

@Composable
fun PinPage(state: PinState, onEvent: (PinEvent) -> Unit, modifier: Modifier = Modifier) {
    val insets = kitInsets()
    val screen = kitScreenSize()
    val short = screen.height < TallHeight.dp
    // A low and wide window has the keys beside the rest
    val isAside = short && kitLayout(screen) != KitLayout.Phone
    Box(modifier.fillMaxSize().background(Kit.colors.bg), Alignment.TopCenter) {
        if (state.mode == PinMode.Upgrade) {
            Upgrade(onOpen = { onEvent(PinEvent.Open) })
        } else {
            val top = insets.status + if (short) ShortContentTop.dp else ContentTop.dp
            if (isAside) {
                Aside(state, onEvent, Modifier.padding(top = top, bottom = insets.nav + PageBottom.dp))
            } else {
                BoxWithConstraints(
                    Modifier
                        .widthIn(max = MaxWidth.dp)
                        .fillMaxSize()
                        .padding(horizontal = KitSize.Side)
                        .padding(top = top, bottom = insets.nav + PageBottom.dp)
                ) {
                    val least = (if (short) KeysShort else KeysSmall).dp
                    val keys = (maxHeight - WalletSpace.dp).coerceIn(least, Keys.dp)
                    val space = maxHeight - keys
                    Column(Modifier.fillMaxSize()) {
                        Head(state, space, onEvent, Modifier.weight(1f))
                        Pad(state, keys, short, onEvent)
                    }
                }
            }
            if (state.mode != PinMode.Unlock) {
                Box(Modifier.padding(top = insets.status)) {
                    KitBar(title = "", onBack = { onEvent(PinEvent.Back) })
                }
            }
        }
    }
    Popups(state.popup, onEvent)
}

/** The wallet, the title and the dots at the left, the keys at the right. */
@Composable
private fun Aside(state: PinState, onEvent: (PinEvent) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier
            .widthIn(max = AsideWidth)
            .fillMaxSize()
            .padding(horizontal = KitSize.Side)
    ) {
        val height = maxHeight
        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(AsideGap), Alignment.CenterVertically) {
            Head(state, height, onEvent, Modifier.weight(1f).fillMaxHeight())
            Box(Modifier.width(AsidePad)) {
                Pad(state, height.coerceIn(KeysShort.dp, Keys.dp), true, onEvent)
            }
        }
    }
}

private val AsideWidth = 820.dp
private val AsideGap = 40.dp
private val AsidePad = 320.dp

@Composable
private fun Upgrade(onOpen: () -> Unit) {
    val insets = kitInsets()
    Box(Modifier.widthIn(max = MaxWidth.dp).fillMaxSize()) {
        // As in the picture: 3 below the middle
        WalletIconBlack(Kit.colors.isDark, Modifier.align(Alignment.Center).padding(top = 6.dp))
        KitButton(
            text = stringResource(R.string.k3_lock_unlock),
            onClick = onOpen,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = KitSize.Side, end = KitSize.Side, bottom = insets.nav + PageBottom.dp),
        )
    }
}

@Composable
private fun Popups(popup: PinPopup, onEvent: (PinEvent) -> Unit) {
    if (popup == PinPopup.None) return
    val noLock = popup == PinPopup.NoPhoneLock
    ConfirmPopup(
        title = stringResource(R.string.k3_lock_forgot_title),
        confirm = stringResource(if (noLock) R.string.k3_common_open_settings else R.string.k3_common_continue),
        onConfirm = { onEvent(PinEvent.ForgotConfirm) },
        onDismiss = { onEvent(PinEvent.ForgotDismiss) },
        text = stringResource(if (noLock) R.string.k3_lock_forgot_no_phone_lock else R.string.k3_lock_forgot_text),
        item = { KitTile(TileUi.Plain(R.drawable.kit_lock), size = PopupTile) },
    )
}

private val PopupTile = 60.dp

/** Wallet, title, dots and "Lupa PIN" in the space above the keys. */
@Composable
private fun Head(state: PinState, space: Dp, onEvent: (PinEvent) -> Unit, modifier: Modifier) {
    val tiny = space < SmallTitleSpace.dp
    Column(modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
        if (space >= WalletSpace.dp) {
            WalletIconBlack(Kit.colors.isDark)
            Spacer(Modifier.height(18.dp))
        }
        Title(state, tiny)
        Spacer(Modifier.height(if (tiny) 8.dp else 18.dp))
        Dots(state, if (tiny) 8.dp else 18.dp)
        // Hangs below the dots: it does not move what is centered
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0))
                layout(placeable.width, 0) { placeable.place(0, 0) }
            }
        ) {
            Forgot(state.hasForgot, onEvent)
        }
    }
}

@Composable
private fun Title(state: PinState, tiny: Boolean) {
    val type = Kit.type
    val colors = Kit.colors
    val plain = (state.mode == PinMode.Unlock || state.mode == PinMode.TurnOff) &&
        !state.isWrong && state.waitSeconds == 0
    val text = when {
        state.waitSeconds > 0 ->
            pluralStringResource(R.plurals.k3_lock_wait, state.waitSeconds, state.waitSeconds)

        state.isMismatch -> stringResource(R.string.k3_lock_pin_differs)
        state.isWrong -> stringResource(R.string.k3_lock_wrong_pin)
        state.mode == PinMode.Old -> stringResource(R.string.k3_lock_old_pin)
        state.mode == PinMode.Create -> stringResource(R.string.k3_lock_create_pin)
        state.mode == PinMode.Repeat -> stringResource(R.string.k3_lock_repeat_pin)
        else -> stringResource(R.string.k3_lock_pin)
    }
    // The wait is read once, not every second
    val spoken = remember(state.waitSeconds > 0) { text }
    val style = when {
        plain -> type.body.copy(color = colors.on2)
        tiny -> type.title.copy(
            color = colors.on,
            fontSize = type.style(ShortTitleBox, type.k, 1f, FontWeight.SemiBold, -.03f).fontSize, // kit-ok: 28k of 04
        )

        else -> type.section.copy(color = colors.on)
    }
    // Only the seconds change while waiting: no cross fade for that
    val key = if (state.waitSeconds > 0) WaitKey else text
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = (TitleBox * type.k).dp)
            .clearAndSetSemantics {
                contentDescription = if (state.waitSeconds > 0) spoken else text
                liveRegion = LiveRegionMode.Polite
            },
        Alignment.Center,
    ) {
        Crossfade(targetState = key, animationSpec = kitFade(), label = "pin title") { shown ->
            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                BasicText(
                    if (shown == key) text else shown,
                    style = style.copy(textAlign = TextAlign.Center),
                )
            }
        }
    }
}

private const val WaitKey = "wait"

@Composable
private fun Dots(state: PinState, gap: Dp) {
    val colors = Kit.colors
    val calm = Kit.calm
    val haptics = LocalHapticFeedback.current
    val shift = remember { Animatable(0f) }
    LaunchedEffect(state.shake) {
        if (state.shake == 0 || calm) return@LaunchedEffect
        haptics.performHapticFeedback(HapticFeedbackType.Reject)
        shift.animateTo(
            targetValue = 0f,
            animationSpec = keyframes {
                durationMillis = ShakeMillis
                ShakeSteps.forEachIndexed { index, x ->
                    x at ShakeMillis * (index + 1) / (ShakeSteps.size + 1) using KitCurve.Out
                }
            }
        )
    }
    val spoken = stringResource(R.string.k3_lock_digits, state.filled)
    val label = when {
        state.isWrong -> "${stringResource(R.string.k3_lock_wrong_pin)}, $spoken"
        state.filled == 0 -> "${stringResource(R.string.k3_lock_pin)}, $spoken"
        else -> spoken
    }
    Row(
        Modifier
            .graphicsLayer { translationX = shift.value.dp.toPx() }
            .clearAndSetSemantics {
                contentDescription = label
                liveRegion = LiveRegionMode.Polite
            },
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        repeat(PinLength) { index ->
            val on = index < state.filled
            val scale by animateFloatAsState(
                if (on) 1f else EmptyScale,
                if (calm || !on) snap() else kitTween(DotMillis),
                label = "dot"
            )
            val ink by animateFloatAsState(
                if (on) 1f else 0f,
                if (calm) snap() else kitFade(DotFade),
                label = "dot ink"
            )
            Box(Modifier.size(DotSize), Alignment.Center) {
                if (!on) Box(Modifier.fillMaxSize().border(1.5.dp, colors.on4, CircleShape))
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = ink
                        }
                        .background(colors.on, CircleShape)
                )
            }
        }
    }
}

private val ShakeSteps = listOf(-9f, 8f, -5f, 3f)
private const val EmptyScale = .4f
private const val DotMillis = 220
private const val DotFade = 140
private val DotSize = 12.dp

@Composable
private fun Forgot(isShown: Boolean, onEvent: (PinEvent) -> Unit) {
    val alpha by animateFloatAsState(
        if (isShown) 1f else 0f,
        if (Kit.calm) snap() else kitFade(DotMillis),
        label = "forgot"
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        Modifier
            .alpha(if (pressed) PressedAlpha else alpha)
            .height(ForgotHeight)
            .then(
                if (isShown) {
                    Modifier.clickable(interaction, null, role = Role.Button) { onEvent(PinEvent.Forgot) }
                } else {
                    Modifier.clearAndSetSemantics {}
                }
            )
            .padding(horizontal = 12.dp),
        Alignment.Center,
    ) {
        val type = Kit.type
        BasicText(
            stringResource(R.string.k3_lock_forgot),
            style = type.label.copy(color = Kit.colors.on2, fontWeight = FontWeight.SemiBold), // kit-ok: 15 w600
        )
    }
}

private val ForgotHeight = 44.dp
private const val PressedAlpha = .6f

@Composable
private fun Pad(state: PinState, height: Dp, short: Boolean, onEvent: (PinEvent) -> Unit) {
    val gap = if (short) 2.dp else 6.dp
    val row = (height - gap * (KeyRows - 1)) / KeyRows
    val waiting = state.waitSeconds > 0
    val type = Kit.type
    val digit = type.style(if (short) 28 else 34, type.kb, 1f, FontWeight.Medium, -.04f, tabular = true) // kit-ok: 04b
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        val ink = if (waiting) Kit.colors.on3 else Kit.colors.on
        listOf("123", "456", "789").forEach { digits ->
            Row(Modifier.fillMaxWidth()) {
                digits.forEach { value ->
                    DigitKey(value, row, !waiting, digit.copy(color = ink), onEvent, Modifier.weight(1f))
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            if (state.hasFingerprint) {
                Key(
                    onClick = { onEvent(PinEvent.Fingerprint) },
                    size = row,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(R.drawable.kit_finger, FingerIcon, stringResource(R.string.k3_lock_use_fingerprint))
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            DigitKey('0', row, !waiting, digit.copy(color = ink), onEvent, Modifier.weight(1f))
            if (state.filled > 0 && !waiting) {
                Key(
                    onClick = { onEvent(PinEvent.Erase) },
                    size = row,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(R.drawable.kit_bksp, EraseIcon, stringResource(R.string.k3_input_key_delete))
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

private val FingerIcon = 36.dp
private val EraseIcon = 32.dp
private val KeyCircle = 84.dp

@Composable
private fun Icon(icon: Int, size: Dp, name: String) {
    Image(
        painterResource(icon),
        contentDescription = name,
        modifier = Modifier.size(size),
        colorFilter = ColorFilter.tint(Kit.colors.on),
    )
}

@Composable
private fun DigitKey(
    value: Char,
    row: Dp,
    enabled: Boolean,
    style: TextStyle,
    onEvent: (PinEvent) -> Unit,
    modifier: Modifier,
) {
    Key(
        onClick = { onEvent(PinEvent.Digit(value)) },
        size = row,
        modifier = modifier,
        enabled = enabled,
    ) {
        BasicText(value.toString(), style = style)
    }
}

/** No ripple: the gray comes at once and fades. */
@Composable
private fun Key(
    onClick: () -> Unit,
    size: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val gray by animateFloatAsState(
        if (pressed) 1f else 0f,
        if (pressed) snap() else kitFade(KeyFade),
        label = "key"
    )
    Box(modifier.height(size), Alignment.Center) {
        Box(
            Modifier
                .size(size.coerceAtMost(KeyCircle))
                .clip(CircleShape)
                .background(Kit.colors.sf.copy(alpha = Kit.colors.sf.alpha * gray))
                .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = onClick),
            Alignment.Center,
        ) {
            content()
        }
    }
}

private const val KeyFade = 350
