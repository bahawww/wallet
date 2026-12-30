package com.ivy.ui.kit.frame

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSheetColors
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.PopupLayerRoom
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitButtonKind
import com.ivy.ui.kit.component.KitButtonPair
import com.ivy.ui.kit.component.kitPressScale
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.kit.kitShadowLayer
import com.ivy.ui.kit.kitTween
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.floor

private val CardFrom = 100.dp
private val PopupSide = 24.dp
private val ButtonHeight = 52.dp
private const val WaitWidth = 280
private const val NanosPerMilli = 1_000_000f
private const val Receding = 280
private const val UnknownUpTo = .9f
private const val UnknownMillis = 1100

/** [item] = KitTile(size = 60.dp) or AccountCard(kind = Popup); the popup tilts it. [text] only when the result is not clear. */
@Composable
fun ConfirmPopup(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    text: String? = null,
    cancel: String = stringResource(R.string.k3_common_cancel),
    itemTilts: Boolean = true,
    item: (@Composable () -> Unit)? = null,
) {
    RememberItem(item)
    KitLayer(KitLayerKind.Popup, onDismiss) {
        PopupCard(title) {
            Item(item, itemTilts)
            Title(title)
            text?.let { Body(it) }
            KitButtonPair(
                left = cancel,
                onLeft = onDismiss,
                right = confirm,
                onRight = onConfirm,
                modifier = Modifier.padding(top = 24.dp),
            )
        }
    }
}

/** Runs only after a hold of one second. [spoken] = what TalkBack reads on the button and runs at once: "Hapus akun BCA, nggak bisa dibalikin". [filled] 0..1 = how far the hold is, for a snapshot. */
@Composable
fun HoldConfirm(
    title: String,
    text: String,
    spoken: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirm: String = stringResource(R.string.k3_common_hold_delete),
    filled: Float = 0f,
    item: (@Composable () -> Unit)? = null,
) {
    RememberItem(item)
    KitLayer(KitLayerKind.Popup, onDismiss) {
        PopupCard(title) {
            Item(item)
            Title(title)
            Body(text)
            HoldButton(confirm, spoken, filled, onConfirm, Modifier.padding(top = 24.dp))
            KitButton(
                text = stringResource(R.string.k3_common_cancel),
                onClick = onDismiss,
                modifier = Modifier.padding(top = 8.dp),
                kind = KitButtonKind.Plain,
                height = ButtonHeight,
            )
        }
    }
}

/** Can't be closed. [progress] 0..1, null = unknown. */
@Composable
fun WaitSheet(title: String, progress: (() -> Float)? = null) {
    KitLayer(KitLayerKind.Popup, onDismiss = {}) {
        val colors = Kit.colors
        val motion = LocalKitLayer.current
        val guess = remember { Animatable(0f) }
        if (progress == null) {
            LaunchedEffect(Unit) { guess.animateTo(UnknownUpTo, tween(UnknownMillis, easing = KitCurve.Run)) }
        }
        PopupCard(title, width = WaitWidth.dp, padding = PaddingValues(28.dp, 28.dp, 28.dp, 30.dp)) {
            Item(LocalKitOverlay.current.popupItem)
            Title(title)
            Box(
                Modifier
                    .padding(top = 22.dp)
                    .fillMaxWidth()
                    .height(4.dp)
                    .drawBehind {
                        // Gone = the work is done: full on its way out
                        val part = if (motion.isLeaving) 1f else progress?.invoke() ?: guess.value
                        val round = CornerRadius(2.dp.toPx())
                        drawRoundRect(colors.sf, cornerRadius = round)
                        drawRoundRect(
                            color = colors.on,
                            size = Size(size.width * part.coerceIn(0f, 1f), size.height),
                            cornerRadius = round,
                        )
                    }
            )
        }
    }
}

@Composable
private fun RememberItem(item: (@Composable () -> Unit)?) {
    val overlay = LocalKitOverlay.current
    SideEffect { overlay.popupItem = item }
}

/** In the middle, at most [width] wide. It comes in from .94 and goes out to .97. */
@Composable
private fun PopupCard(
    title: String,
    width: Dp = KitSize.MaxPopup,
    padding: PaddingValues = PaddingValues(18.dp, 28.dp, 18.dp, 18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = LocalKitLayer.current
    val colors = Kit.colors
    KitSheetColors {
        Box(Modifier.fillMaxSize().padding(horizontal = PopupSide), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .padding(vertical = PopupSide)
                    .widthIn(max = width)
                    .fillMaxWidth()
                    .kitShadowLayer(PopupLayerRoom) {
                        val there = motion.progress.value
                        val scale = if (motion.isLeaving) .97f + .03f * there else .94f + .06f * there
                        scaleX = scale
                        scaleY = scale
                        // The fade out is over before the size is
                        alpha = if (motion.isLeaving) {
                            (1f - (1f - there) * KitTime.PopupOut / KitTime.PopupFade).coerceAtLeast(0f)
                        } else {
                            there
                        }
                    }
                    .kitDrops(Kit.shadow.popup, KitRadius.Popup)
                    .background(colors.dockS, KitRadius.Popup)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .semantics { paneTitle = title }
                    .verticalScroll(rememberScrollState())
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content,
            )
        }
    }
}

/** The object of the popup, a little askew, 18 above the title. A card is tilted less than a tile. */
@Composable
private fun Item(item: (@Composable () -> Unit)?, tilts: Boolean = true) {
    if (item == null) return
    if (!tilts) {
        Box(Modifier.padding(bottom = 18.dp)) { item() }
        return
    }
    val density = LocalDensity.current
    var isCard by remember { mutableStateOf(false) }
    Box(
        Modifier
            .padding(bottom = 18.dp)
            .graphicsLayer { rotationZ = if (isCard) -4f else -5f }
            .onSizeChanged { isCard = it.width > with(density) { CardFrom.roundToPx() } }
            // A tile casts a shadow, a card has its own
            .then(if (isCard) Modifier else Modifier.kitDrops(Kit.shadow.lift, KitRadius.Row))
    ) {
        item()
    }
}

@Composable
private fun Title(text: String) {
    BasicText(
        text = text,
        // The whole width: the text centers its lines between two pixels, as the design does
        modifier = Modifier.fillMaxWidth(),
        style = Kit.type.popup.copy(color = Kit.colors.on, textAlign = TextAlign.Center, lineBreak = LineBreak.Heading),
    )
}

@Composable
private fun Body(text: String) {
    BasicText(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        // Lines of about the same length
        style = Kit.type.para.copy(color = Kit.colors.on2, textAlign = TextAlign.Center, lineBreak = LineBreak.Heading),
    )
}

/**
 * The button that runs after one second of a finger on it, filling up meanwhile. Time is counted here, so the
 * animation settings of the phone do not shorten it; without motion it counts down and fills by thirds.
 */
@Composable
private fun HoldButton(
    text: String,
    spoken: String,
    filled: Float,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Kit.colors
    val calm = Kit.calm
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val motion = LocalKitLayer.current
    val run by rememberUpdatedState(onConfirm)
    val held = remember { mutableFloatStateOf(filled) }
    var seconds by remember { mutableStateOf<Int?>(null) }
    val interaction = remember { MutableInteractionSource() }
    val label = seconds?.let { stringResource(R.string.k3_frame_hold_count, it) } ?: text
    val shape = RoundedCornerShape(27.dp)
    val style = Kit.type.button.copy(textAlign = TextAlign.Center)
    Box(
        modifier
            .fillMaxWidth()
            .kitPressScale(interaction)
            .height(ButtonHeight)
            .clip(shape)
            .background(colors.press(strong = true))
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                onClick {
                    run()
                    true
                }
            }
            .pointerInput(calm) {
                var filling: Job? = null
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val press = PressInteraction.Press(down.position)
                    interaction.tryEmit(press)
                    view.kitHaptic(KitHaptic.Tick)
                    var isDone = false
                    filling?.cancel()
                    filling = scope.launch {
                        val start = withFrameNanos { it }
                        var part = 0f
                        while (part < 1f) {
                            part = withFrameNanos { ((it - start) / NanosPerMilli / KitTime.HoldFill).coerceAtMost(1f) }
                            if (calm) {
                                val third = floor(part * 3).coerceAtMost(3f)
                                held.floatValue = third / 3
                                seconds = if (part < 1f) 3 - third.toInt() else null
                            } else {
                                held.floatValue = part
                            }
                        }
                        isDone = true
                        view.kitHaptic(KitHaptic.Confirm)
                        if (!motion.isLeaving) run()
                    }
                    do {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        change?.consume()
                        val isOn = change != null && change.pressed &&
                            change.position.x in 0f..size.width.toFloat() &&
                            change.position.y in 0f..size.height.toFloat()
                    } while (isOn)
                    interaction.tryEmit(PressInteraction.Release(press))
                    if (!isDone) {
                        filling?.cancel()
                        seconds = null
                        filling = scope.launch {
                            animate(held.floatValue, 0f, animationSpec = kitTween(Receding)) { value, _ ->
                                held.floatValue = value
                            }
                        }
                    }
                }
            },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            BasicText(label, style = style.copy(color = colors.on), maxLines = 1)
        }
        // The same words again on the filled part, so their color turns at its edge
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    clipRect(right = size.width * held.floatValue) { this@drawWithContent.drawContent() }
                }
                .background(colors.pri),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(label, style = style.copy(color = colors.onpri), maxLines = 1)
        }
    }
}
