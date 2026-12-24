package com.ivy.legacy.utils

import com.ivy.data.model.Account
import com.ivy.domain.usecase.template.Template

/** What the template records, and what arrives of a transfer to another currency. */
fun Template.formatAmounts(): String {
    val sent = amountIn(entity.amount, account)
    val received = entity.toAmount?.takeIf { toAccount != null && toAccount?.asset != account?.asset }
    return if (received == null) sent else "$sent \u2192 ${amountIn(received, toAccount)}"
}

private fun amountIn(amount: Double, account: Account?): String {
    val currency = account?.asset?.code.orEmpty()
    return "${amount.format(currency)} $currency".trim()
}
