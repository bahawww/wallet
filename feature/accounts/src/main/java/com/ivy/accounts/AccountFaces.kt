package com.ivy.accounts

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.legacy.ui.kit.rememberAccountFace
import com.ivy.ui.R
import com.ivy.ui.kit.benda.AccountFace
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.kitSymbol
import com.ivy.ui.kit.model.AccountUi

/** As [rememberAccountFace], with "Rp 20.048.350" or "Belum ada kurs" under a foreign balance. */
@Composable
internal fun accountFace(account: AccountUi, baseCurrency: String): AccountFace {
    val face = rememberAccountFace(account)
    if (account.currency == baseCurrency || account.balance == null) return face
    val converted = account.converted
        ?.let { "${kitSymbol(baseCurrency)} ${money(it, baseCurrency)}" }
        ?: stringResource(R.string.k3_common_no_rate)
    return AccountFace(
        key = face.key,
        name = face.name,
        amount = face.amount,
        color = face.color,
        brand = face.brand,
        logo = face.logo,
        logoHeight = face.logoHeight,
        logoAspect = face.logoAspect,
        icon = face.icon,
        converted = converted,
    )
}
