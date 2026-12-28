package com.ivy.loans.loandetails

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.loans.dueDates
import com.ivy.loans.loanTile
import com.ivy.loans.nextCouponRest
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.benda.Coupon
import com.ivy.ui.kit.benda.LoanTicket
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.TEAR_DELAY
import com.ivy.ui.kit.benda.TEAR_MS
import com.ivy.ui.kit.benda.TEAR_STEP
import com.ivy.ui.kit.benda.rememberCouponsStacked
import com.ivy.ui.kit.benda.rememberObjectClock
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitShort
import java.math.BigDecimal
import java.time.format.DateTimeFormatter

private const val Rupiah = "IDR"
private val Side = 20.dp
private val Gap = 14.dp
private val Above = 6.dp
private val Below = 26.dp
private val PageSides = 40.dp

/** The coupons as the ticket writes them; the next one says what is still to pay of it. */
@Composable
private fun coupons(page: LoanPage): List<Coupon> {
    val locale = kitLocale()
    val isHidden = LocalAmountsHidden.current
    return remember(page, locale, isHidden) {
        fun short(value: BigDecimal): String = when {
            isHidden -> HiddenDots
            page.currency == Rupiah -> kitShort(value.toDouble(), page.currency, locale)
            else -> kitAmount(value.toDouble(), page.currency, locale)
        }

        val month = DateTimeFormatter.ofPattern("MMM", locale)
        dueDates(page.loan, page.sum).mapIndexed { i, date ->
            val amount = if (i == page.sum.paidCoupons) {
                nextCouponRest(page.loan, page.sum)
            } else {
                page.sum.coupons[i]
            }
            Coupon(date.dayOfMonth.toString(), date.format(month), short(amount))
        }
    }
}

/** True when the amounts of the later coupons stand in rows of the page. */
@Composable
internal fun isCouponsStacked(page: LoanPage): Boolean = rememberCouponsStacked(
    coupons = coupons(page),
    paid = page.sum.paidCoupons,
    small = false,
    text = Kit.type.paint,
    widthDp = (Kit.window.size.width - PageSides).value,
)

@Composable
internal fun DetailsTicket(page: LoanPage, onName: () -> Unit, onPay: () -> Unit) {
    val coupons = coupons(page)
    val paid = page.sum.paidCoupons
    // The paid coupons that were seen last: those paid since then come loose
    var seen by rememberSaveable { mutableIntStateOf(Int.MAX_VALUE) }
    val from = remember(paid) { minOf(seen, paid) }
    LaunchedEffect(paid) { seen = paid }
    val tears = from < paid && coupons.isNotEmpty()
    val total = TEAR_DELAY + TEAR_MS + TEAR_STEP * (paid - from - 1).coerceAtLeast(0)
    val clock = rememberObjectClock(key = paid, total = total, play = tears)

    val progress = progress(page)
    val count = if (coupons.size > 1) {
        stringResource(R.string.k3_loan_coupon_count, paid, coupons.size)
    } else {
        null
    }
    LoanTicket(
        coupons = coupons,
        paid = paid,
        small = false,
        ink = PaperInk.of(Kit.colors.isDark),
        text = Kit.type.paint,
        modifier = Modifier
            .padding(top = Above, bottom = Below)
            .sharedFly("pj-${page.loan.id}"),
        tearFrom = if (tears) from else paid,
        tear = clock,
        headerLabel = headerLabel(page, coupons.size),
        onHeader = onName,
        couponsLabel = couponsLabel(page),
        onCoupons = if (coupons.isEmpty()) null else onPay,
    ) {
        Head(page.loan.name, progress, count)
    }
}

/** "900 rb dari 1,5 jt", while there is something left and something paid. */
@Composable
private fun progress(page: LoanPage): String? {
    val sum = page.sum
    if (sum.rest.signum() <= 0 || sum.paid.signum() <= 0) return null
    val locale = kitLocale()
    val isHidden = LocalAmountsHidden.current
    fun short(value: BigDecimal): String = when {
        isHidden -> HiddenDots
        page.currency == Rupiah -> kitShort(value.toDouble(), page.currency, locale)
        else -> kitAmount(value.toDouble(), page.currency, locale)
    }
    return stringResource(R.string.k3_loan_progress, short(sum.paid), short(sum.total))
}

/** "Raka, dibayar 900.000 dari 1.500.000, cicilan 3 dari 5, ubah nama". */
@Composable
private fun headerLabel(page: LoanPage, count: Int): String {
    val sum = page.sum
    val paid = if (sum.rest.signum() > 0 && sum.paid.signum() > 0) {
        stringResource(
            R.string.k3_loan_a11y_paid,
            spokenMoney(money(sum.paid.toDouble(), page.currency)),
            spokenMoney(money(sum.total.toDouble(), page.currency)),
        )
    } else {
        null
    }
    val part = if (count > 1) {
        stringResource(R.string.k3_loan_a11y_installment, sum.paidCoupons, count)
    } else {
        null
    }
    val rename = stringResource(R.string.k3_loan_a11y_rename)
    return listOfNotNull(page.loan.name, paid, part, rename).joinToString(", ")
}

/** "Catat bayar, 28 Desember 300.000, 28 Januari 300.000". */
@Composable
private fun couponsLabel(page: LoanPage): String {
    val date = DateTimeFormatter.ofPattern("d MMMM", kitLocale())
    val said = dueDates(page.loan, page.sum).mapIndexedNotNull { i, day ->
        if (i < page.sum.paidCoupons) return@mapIndexedNotNull null
        val amount = if (i == page.sum.paidCoupons) {
            nextCouponRest(page.loan, page.sum)
        } else {
            page.sum.coupons[i]
        }
        day.format(date) + " " + spokenMoney(money(amount.toDouble(), page.currency))
    }
    return stringResource(R.string.k3_loan_a11y_pay, said.joinToString(", "))
}

/** Tile, name, progress and "3 dari 5", which goes below the name without room beside it. */
@Composable
private fun Head(name: String, progress: String?, count: String?) {
    val colors = Kit.colors
    val nameStyle = Kit.type.number
    val countStyle = Kit.type.meta
    val sub = Kit.type.sub
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Side)
    ) {
        val room = maxWidth - KitSize.Tile - Gap * 2
        val wide = maxOf(widthOf(name, nameStyle), widthOf(progress.orEmpty(), sub))
        val isBelow = count != null && wide + widthOf(count, countStyle) > room
        Row(
            horizontalArrangement = Arrangement.spacedBy(Gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KitTile(loanTile(name))
            Column(Modifier.weight(1f)) {
                BasicText(
                    text = name,
                    style = nameStyle.copy(color = colors.on),
                    overflow = TextOverflow.Ellipsis,
                )
                progress?.let { BasicText(it, style = sub.copy(color = colors.on2)) }
                if (isBelow) count?.let { BasicText(it, style = countStyle.copy(color = colors.on2)) }
            }
            if (!isBelow) count?.let { BasicText(it, style = countStyle.copy(color = colors.on2)) }
        }
    }
}

@Composable
private fun widthOf(text: String, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    return with(LocalDensity.current) { measurer.measure(text, style, maxLines = 1).size.width.toDp() }
}

/** The ticket while the loan loads. */
@Composable
internal fun GhostDetailsTicket() {
    LoanTicket(
        coupons = listOf(Coupon("", "", "")),
        paid = 0,
        small = false,
        ink = PaperInk.of(Kit.colors.isDark),
        text = Kit.type.paint,
        modifier = Modifier.padding(top = Above, bottom = Below),
    ) {
        Skeleton(Modifier.padding(horizontal = Side)) { SkeletonRows(1) }
    }
}
