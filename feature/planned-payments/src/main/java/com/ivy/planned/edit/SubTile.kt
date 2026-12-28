package com.ivy.planned.edit

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitLogo
import com.ivy.ui.kit.KitLogoTint
import com.ivy.ui.kit.KitShadow
import com.ivy.ui.kit.css
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitInners
import com.ivy.ui.kit.kitLogoOf

private val BigTileSize = 92.dp
private val BigTileShape = RoundedCornerShape(26.dp)
private const val Tilt = -5f
private const val IconPart = .58f
private const val LetterSize = 44
private const val LetterTracking = -.03f
private const val BadgeTracking = -.017f
private const val GlossAlpha = .16f
private const val GlossEnd = .55f
private val Ink = Color(0xFF141418) // kit-ok: the shadow of the big tile
private val BadgeShape = RoundedCornerShape(10.dp)
private val BadgeOut = 9.dp
private val BadgeDown = 7.dp
private val BadgeWidth = 34.dp
private val BadgeHeight = 28.dp
private val BadgeSides = 8.dp
private const val BadgeSize = 14
private const val BadgeBase = .6f
private const val BadgeFollows = .4f

/** The big tilted tile of one subscription, [day] of the month on it, null = none. Not read aloud. */
@Composable
internal fun BigTile(
    name: String,
    @DrawableRes icon: Int?,
    day: Int?,
    modifier: Modifier = Modifier,
    flyKey: String? = null,
) {
    Box(modifier.size(BigTileSize).clearAndSetSemantics { }) {
        TileFace(name, icon, Modifier.sharedFly(flyKey).rotate(Tilt))
        if (day != null) {
            DayBadge(day, Modifier.align(Alignment.BottomEnd).offset(x = BadgeOut, y = BadgeDown))
        }
    }
}

@Composable
private fun TileFace(name: String, @DrawableRes icon: Int?, modifier: Modifier = Modifier) {
    val colors = Kit.colors
    val shadow = tileShadow(colors.isDark)
    val gloss = Brush.verticalGradient(
        0f to Color.White.copy(alpha = GlossAlpha), // kit-ok: the gloss of the tile
        GlossEnd to Color.White.copy(alpha = 0f), // kit-ok: the gloss of the tile
    )
    Box(
        modifier
            .size(BigTileSize)
            .kitDrops(shadow, BigTileShape)
            .background(colors.tb, BigTileShape)
            .background(gloss, BigTileShape)
            .kitInners(shadow, BigTileShape),
        contentAlignment = Alignment.Center,
    ) {
        val logo = kitLogoOf(name)
        when {
            logo != null -> TileLogo(logo)
            icon != null -> Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(BigTileSize * IconPart),
                colorFilter = ColorFilter.tint(colors.on),
            )

            else -> BasicText(
                text = name.trim().take(1).uppercase(),
                style = Kit.type.style(LetterSize, 1f, 1f, FontWeight.SemiBold, LetterTracking) // kit-ok: the letter
                    .copy(color = colors.on),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TileLogo(logo: KitLogo) {
    val colors = Kit.colors
    val isTinted = logo.tint == KitLogoTint.On || logo.tint == KitLogoTint.WhiteInDark && colors.isDark
    Image(
        painter = painterResource(if (colors.isDark) logo.darkRes ?: logo.res else logo.res),
        contentDescription = null,
        modifier = Modifier.size(BigTileSize * logo.part),
        colorFilter = if (isTinted) ColorFilter.tint(colors.on) else null,
    )
}

@Suppress("MagicNumber") // the numbers of the CSS in 03
private fun tileShadow(isDark: Boolean): KitShadow {
    val inners = listOf(
        Shadow(
            radius = 0.dp,
            color = Color.White.copy(alpha = .28f), // kit-ok: the edge of the tile
            offset = DpOffset(0.dp, 1.dp),
        ),
        Shadow(radius = 0.dp, color = Color.Black.copy(alpha = .1f), spread = .5.dp), // kit-ok: the edge
    )
    val drops = if (isDark) {
        listOf(css(16, 24, -8, Color.Black, .7f)) // kit-ok: the shadow of the big tile
    } else {
        listOf(css(1, 2, 0, Ink, .12f), css(16, 24, -8, Ink, .3f))
    }
    return KitShadow(drops, inners)
}

@Composable
private fun DayBadge(day: Int, modifier: Modifier = Modifier) {
    val colors = Kit.colors
    val shadow = Kit.shadow.soft
    Box(
        modifier
            .defaultMinSize(minWidth = BadgeWidth, minHeight = BadgeHeight)
            .kitDrops(shadow, BadgeShape)
            .background(colors.paper, BadgeShape)
            .kitInners(shadow, BadgeShape)
            .padding(horizontal = BadgeSides),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = day.toString(),
            style = Kit.type.style(
                BadgeSize,
                BadgeBase + BadgeFollows * Kit.type.k,
                1f,
                FontWeight.SemiBold, // kit-ok: the badge of 03
                BadgeTracking,
                tabular = true,
            ).copy(color = colors.on),
            maxLines = 1,
        )
    }
}
