package com.ivy.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.model.AccountUi
import java.util.UUID
import kotlin.math.max
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private val LineHeight = 14.dp
private val LineTop = 6.dp
private val LineBottom = 14.dp
private val PieceGap = 3.dp
private val InnerCorner = 3.dp
private val OuterCorner = 7.dp
private val BoxSize = 12.dp
private val BoxCorner = 4.dp
private val BoxLine = 1.5.dp

/** The smallest piece of the line, of its width. */
private const val ThinnestPiece = 0.015

/** How much of `on` is in the piece a, the rest is the color of the sheet. */
private val PieceTones = listOf(1f, .75f, .5f, .25f)

/** "Total saldo": the parts of the accounts in the total. */
@Composable
internal fun TotalSheet(
    accounts: ImmutableList<AccountUi>,
    baseCurrency: String,
    onAccount: (UUID) -> Unit,
    onDismiss: () -> Unit,
) {
    val shares = shares(accounts.filter { it.isInTotal }, baseCurrency)
    val colors = Kit.colors
    val tones = PieceTones.map { lerp(colors.dockS, colors.on, it) }.toImmutableList()
    KitSheet(title = stringResource(R.string.k3_common_total_balance), onDismiss = onDismiss) {
        PartsLine(pieces(shares), tones)
        shares.forEachIndexed { index, share ->
            val account = share.account
            val percent = percent(share, shares)
            // The largest ones come first, so a row with a part stands at the place of its piece
            val tone = percent?.let { tones[index.coerceAtMost(MostPieces - 1)] }
            KitRow(
                title = account.name,
                tile = { PartBox(tone) },
                subtitle = if (share.value == null) {
                    stringResource(R.string.k3_common_no_rate)
                } else {
                    null
                },
                value = share.value?.let { money(it, baseCurrency) }
                    ?: account.balance?.let { money(it, account.currency) },
                subvalue = when (percent) {
                    null -> null
                    0 -> stringResource(R.string.k3_account_share_small)
                    else -> "$percent%"
                },
                onClick = { onAccount(account.id) },
            )
        }
    }
}

/** Not read by TalkBack: the rows say the same. */
@Composable
private fun PartsLine(pieces: ImmutableList<Double>, tones: ImmutableList<Color>) {
    if (pieces.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LineTop, bottom = LineBottom)
            .height(LineHeight)
            .clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(PieceGap),
    ) {
        pieces.forEachIndexed { index, part ->
            val start = if (index == 0) OuterCorner else InnerCorner
            val end = if (index == pieces.lastIndex) OuterCorner else InnerCorner
            Box(
                Modifier
                    .weight(max(part, ThinnestPiece).toFloat())
                    .fillMaxHeight()
                    .background(tones[index], RoundedCornerShape(start, end, end, start))
            )
        }
    }
}

/** An empty box for an account without a part: nothing in it, or no rate. */
@Composable
private fun PartBox(tone: Color?) {
    val shape = RoundedCornerShape(BoxCorner)
    Box(
        Modifier
            .size(BoxSize)
            .then(
                if (tone == null) {
                    Modifier.border(BoxLine, Kit.colors.on4, shape)
                } else {
                    Modifier.background(tone, shape)
                }
            )
    )
}
