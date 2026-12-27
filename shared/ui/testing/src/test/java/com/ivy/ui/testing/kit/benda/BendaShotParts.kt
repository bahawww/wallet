@file:Suppress("MagicNumber", "LongParameterList", "MatchingDeclarationName", "NoImplicitFunctionReturnType")

package com.ivy.ui.testing.kit.benda

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.AccountFace
import com.ivy.ui.kit.kitBankOf
import com.ivy.ui.kit.kitCardColor

/** A bare page of the background colour, with the sides of every page. */
@Composable
internal fun BendaPage(
    gap: Dp = 24.dp,
    side: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    Modifier.fillMaxSize().background(Kit.colors.bg).padding(horizontal = side, vertical = 24.dp),
    verticalArrangement = Arrangement.spacedBy(gap),
    content = content,
)

/** Like rememberAccountFace, from the name and the saved colour of the fixture. */
@Composable
internal fun face(name: String, amount: String?, saved: Long, icon: Int = R.drawable.kit_cat_koin): AccountFace {
    val color = kitCardColor(name, saved.toInt())
    val bank = kitBankOf(name)
    val logo = bank?.takeIf { it.showsLogo(name) }?.logo
    return AccountFace(
        key = name,
        name = name,
        amount = amount,
        color = color.card,
        brand = color.brand,
        logo = logo?.let { painterResource(it) },
        logoHeight = (bank?.height ?: 0f).dp,
        logoAspect = bank?.ratio ?: 1f,
        icon = if (logo == null) painterResource(icon) else null,
    )
}

/** The four cards of the pictures, back to front. */
@Composable
internal fun mockupFaces(): List<AccountFace> = listOf(
    face("Tunai", "700.000", 0xFFDE8C00),
    face("GoPay", "1.284.500", 0xFF00AED6),
    face("Dana darurat", "2.000.000", 0xFFDCDDE2, R.drawable.kit_cat_tabungan),
    face("BCA", "8.465.500", 0xFF0060AF),
)
