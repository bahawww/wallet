package com.ivy.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import com.ivy.legacy.ui.kit.rememberAccountFace
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.AccountFace
import com.ivy.ui.kit.benda.CardMetrics
import com.ivy.ui.kit.benda.PocketText
import com.ivy.ui.kit.benda.WalletObject
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.kitSymbol
import com.ivy.ui.kit.model.AccountUi

internal const val Slots = 4
private const val MaxShown = 6
private const val Front = 5
private const val OthersKey = "lain"
private val OthersColor = Color(0xFF6B6C73) // kit-ok: 05a

/** Back to front: Tunai, GoPay, Dana darurat, BCA, then the others, the newest in front. */
private val Stack = listOf(IntroKind.Cash, IntroKind.GoPay, IntroKind.Emergency, IntroKind.Bca)

internal fun stacked(accounts: List<IntroAccount>): List<IntroAccount> =
    accounts.filter { it.kind != null }.sortedBy { Stack.indexOf(it.kind) } +
        accounts.filter { it.kind == null }.sortedBy { it.orderNum }

/** One wallet for all three steps; only its cards change. */
@Composable
internal fun IntroWallet(
    state: IntroState,
    metrics: CardMetrics,
    onCard: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFirst = state.step == OnboardingState.First
    val accounts = if (isFirst) emptyList() else stacked(state.accounts)
    val picked = accounts.filter { it.isPicked }
    val behind = if (picked.size > MaxShown) picked.dropLast(Front) else emptyList()
    val pencil = if (state.step == OnboardingState.Accounts) painterResource(R.drawable.kit_b_edit) else null

    val faces = accounts.map { account -> key(account.key) { face(account).with(account.key, pencil) } }
    val others = if (behind.isEmpty()) {
        null
    } else {
        AccountFace(
            key = OthersKey,
            name = stringResource(R.string.k3_common_more),
            amount = money(behind.sumOf { it.amount * (it.rate ?: 0.0) }, state.currency),
            color = OthersColor,
            icon = painterResource(R.drawable.kit_card),
        )
    }
    val shown = picked.filter { it !in behind }.map { it.key }.toSet() + setOfNotNull(others?.key)

    val balance = stringResource(R.string.k3_common_balance)
    val sum = "${kitSymbol(state.currency)} ${money(state.total, state.currency)}"
    val total = if (isFirst) null else PocketText(balance, sum)
    val locale = LocalConfiguration.current.locales[0]
    val template = stringResource(R.string.k3_intro_opening_balance)

    WalletObject(
        cards = listOfNotNull(others) + faces,
        left = total,
        right = null,
        m = metrics,
        dark = Kit.colors.isDark,
        font = Kit.type.font,
        onCard = if (state.step == OnboardingState.Accounts) {
            { face -> if (face.key != OthersKey) onCard(face.key) }
        } else {
            null
        },
        modifier = modifier,
        slots = Slots,
        shown = { it.key in shown },
        cardModifier = { face ->
            if (state.step == OnboardingState.Accounts && face.key != OthersKey) {
                val label = String.format(locale, template, face.name) + ", " + face.amount.orEmpty()
                Modifier.clearAndSetSemantics {
                    contentDescription = label
                    onClick {
                        onCard(face.key)
                        true
                    }
                }
            } else {
                Modifier
            }
        },
    )
}

@Composable
private fun face(account: IntroAccount): AccountFace = rememberAccountFace(
    AccountUi(
        id = account.id,
        name = account.name,
        currency = account.currency,
        color = account.color,
        icon = account.icon,
        balance = account.amount,
    )
)

/** The card is found by the key of the intro, not by the id. */
private fun AccountFace.with(key: String, edit: Painter?): AccountFace = AccountFace(
    key = key,
    name = name,
    amount = amount,
    color = color,
    brand = brand,
    logo = logo,
    logoHeight = logoHeight,
    logoAspect = logoAspect,
    icon = icon,
    converted = converted,
    editIcon = edit,
)
