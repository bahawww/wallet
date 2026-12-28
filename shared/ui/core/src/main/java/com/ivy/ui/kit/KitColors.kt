package com.ivy.ui.kit

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** The tones of the app. Color exists only on account cards and logos. */
@Suppress("DataClassFunctions")
@Immutable
data class KitColors(
    val isDark: Boolean,
    val bg: Color,
    val on: Color,
    val on2: Color,
    val on3: Color,
    val on4: Color,
    val sf: Color,
    val sel: Color,
    val ln: Color,
    val pri: Color,
    val onpri: Color,
    val paper: Color,
    val paper2: Color,
    val edge: Color,
    val dock: Color,
    val dockS: Color,
    val tb: Color,
    val w1: Color,
    val w2: Color,
    val w3: Color,
    val stitch: Color,
    /** The moving part of [Segmented]. */
    val thumb: Color,
    /** The marker of the dock and of the swipe from the add button. */
    val mark: Color,
    /** A tile on a popup or on a held row. */
    val raised: Color,
    /** Behind a sheet and a popup. */
    val scrim: Color,
    /** Over the blur behind a held row, and [holdSolid] where nothing can be blurred. */
    val holdTint: Color,
    val holdSolid: Color,
) {
    /** A pressed row of a menu, and with [strong] the gray button of a popup. */
    fun press(strong: Boolean = false): Color = on.copy(alpha = if (strong && isDark) 0.12f else 0.07f)

    /** The colors inside a sheet: in the dark its fields and tiles are one step brighter. */
    fun inSheet(): KitColors = if (isDark) copy(sf = SheetFill, tb = SheetFill) else this

    /** The dialog of a wide window: dark it is lighter than the page. */
    fun inDialog(): KitColors = if (isDark) copy(bg = DialogGround, sf = DialogFill, tb = DialogFill) else this
}

private val SheetFill = Color(0xFF2B2B2F)
private val DialogGround = Color(0xFF151517)
private val DialogFill = Color(0xFF232326)

val KitLight = KitColors(
    isDark = false,
    bg = Color(0xFFFFFFFF),
    on = Color(0xFF111112),
    on2 = Color(0xFF68686E),
    on3 = Color(0xFFB4B4BA),
    on4 = Color(0xFF8A8A90),
    sf = Color(0xFFF3F3F5),
    sel = Color(0xFFECECEF),
    ln = Color(0xFF151719).copy(alpha = 0.10f),
    pri = Color(0xFF151516),
    onpri = Color(0xFFFFFFFF),
    paper = Color(0xFFFFFFFF),
    paper2 = Color(0xFFFBFBFC),
    edge = Color(0xFF151719).copy(alpha = 0.12f),
    dock = Color(0xFFFFFFFF).copy(alpha = 0.82f),
    dockS = Color(0xFFFFFFFF),
    tb = Color(0xFFF2F2F4),
    w1 = Color(0xFF2B2B2E),
    w2 = Color(0xFF141415),
    w3 = Color(0xFF0B0B0C),
    stitch = Color(0xFFFFFFFF).copy(alpha = 0.20f),
    thumb = Color(0xFFFFFFFF),
    mark = Color(0xFFF3F3F5),
    raised = Color(0xFFF2F2F4),
    scrim = Color(0xFF0A0A0C).copy(alpha = 0.36f),
    holdTint = Color(0xFFF0F0F3).copy(alpha = 0.42f),
    holdSolid = Color(0xFFF0F0F3).copy(alpha = 0.90f),
)

/** The only dark theme: pure black. */
val KitDark = KitColors(
    isDark = true,
    bg = Color(0xFF000000),
    on = Color(0xFFF4F4F5),
    on2 = Color(0xFFA0A0A7),
    on3 = Color(0xFF55555B),
    on4 = Color(0xFF6E6E75),
    sf = Color(0xFF1B1B1D),
    sel = Color(0xFF262629),
    ln = Color(0xFFFFFFFF).copy(alpha = 0.10f),
    pri = Color(0xFFF4F4F5),
    onpri = Color(0xFF111112),
    paper = Color(0xFF1B1B1E),
    paper2 = Color(0xFF121214),
    edge = Color(0xFFFFFFFF).copy(alpha = 0.13f),
    dock = Color(0xFF1E1E21).copy(alpha = 0.80f),
    dockS = Color(0xFF1E1E21),
    tb = Color(0xFF1C1C1F),
    w1 = Color(0xFF3A3A3E),
    w2 = Color(0xFF232326),
    w3 = Color(0xFF1A1A1C),
    stitch = Color(0xFFFFFFFF).copy(alpha = 0.22f),
    thumb = Color(0xFF39393D),
    mark = Color(0xFF343438),
    raised = Color(0xFF2C2C30),
    scrim = Color(0xFF000000).copy(alpha = 0.60f),
    holdTint = Color(0xFF000000).copy(alpha = 0.42f),
    holdSolid = Color(0xFF000000).copy(alpha = 0.88f),
)

private val Ink = Color(0xFF151516)
private const val ReadableContrast = 4.5f

/** Text and icon on a color the user picked: white when it is readable, or else near black. Cards with a brand color (kitBankOf) are always white. */
fun inkOn(card: Color): Color =
    if (1.05f / (card.luminance() + 0.05f) < ReadableContrast) Ink else Color.White
