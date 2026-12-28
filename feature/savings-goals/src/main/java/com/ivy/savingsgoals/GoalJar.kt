package com.ivy.savingsgoals

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight // kit-ok: for the styles below
import androidx.compose.ui.unit.dp
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitIconGroups
import com.ivy.ui.kit.KitLogo
import com.ivy.ui.kit.KitLogoTint
import com.ivy.ui.kit.benda.JAR_MS
import com.ivy.ui.kit.benda.Jar
import com.ivy.ui.kit.benda.JarMotion
import com.ivy.ui.kit.benda.JarSticker
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.kit.kitLogoOf
import com.ivy.ui.kit.model.TileUi

// Words that say little about what the goal is for
private val CommonWords = setOf("dana", "tabungan", "nabung", "beli", "buat", "uang")

private val SameWords = mapOf(
    "umroh" to "umrah",
    "iphone" to "hp",
    "ipad" to "laptop",
    "macbook" to "laptop",
    "resepsi" to "nikah",
    "kamera" to "foto",
)

private val WordBreak = Regex("[^\\p{L}\\p{N}]+")

private fun String.words(): List<String> = lowercase().split(WordBreak).filter { it.isNotEmpty() }

/** The icon that the name of a goal suggests, else its logo or first letter. */
internal fun goalIconOf(name: String, label: (Int) -> String): TileUi {
    val icons = KitIconGroups.flatMap { it.icons }
        .map { it to "${label(it.label)} ${it.words}".words().toSet() }
    val match = name.words()
        .sortedBy { it in CommonWords }
        .firstNotNullOfOrNull { word ->
            val same = SameWords[word] ?: word
            icons.firstOrNull { (_, words) -> same in words }
        }
    return match?.let { TileUi.Icon(it.first.res) } ?: TileUi.Service(name)
}

/** The picked icon, without one the suggested one. */
@Composable
internal fun rememberGoalTile(icon: String?, name: String): TileUi {
    val context = LocalContext.current
    return remember(icon, name) {
        kitIconOf(icon)?.let { TileUi.Icon(it.res) } ?: goalIconOf(name, context::getString)
    }
}

/** What moves after money went in or out: the coins and then the sticker. */
internal class JarRun(val motion: JarMotion, val oldPart: Double)

/** The sticker is as wide as this part of its jar, on the pages with more jars than one. */
internal fun stickerScale(jarWidth: Float, fontScale: Float): Float =
    jarWidth / StickerWidthPart * (ListFontPart * fontScale + ListFontRest)

private const val StickerWidthPart = 100f
private const val ListFontPart = .6f
private const val ListFontRest = .4f
private const val SingleScale = 2.84f
private const val SingleFontPart = .4f
private const val SingleFontRest = .6f

/** The sticker of a jar that is shown alone. */
internal fun singleStickerScale(fontScale: Float): Float =
    SingleScale * (SingleFontPart * fontScale + SingleFontRest)

private const val MeltStart = 740f
private const val MeltMillis = 260f

/** [goal] null = an empty jar without a sticker: nothing saved yet, or still loading. */
@Composable
internal fun GoalJar(
    goal: SavingsGoalEntity?,
    z: Float,
    modifier: Modifier = Modifier,
    run: JarRun? = null,
) {
    val isHidden = LocalAmountsHidden.current
    val part = goal?.part() ?: 0.0
    Jar(
        slot = goal?.orderNum ?: 1,
        part = part,
        ink = PaperInk.of(Kit.colors.isDark),
        modifier = modifier,
        hidden = isHidden,
        motion = run?.motion,
    ) {
        if (goal != null) {
            val tile = rememberGoalTile(goal.icon, goal.name)
            val shown = part.takeUnless { isHidden }
            val melting = run?.takeIf { !isHidden && percentOf(it.oldPart) != percentOf(part) }
            Sticker(
                z = z,
                tile = tile,
                part = shown,
                modifier = if (melting != null) {
                    Modifier.graphicsLayer { alpha = melted(melting) }
                } else {
                    Modifier
                }
            )
            if (melting != null) {
                Sticker(
                    z = z,
                    tile = tile,
                    part = melting.oldPart,
                    modifier = Modifier.graphicsLayer { alpha = 1f - melted(melting) }
                )
            }
        }
    }
}

/** 0 while the old sticker is there, 1 when the new one is. */
private fun melted(run: JarRun): Float =
    ((run.motion.ms().coerceAtMost(JAR_MS.toFloat()) - MeltStart) / MeltMillis).coerceIn(0f, 1f)

/** [part] null = the amount is hidden: only the icon. */
@Composable
private fun Sticker(z: Float, tile: TileUi, part: Double?, modifier: Modifier = Modifier) {
    val isFull = part != null && part >= 1
    JarSticker(
        z = z,
        percent = part?.let { "${percentOf(it)}%" },
        full = isFull,
        text = Kit.type.paint,
        modifier = modifier,
        fontScale = LocalDensity.current.fontScale,
    ) { size, tint ->
        when (tile) {
            is TileUi.Icon -> StickerImage(tile.res, size, tint)
            is TileUi.Service -> {
                val logo = kitLogoOf(tile.name)
                if (logo == null) {
                    StickerLetter(tile.name, z, tint)
                } else {
                    StickerLogo(logo, size, tint, isFull)
                }
            }

            else -> Unit
        }
    }
}

@Composable
private fun StickerImage(res: Int, size: Float, tint: Color?) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        modifier = Modifier.size(size.dp),
        colorFilter = tint?.let { ColorFilter.tint(it) },
    )
}

/** The sticker of a full jar is black, also in the light. */
@Composable
private fun StickerLogo(logo: KitLogo, size: Float, tint: Color, isFull: Boolean) {
    val res = if (isFull) logo.darkRes ?: logo.res else logo.res
    val isTinted = logo.tint == KitLogoTint.On ||
        logo.tint == KitLogoTint.WhiteInDark && isFull
    StickerImage(res, size, tint.takeIf { isTinted })
}

private const val LetterSize = 9.2f
private const val LetterSpacing = -.03f

@Composable
private fun StickerLetter(name: String, z: Float, tint: Color) {
    val style = Kit.type.style(LetterSize * z, 1f, 1f, FontWeight.SemiBold, LetterSpacing) // kit-ok: the letter
    BasicText(
        text = name.trim().take(1).uppercase(),
        style = style.copy(color = tint),
        maxLines = 1,
    )
}
