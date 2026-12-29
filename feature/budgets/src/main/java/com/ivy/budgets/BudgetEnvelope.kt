package com.ivy.budgets

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight // kit-ok: layar/budget.md
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.Envelope
import com.ivy.ui.kit.benda.NOTES_CHANGE_MS
import com.ivy.ui.kit.benda.NOTES_ENTER_MS
import com.ivy.ui.kit.benda.NoteMotion
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.rememberObjectClock
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.kit.kitTap
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.CategoryUi
import java.util.UUID

private const val LiftMillis = 320
private const val PressedScale = .98f
private const val ChangeWait = 240

/** The whole envelope is this wide in the units of the drawing. */
private const val Units = 180f
private const val EyeUnits = 22f

private const val NameSize = 14.5f
private const val NameShare = .108f
private const val SingleSize = 19f
private const val AmountSize = 25f
private const val MiddleAmountSize = 28f
private const val BigAmountSize = 30f
private const val AmountShare = .15f
private const val FaceShare = .83f
private const val AmountSpacing = -.045f
private const val NameSpacing = -.0166f
private const val MoreSize = 13f
private const val NameLine = 1.25f
private const val AmountLine = 1.15f
private const val ValueSize = 20f
private const val ValueSpacing = -.035f
private const val ValueLine = 1.2f
private const val ValueShare = .08f
private const val EmbossShare = .19f
private const val EmbossTopShare = .045f
private val IconSize = 21.dp
private val SingleIconSize = 24.dp
private val IconGap = 8.dp
private val MoreGap = 4.dp
private val AmountGap = 12.dp
private val ColumnGap = 12.dp
private val MiddleWidth = 232.dp
private val BigWidth = 280.dp
private val GridGap = 10.dp

/** The width of an envelope on a page of which the content is [content] wide. */
internal fun EnvelopeWidth.of(content: Dp, gap: Dp = GridGap): Dp = when (this) {
    EnvelopeWidth.Big -> minOf(BigWidth, content)
    EnvelopeWidth.Middle -> minOf(MiddleWidth, content)
    EnvelopeWidth.Column -> (content - gap) / 2
}

/** The names and the labels on the pocket. */
private val PocketDark = Color(0xFFA8A8AF) // kit-ok: layar/budget.md
private val PocketLight = Color(0xFF5F5F65) // kit-ok: layar/budget.md
private val EmbossDark = Color(0xFF1B1B1E) // kit-ok: layar/satu-budget.md
private val EmbossLight = Color(0xFFE4E4E7) // kit-ok: layar/satu-budget.md

@Composable
private fun pocketInk(): Color =
    if (Kit.colors.isDark) PocketDark else PocketLight

/** The icon of a budget, and how many more categories it has. */
internal data class BudgetMark(@DrawableRes val icon: Int, val more: Int)

internal fun markOf(ids: List<UUID>, categories: List<CategoryUi>): BudgetMark {
    val first = ids.firstNotNullOfOrNull { id -> categories.find { it.id == id } }
    return if (first == null) {
        BudgetMark(icon = R.drawable.kit_budget, more = 0)
    } else {
        BudgetMark(icon = kitIconOf(first.icon)?.res ?: R.drawable.kit_cat_tag, more = ids.size - 1)
    }
}

/**
 * The notes of one envelope: they rise when it is seen first on a visit ([enterIndex] is its place,
 * -1 = no rise), and move from the amounts that were seen last when those are others now.
 * [left] and [limit] are rupiah.
 */
@Composable
internal fun rememberNotes(
    id: UUID,
    left: Double,
    limit: Double,
    memory: NoteMemory,
    enterIndex: Int,
): NoteMotion? {
    val now = left to limit
    val before = remember(id, now) { memory.see(id, now) }
    val enters = remember(id) { enterIndex >= 0 }
    val isChange = before != null && before != now
    val clock = rememberObjectClock(
        key = now,
        total = if (isChange) NOTES_CHANGE_MS else NOTES_ENTER_MS,
        play = isChange || enters,
        wait = if (isChange) ChangeWait else 0,
    )
    return remember(id, now) {
        when {
            isChange -> NoteMotion(ms = clock, from = before)
            enters -> NoteMotion(ms = clock, enterIndex = enterIndex)
            else -> null
        }
    }
}

/** [left] and [limit] are rupiah. A tap on it is [onClick]. */
@Composable
internal fun PaperEnvelope(
    left: Double,
    limit: Double,
    seed: Int,
    width: Dp,
    modifier: Modifier = Modifier,
    motion: NoteMotion? = null,
    onClick: (() -> Unit)? = null,
    face: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val lift by animateFloatAsState(if (isPressed) 1f else 0f, kitTween(LiftMillis), label = "lift")
    val scale by animateFloatAsState(if (isPressed) PressedScale else 1f, kitTap(), label = "press")
    val press = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
    }
    val unit = width / Units
    Envelope(
        left = left,
        limit = limit,
        seed = seed,
        ink = PaperInk.of(Kit.colors.isDark),
        text = Kit.type.paint,
        overLabel = stringResource(R.string.k3_budget_over),
        fiber = ImageBitmap.imageResource(R.drawable.kertas_serat), // kit-ok: paper fibre of the Envelope
        modifier = modifier
            .width(width)
            .then(press)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        hidden = LocalAmountsHidden.current,
        lift = { lift },
        motion = motion,
        eye = {
            Image(
                painter = painterResource(R.drawable.kit_eye_off),
                contentDescription = null,
                modifier = Modifier.size(unit * EyeUnits),
                colorFilter = ColorFilter.tint(PaperInk.of(false).on),
            )
        },
        face = face,
    )
}

/** [style] made smaller until [text] fits into [max]. */
@Composable
private fun fitted(text: String, style: TextStyle, max: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val limit = with(LocalDensity.current) { max.toPx() }
    return remember(text, style, limit) {
        val wide = measurer.measure(text, style, maxLines = 1, softWrap = false).size.width
        if (wide <= limit) style else style.copy(fontSize = style.fontSize * (limit / wide)) // kit-ok: layar/budget.md
    }
}

@Composable
private fun amountStyle(width: Dp): TextStyle {
    val size = when (width) {
        BigWidth -> BigAmountSize
        MiddleWidth -> MiddleAmountSize
        else -> AmountSize
    }
    return Kit.type.style(
        size,
        Kit.type.k,
        AmountLine,
        FontWeight.SemiBold, // kit-ok: layar/budget.md
        AmountSpacing,
        cap = width * AmountShare / Kit.window.size.width,
        tabular = true,
    ).copy(color = Kit.colors.on)
}

/**
 * The name and the icon above what is left. [isSingle] = the only budget of the page: the big
 * number says the rest, so only the name is here, larger.
 */
@Composable
internal fun GridFace(
    name: String,
    mark: BudgetMark,
    amount: String?,
    width: Dp,
    isSingle: Boolean,
) {
    val type = Kit.type
    val nameStyle = if (isSingle) {
        type.style(SingleSize, type.k, NameLine, FontWeight.SemiBold, NameSpacing) // kit-ok: layar/budget.md
            .copy(color = Kit.colors.on)
    } else {
        type.style(
            NameSize,
            type.k,
            NameLine,
            FontWeight.Medium, // kit-ok: layar/budget.md
            NameSpacing,
            cap = width * NameShare / Kit.window.size.width,
        ).copy(color = pocketInk())
    }
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
        Row(verticalAlignment = Alignment.Bottom) {
            BasicText(
                text = name,
                style = nameStyle,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(IconGap))
            Image(
                painter = painterResource(mark.icon),
                contentDescription = null,
                modifier = Modifier.size(if (isSingle) SingleIconSize else IconSize),
                colorFilter = ColorFilter.tint(Kit.colors.on),
            )
            if (mark.more > 0) {
                Spacer(Modifier.width(MoreGap))
                BasicText(
                    text = stringResource(R.string.k3_budget_more_categories, mark.more),
                    style = type.style(MoreSize, type.k, NameLine, FontWeight.SemiBold, 0f) // kit-ok: layar/budget.md
                        .copy(color = pocketInk()),
                )
            }
        }
        if (amount != null && !isSingle) {
            Spacer(Modifier.height(AmountGap * (type.k - 1f).coerceAtLeast(0f)))
            BasicText(
                text = amount,
                style = fitted(amount, amountStyle(width), width * FaceShare),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** The pocket of the page of one budget. [perDay] null = over. */
@Composable
internal fun DetailFace(@DrawableRes icon: Int, perDay: String?, spent: String, width: Dp) {
    val type = Kit.type
    val label = type.style(NameSize, type.k, NameLine, FontWeight.Medium, NameSpacing) // kit-ok: layar/budget.md
        .copy(color = pocketInk())
    val value = type.style(
        ValueSize,
        type.k,
        ValueLine,
        FontWeight.SemiBold, // kit-ok: layar/budget.md
        ValueSpacing,
        cap = width * ValueShare / Kit.window.size.width,
        tabular = true,
    ).copy(color = Kit.colors.on)

    // Both values get smaller by the same share until they fit beside each other
    val measurer = rememberTextMeasurer()
    val room = with(LocalDensity.current) { (width * FaceShare - ColumnGap).toPx() }
    val fit = remember(perDay, spent, value, room) {
        val wide = listOfNotNull(perDay, spent)
            .sumOf { measurer.measure(it, value, maxLines = 1, softWrap = false).size.width }
        if (wide <= room) value else value.copy(fontSize = value.fontSize * (room / wide)) // kit-ok: layar/budget.md
    }
    Box(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        Emboss(icon, width, Modifier.align(Alignment.TopCenter))
        Row(Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
            if (perDay != null) {
                Column {
                    BasicText(stringResource(R.string.k3_common_per_day), style = label)
                    BasicText(perDay, style = fit, maxLines = 1, softWrap = false)
                }
                Spacer(Modifier.weight(1f))
            }
            Column(horizontalAlignment = if (perDay == null) Alignment.Start else Alignment.End) {
                BasicText(stringResource(R.string.k3_budget_spent), style = label)
                BasicText(spent, style = fit, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** The icon pressed into the paper. */
@Composable
private fun Emboss(@DrawableRes icon: Int, width: Dp, modifier: Modifier = Modifier) {
    val isDark = Kit.colors.isDark
    val ink = if (isDark) EmbossDark else EmbossLight
    val light = if (isDark) Color.White.copy(alpha = .1f) else Color.White // kit-ok: the edge below
    Box(modifier.padding(top = width * EmbossTopShare).size(width * EmbossShare)) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().offset(y = 1.dp),
            colorFilter = ColorFilter.tint(light),
        )
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            colorFilter = ColorFilter.tint(ink),
        )
    }
}

/** "Belum kesimpan" with "Coba lagi". */
@Composable
internal fun rememberFailToast(): OnBudgetFailed {
    val overlay = LocalKitOverlay.current
    val notSaved = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)
    return remember(overlay, notSaved, retry) {
        val fail: OnBudgetFailed = { again ->
            overlay.show(KitToast(notSaved, retry, isError = true) { again() })
        }
        fail
    }
}
