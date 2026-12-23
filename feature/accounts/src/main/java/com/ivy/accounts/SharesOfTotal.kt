package com.ivy.accounts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.data.model.AccountId
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.userColor
import com.ivy.legacy.data.model.AccountData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private const val MinShare = 0.04
private val BarHeight = 12.dp
private val BarGap = 4.dp

@Immutable
internal data class Share(
    val account: AccountId,
    val color: Color,
    val part: Float,
)

internal fun sharesOfTotal(accounts: List<AccountData>, baseCurrency: String): ImmutableList<Share> {
    val balances = accounts
        .filter { it.account.includeInBalance }
        .mapNotNull { data ->
            // Without an exchange rate the balance can't be compared with the others
            val balance = data.balanceBaseCurrency
                ?: data.balance.takeIf { data.account.asset.code == baseCurrency }
            balance?.let { data.account to it }
        }
        .filter { (_, balance) -> balance > 0 }
        .sortedByDescending { (_, balance) -> balance }
    val total = balances.sumOf { (_, balance) -> balance }
    val parts = balances.map { (_, balance) -> (balance / total).coerceAtLeast(MinShare) }
    return balances.mapIndexed { index, (account, _) ->
        Share(
            account = account.id,
            color = userColor(account.color.value.toComposeColor()),
            part = (parts[index] / parts.sum()).toFloat()
        )
    }.toImmutableList()
}

/** Moves the parts of the bar from the old shares to the new ones. */
@Stable
internal class SharesBarState(initial: List<Share>) {
    private var from by mutableStateOf(initial)
    private var to by mutableStateOf(initial)
    private val progress = Animatable(1f)

    val shares: List<Share> get() = sharesBetween(from, to, progress.value)

    suspend fun animateTo(target: List<Share>, spec: AnimationSpec<Float>) {
        if (target != to) {
            val shown = shares
            progress.snapTo(0f)
            from = shown
            to = target
        }
        progress.animateTo(1f, spec)
    }
}

/** A new account grows from nothing. One that is gone shrinks at the end of the bar. */
internal fun sharesBetween(from: List<Share>, to: List<Share>, progress: Float): List<Share> {
    if (progress == 1f) return to
    val old = from.associateBy { it.account }
    val moved = to.map { share ->
        val start = old[share.account]?.part ?: 0f
        share.copy(part = start + (share.part - start) * progress)
    }
    val kept = to.mapTo(mutableSetOf()) { it.account }
    val gone = from.filter { it.account !in kept }.map { it.copy(part = it.part * (1f - progress)) }
    return moved + gone
}

/** How the money is spread over the accounts. The colors are the ones of the account icons. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SharesOfTotal(shares: ImmutableList<Share>, bar: SharesBarState) {
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(shares) { bar.animateTo(shares, spec) }
    Spacer(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .height(BarHeight)
            .drawBehind {
                val gap = BarGap.toPx()
                val radius = CornerRadius(size.height / 2)
                scale(scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, scaleY = 1f) {
                    var start = 0f
                    bar.shares.forEach { share ->
                        val space = share.part * (size.width + gap)
                        // The spring goes a little past the end
                        val width = (space - gap).coerceAtMost(size.width - start)
                        if (width > 0f) {
                            drawRoundRect(
                                color = share.color,
                                topLeft = Offset(start, 0f),
                                size = Size(width, size.height),
                                cornerRadius = radius
                            )
                        }
                        start += space
                    }
                }
            }
    )
}
