package com.ivy.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: w600 of intro.md
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.benda.CardMetrics
import com.ivy.ui.kit.benda.LocalKitInsets
import com.ivy.ui.kit.benda.rememberCardMetrics
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.css
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.toastAbove
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitTween
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val Brand = "Wallet"
private const val NameSize = 46
private const val NameShort = 34
private const val NameLine = 1.1f
private val BarHeight = 56.dp
private val PageBottom = 16.dp
private val MaxWidth = 520.dp
private val TitleGap = 12.dp
private val ContentGap = 26.dp
private val ShortcutsHeight = 48.dp
private val ShortcutsGap = 10.dp
private val ShortcutsMinGap = 22.dp
private val MaxShift = 96.dp
private val IconSize = 72.dp
private val IconGap = 14.dp
private val ShortHeight = 600.dp
private val MinContent = 218.dp
private const val MinScale = .3f

// Motion of intro.md, in milliseconds
private const val Hold = 620L
private const val Rise = 600
private const val Appear = 400
private const val OutMillis = 180
private const val InMillis = 420
private const val InFade = 280
private const val InDelay = 100
private const val BarMillis = 450
private const val TitleMillis = 220
private const val WalletMillis = 500
private const val SplashAt = .31f
private const val WalletDrop = 90
private const val TitleDrop = 28
private const val MaxClearAt = 0.98f

/** Where the parts of the page are, from the top of the window. */
private class IntroPlace(
    val titleTop: Dp,
    val titleHeight: Dp,
    val walletTop: Dp,
    val walletScale: Float,
    val contentTop: Dp,
    val hasWallet: Boolean,
    val isShort: Boolean,
)

@Composable
fun IntroPage(
    state: IntroState,
    onEvent: (OnboardingEvent) -> Unit,
    modifier: Modifier = Modifier,
    open: IntroSheet? = null,
) {
    val sheets = remember { mutableStateOf(open) }

    BoxWithConstraints(modifier.fillMaxSize().background(Kit.colors.bg)) {
        val density = LocalDensity.current
    // A still picture gives its own bars, as for KitPage
        val still = LocalKitInsets.current
        val status = still?.status ?: with(density) { WindowInsets.statusBars.getTop(density).toDp() }
        val bottom = still?.nav ?: with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
        val width = maxWidth
        val height = maxHeight
        val metrics = rememberCardMetrics(width, height)
        val buttons = bottom + PageBottom + KitSize.Button
        val place = place(state.step, height, status, buttons, metrics)
        val intro = rememberFirstTime(state.step == OnboardingState.First, state.isViewOnly)

        Box(Modifier.align(Alignment.TopCenter).widthIn(max = MaxWidth).fillMaxSize()) {
            Header(state, place, intro, status, height, onEvent)
            if (place.hasWallet) Wallet(state, place, metrics, intro) { sheets.value = IntroSheet.Balance(it) }
            Content(state, place, buttons, onEvent) { sheets.value = it }
            Bottom(state, bottom, intro, onEvent, Modifier.align(Alignment.BottomCenter))
        }
    }

    IntroSheets(sheets.value, state, onEvent) { sheets.value = it }
}

@Suppress("MagicNumber") // sizes of intro.md
@Composable
private fun place(
    step: OnboardingState,
    height: Dp,
    status: Dp,
    buttons: Dp,
    metrics: CardMetrics,
): IntroPlace {
    val kb = Kit.type.kb
    val isShort = height < ShortHeight
    val wallet = metrics.walletHeight(Slots)
    val isFirst = step == OnboardingState.First
    val titleHeight = if (isFirst && isShort) 48.dp else 44.dp + (20 * kb).dp
    val top = status + if (isFirst && isShort) 8.dp else BarHeight
    val walletTop = top + titleHeight + TitleGap
    return if (isFirst) {
        val end = height - buttons - ShortcutsGap - ShortcutsHeight - ShortcutsMinGap
        val free = end - walletTop - wallet
        val shift = free.coerceIn(0.dp, MaxShift)
        val scale = if (free < 0.dp) ((end - walletTop) / wallet).coerceAtLeast(MinScale) else 1f
        IntroPlace(top + shift, titleHeight, walletTop + shift, scale, height, true, isShort)
    } else {
        val hasWallet = height - buttons - walletTop - wallet >= MinContent
        val contentTop = if (hasWallet) walletTop + wallet + ContentGap else status + BarHeight + TitleGap
        IntroPlace(top, titleHeight, walletTop, 1f, contentTop, hasWallet, isShort)
    }
}

/** The very first look: name and icon alone, then they rise and the rest appears. */
private class FirstTime(val rise: Animatable<Float, *>, val rest: Animatable<Float, *>)

@Composable
private fun rememberFirstTime(isFirstStep: Boolean, isViewOnly: Boolean): FirstTime {
    val isStill = LocalInspectionMode.current
    var isSeen by rememberSaveable { mutableStateOf(isStill || !isFirstStep) }
    val intro = remember { FirstTime(Animatable(if (isSeen) 1f else 0f), Animatable(if (isSeen) 1f else 0f)) }
    val isCalm = Kit.calm
    LaunchedEffect(Unit) {
        if (isSeen) return@LaunchedEffect
        isSeen = true
        if (isCalm) {
            intro.rise.snapTo(1f)
            intro.rest.snapTo(1f)
            return@LaunchedEffect
        }
        // Opened from Settings: move in step with the slide-in instead of waiting still
        if (!isViewOnly) delay(Hold)
        coroutineScope {
            launch { intro.rise.animateTo(1f, kitFade(Rise)) }
            launch { intro.rest.animateTo(1f, kitFade(Appear)) }
        }
    }
    return intro
}

/**
 * Fraction of the icon rise at which the bottom of the moving icon clears the top of the title text
 * (which starts [titleDrop] below its final position). Returns 0 when the icon never crosses the title.
 */
internal fun titleClearAt(
    splash: Float,
    iconTop: Float,
    iconSize: Float,
    textTop: Float,
    titleDrop: Float,
): Float {
    val travel = splash - iconTop
    if (travel <= 0f) return 0f
    return ((splash + iconSize - textTop - titleDrop) / travel).coerceIn(0f, MaxClearAt)
}

/** Normalized [0f, 1f] progress for the title fade and rise once [rise] passes [clearAt]. */
internal fun titleRiseProgress(rise: Float, clearAt: Float): Float {
    if (clearAt >= 1f) return if (rise >= 1f) 1f else 0f
    return ((rise - clearAt) / (1f - clearAt)).coerceIn(0f, 1f)
}

@Composable
private fun Header(
    state: IntroState,
    place: IntroPlace,
    intro: FirstTime,
    status: Dp,
    height: Dp,
    onEvent: (OnboardingEvent) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        val isFirst = state.step == OnboardingState.First
        val titleTop by animateDpAsState(place.titleTop, kitTween(WalletMillis), label = "title")
        val splash = height * SplashAt

        fun Modifier.fromSplash(at: Dp): Modifier = graphicsLayer {
            translationY = (splash - at).toPx() * (1f - intro.rise.value)
        }

        if (isFirst) {
            val nameTop = titleTop - 10.dp
            val line = with(LocalDensity.current) { (NameSize * Kit.type.kb * NameLine).sp.toDp() }
            val textTop = nameTop + (place.titleHeight - line) / 2
            val iconTop = textTop - IconGap - IconSize
            val actualLine = (NameSize * Kit.type.kb * NameLine).dp
            val clearTextTop = minOf(textTop.value, (nameTop + (place.titleHeight - actualLine) / 2).value)
            val clearAt = if (place.isShort) {
                0f
            } else {
                titleClearAt(splash.value, iconTop.value, IconSize.value, clearTextTop, TitleDrop.toFloat())
            }
            if (!place.isShort) {
                AppIcon(Modifier.fillMaxWidth().offset(y = iconTop).fromSplash(iconTop))
            }
            Title(
                state.step,
                place.titleHeight,
                place.isShort,
                Modifier.offset(y = nameTop).graphicsLayer {
                    val progress = titleRiseProgress(intro.rise.value, clearAt)
                    translationY = TitleDrop.dp.toPx() * (1f - progress)
                    alpha = progress
                },
            )
        } else if (place.hasWallet) {
            Title(state.step, place.titleHeight, place.isShort, Modifier.offset(y = titleTop))
        }

        val hasBack = !isFirst || state.isViewOnly
        if (hasBack) {
            Box(Modifier.padding(top = status).height(BarHeight), contentAlignment = Alignment.Center) {
                val isBarTitle = !isFirst && !place.hasWallet
                KitBar(
                    title = if (isBarTitle) stringResource(state.step.title) else "",
                    onBack = { onEvent(OnboardingEvent.Back) },
                )
                if (!isFirst && !isBarTitle) Progress(state.step)
            }
        }
    }
}

private val OnboardingState.title: Int
    get() = when (this) {
        OnboardingState.First, OnboardingState.Accounts -> R.string.k3_common_accounts
        OnboardingState.Categories -> R.string.k3_common_categories
    }

@Suppress("MagicNumber") // sizes of intro.md
@Composable
private fun AppIcon(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(percent = 28)
    Box(modifier, contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.kit_app_icon),
            contentDescription = null,
            modifier = Modifier
                .size(IconSize)
                .dropShadow(shape, css(10, 22, -8, Color(0xFF141418), .18f)) // kit-ok: shadow of intro.md
                .border(.5.dp, Kit.colors.edge, shape)
                .clip(shape),
        )
    }
}

@Suppress("MagicNumber") // sizes of intro.md
@Composable
private fun Title(
    step: OnboardingState,
    height: Dp,
    isShort: Boolean,
    modifier: Modifier = Modifier,
) {
    val type = Kit.type
    val focus = remember { FocusRequester() }
    LaunchedEffect(step) {
        if (step != OnboardingState.First) runCatching { focus.requestFocus() }
    }
    AnimatedContent(
        targetState = step,
        transitionSpec = { fadeIn(kitFade(TitleMillis)) togetherWith fadeOut(kitFade(TitleMillis)) },
        modifier = modifier.fillMaxWidth().height(height).focusRequester(focus).focusTarget(),
        label = "name",
    ) { shown ->
        val style = if (shown == OnboardingState.First) {
            val size = if (isShort) NameShort else NameSize
            type.style(size, type.kb, NameLine, FontWeight.SemiBold, -.055f) // kit-ok: 46 and 34 of intro.md
        } else {
            type.title
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            val text = if (shown == OnboardingState.First) Brand else stringResource(shown.title)
            BasicText(
                text = text,
                style = style.copy(color = Kit.colors.on, textAlign = TextAlign.Center),
                maxLines = 1,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
}

@Suppress("MagicNumber") // sizes of intro.md
@Composable
private fun Progress(step: OnboardingState) {
    val part by animateFloatAsState(
        if (step == OnboardingState.Categories) 1f else .5f,
        kitTween(BarMillis),
        label = "progress",
    )
    Box(
        Modifier
            .size(width = 72.dp, height = 3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Kit.colors.sel)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = part
                    transformOrigin = TransformOrigin(0f, .5f)
                }
                .background(Kit.colors.on)
        )
    }
}

@Suppress("MagicNumber") // sizes of intro.md
@Composable
private fun Wallet(
    state: IntroState,
    place: IntroPlace,
    metrics: CardMetrics,
    intro: FirstTime,
    onCard: (String) -> Unit,
) {
    val top by animateDpAsState(place.walletTop, kitTween(WalletMillis), label = "wallet")
    val drop = with(LocalDensity.current) { WalletDrop.dp.toPx() }
    IntroWallet(
        state = state,
        metrics = metrics,
        onCard = onCard,
        modifier = Modifier
            .offset { IntOffset(0, top.roundToPx()) }
            .padding(horizontal = KitSize.Side)
            .graphicsLayer {
                scaleX = place.walletScale
                scaleY = place.walletScale
                transformOrigin = TransformOrigin(.5f, 0f)
                translationY = drop * (1f - intro.rise.value)
                alpha = intro.rest.value
            },
    )
}

@Composable
private fun Content(
    state: IntroState,
    place: IntroPlace,
    buttons: Dp,
    onEvent: (OnboardingEvent) -> Unit,
    onSheet: (IntroSheet) -> Unit,
) {
    val top by animateDpAsState(place.contentTop, kitTween(WalletMillis), label = "content")
    val slide = with(LocalDensity.current) { 24.dp.roundToPx() }
    AnimatedContent(
        targetState = state.step,
        transitionSpec = {
            val coming = slideInHorizontally(kitTween(InMillis)) { slide } +
                fadeIn(kitFade(InFade, InDelay))
            val going = slideOutHorizontally(kitTween(OutMillis)) { -slide } + fadeOut(kitFade(OutMillis))
            coming togetherWith going using SizeTransform(clip = false)
        },
        modifier = Modifier.fillMaxSize().padding(bottom = buttons),
        label = "content",
    ) { step ->
        Box(Modifier.fillMaxSize().padding(top = if (step == OnboardingState.First) 0.dp else top)) {
            when (step) {
                OnboardingState.First -> Unit
                OnboardingState.Accounts -> AccountGrid(state, onEvent, onSheet)
                OnboardingState.Categories -> CategoryGrid(state, onEvent, onSheet)
            }
        }
    }
}

@Composable
private fun Bottom(
    state: IntroState,
    nav: Dp,
    intro: FirstTime,
    onEvent: (OnboardingEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .padding(start = KitSize.Side, end = KitSize.Side, bottom = nav + PageBottom)
            .graphicsLayer { alpha = intro.rest.value }
            .toastAbove()
    ) {
        if (state.step == OnboardingState.First && !state.isViewOnly) {
            Shortcuts(onEvent)
        }
        val (label, event) = when {
            state.step == OnboardingState.Categories -> R.string.k3_common_done to OnboardingEvent.Done
            state.step == OnboardingState.Accounts -> R.string.k3_common_continue to OnboardingEvent.Next
            state.isViewOnly -> R.string.k3_common_continue to OnboardingEvent.Continue
            else -> R.string.k3_intro_start to OnboardingEvent.Start
        }
        KitButton(text = stringResource(label), onClick = { onEvent(event) })
    }
}

@Suppress("MagicNumber") // sizes of intro.md
@Composable
private fun Shortcuts(onEvent: (OnboardingEvent) -> Unit) {
    val type = Kit.type
    val isLarge = type.k >= 1.5f
    Row(
        Modifier.fillMaxWidth().padding(bottom = ShortcutsGap),
        horizontalArrangement = if (isLarge) Arrangement.SpaceEvenly else Arrangement.Start,
    ) {
        val each = if (isLarge) Modifier else Modifier.weight(1f)
        Shortcut(R.string.k3_common_import_data, { onEvent(OnboardingEvent.Import) }, each)
        Shortcut(R.string.k3_common_restore_backup, { onEvent(OnboardingEvent.Restore) }, each)
    }
}

@Suppress("MagicNumber") // sizes of intro.md
@Composable
private fun Shortcut(label: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val type = Kit.type
    val scale = if (type.k >= 1.5f) type.kb else type.k
    Box(
        modifier
            .heightIn(min = ShortcutsHeight)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = stringResource(label),
            style = type.style(16, scale, 1.25f, FontWeight.SemiBold, -.015f) // kit-ok: 16 of intro.md
                .copy(color = Kit.colors.on2, textAlign = TextAlign.Center),
        )
    }
}
