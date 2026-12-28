package com.ivy.loans.loandetails

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.data.model.LoanType
import com.ivy.domain.money.LoanStepKind
import com.ivy.loans.LoanRecordDeletePopup
import com.ivy.loans.dueDates
import com.ivy.navigation.EditLoanRecordScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.kitFade
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

private const val ScrollMillis = 320
private const val SkeletonCount = 5
private const val Hundred = 100.0
private const val MaxYears = 2L
private val SkeletonHeight = 54.dp
private const val HistoryKey = "history"
private val FadeAbove = 28.dp
private val EndSpace = 20.dp

/** What the page asks of the outside. */
internal class LoanActions(
    val onEvent: (LoanPageEvent) -> Unit,
    /** Writes, and offers to try again when it fails. */
    val save: ((onFailed: () -> Unit) -> LoanPageEvent) -> Unit,
    val pickAccount: (UUID) -> Unit,
    val open: (Screen) -> Unit,
    val back: () -> Unit,
)

/** The sheet or popup of the page. */
internal enum class LoanSheet { Name, Due, Account, Note, Type, Delete }

@Composable
internal fun LoanDetailsPage(
    state: LoanPageState,
    type: LoanType?,
    actions: LoanActions,
    modifier: Modifier = Modifier,
    /** For a snapshot. */
    sheetAtStart: LoanSheet? = null,
) {
    var sheet by rememberSaveable { mutableStateOf(sheetAtStart) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val page = state.page
    val scroll = rememberKitScroll()
    val form = { recordId: UUID?, isInitial: Boolean ->
        if (page != null) actions.open(EditLoanRecordScreen(page.loan.id, recordId, isInitial))
    }

    KitPage(
        bar = {
            Bar(page, page?.loan?.type ?: type, actions.back) { if (page != null) sheet = LoanSheet.Delete }
        },
        modifier = modifier,
        scroll = scroll,
        bottom = { MainButton(page) { form(null, false) } },
    ) {
        if (page == null) {
            loading(type)
        } else {
            item(key = "number") { Rest(page) }
            item(key = "ticket") {
                DetailsTicket(page, onName = { sheet = LoanSheet.Name }, onPay = { form(null, false) })
            }
            item(key = "details") {
                Details(page, scroll, onOpen = { sheet = it }, onTotal = { form(null, true) })
            }
            history(page, actions, form) { deleting = it.toString() }
            // The content ends 114 above the navigation bar
            item(key = "end") { Spacer(Modifier.height(EndSpace)) }
        }
    }

    if (page != null) {
        LoanSheets(page, state, sheet, actions) { sheet = null }
        page.rows.firstOrNull { it.record.id.toString() == deleting }?.let { row ->
            DeleteRecord(page, row, actions) { deleting = null }
        }
    }
}

@Composable
private fun Bar(page: LoanPage?, type: LoanType?, onBack: () -> Unit, onDelete: () -> Unit) {
    KitBar(
        title = type?.let { stringResource(it.nameRes()) }.orEmpty(),
        onBack = onBack,
        mini = page?.let { money(it.sum.rest.abs().toDouble(), it.currency) },
    ) {
        BarIcon(R.drawable.kit_b_trash, stringResource(R.string.k3_loan_delete_a11y), onDelete)
    }
}

internal fun LoanType.nameRes(): Int =
    if (this == LoanType.LEND) R.string.k3_loan_lent else R.string.k3_loan_borrowed

@Composable
private fun MainButton(page: LoanPage?, onClick: () -> Unit) {
    val sign = page?.sum?.rest?.signum() ?: 1
    val text = when {
        sign > 0 -> R.string.k3_loan_pay
        sign == 0 -> R.string.k3_loan_record_more
        page?.loan?.type == LoanType.LEND -> R.string.k3_loan_record_return
        else -> R.string.k3_loan_record_returned
    }
    val bg = Kit.colors.bg
    KitButton(
        text = stringResource(text),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            // The list fades out above the button and stays hidden behind and below it
            .drawBehind {
                val fade = FadeAbove.toPx()
                val side = KitSize.Side.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(bg.copy(alpha = 0f), bg),
                        startY = -fade,
                        endY = 0f,
                    ),
                    topLeft = Offset(-side, -fade),
                    size = Size(size.width + 2 * side, fade),
                )
            },
    )
}

private fun LazyListScope.loading(type: LoanType?) {
    item(key = "number") {
        BigNumber(
            value = null,
            // The skeleton of the label is as wide as the label that comes
            label = stringResource(
                if (type == LoanType.BORROW) R.string.k3_loan_left_borrowed else R.string.k3_loan_left_lent
            ),
            loadingText = "000.000",
            isLabelLoading = true,
        )
    }
    item(key = "ticket") { GhostDetailsTicket() }
    item(key = "rows") {
        SkeletonRows(SkeletonCount, hasTile = false, minHeight = SkeletonHeight)
    }
}

@Composable
private fun Rest(page: LoanPage) {
    val sign = page.sum.rest.signum()
    val label = when {
        sign == 0 -> R.string.k3_loan_paid_off
        sign < 0 -> R.string.k3_loan_overpaid
        page.loan.type == LoanType.LEND -> R.string.k3_loan_left_lent
        else -> R.string.k3_loan_left_borrowed
    }
    BigNumber(
        value = page.sum.rest.abs().toDouble(),
        label = stringResource(label),
        currency = page.currency,
    )
}

@Composable
private fun Details(
    page: LoanPage,
    scroll: LazyListState,
    onOpen: (LoanSheet) -> Unit,
    onTotal: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sum = page.sum
    Column(Modifier.fillMaxWidth()) {
        DetailRow(
            label = stringResource(R.string.k3_loan_total),
            value = money(sum.total.toDouble(), page.currency),
            onClick = onTotal,
        )
        if (sum.interest.signum() > 0) {
            DetailRow(
                label = stringResource(R.string.k3_loan_interest),
                value = stringResource(
                    R.string.k3_loan_interest_value,
                    money(sum.interest.toDouble(), page.currency),
                    percent(sum.interest, sum.total),
                ),
                onClick = {
                    scope.launch {
                        val info = scroll.layoutInfo
                        val to = info.visibleItemsInfo.firstOrNull { it.key == HistoryKey }?.offset
                            ?: info.viewportSize.height
                        scroll.animateScrollBy(to.toFloat(), kitFade(ScrollMillis))
                    }
                },
            )
        }
        DueRows(page, onOpen)
        DetailRow(
            label = stringResource(R.string.k3_common_account),
            value = page.account?.name,
            onClick = { onOpen(LoanSheet.Account) },
        )
        DetailRow(
            label = stringResource(R.string.k3_common_note),
            value = page.loan.note?.takeIf { it.isNotBlank() },
            empty = stringResource(R.string.k3_input_note_hint),
            onClick = { onOpen(LoanSheet.Note) },
        )
        DetailRow(
            label = stringResource(R.string.k3_common_type),
            value = stringResource(page.loan.type.nameRes()),
            onClick = { onOpen(LoanSheet.Type) },
        )
    }
}

@Composable
private fun percent(part: BigDecimal, total: BigDecimal): String {
    val value = if (total.signum() == 0) 0.0 else part.toDouble() * Hundred / total.toDouble()
    val format = NumberFormat.getNumberInstance(kitLocale())
    format.maximumFractionDigits = 1
    return format.format(value)
}

/** "Jatuh tempo", and one row per later coupon when the ticket has no room for their amounts. */
@Composable
private fun DueRows(page: LoanPage, onOpen: (LoanSheet) -> Unit) {
    val overlay = LocalKitOverlay.current
    val paidOff = stringResource(R.string.k3_loan_already_paid)
    val dates = dueDates(page.loan, page.sum)
    val next = dates.getOrNull(page.sum.paidCoupons) ?: dates.lastOrNull()
    val isDone = page.sum.rest.signum() <= 0
    val open = {
        if (isDone) overlay.show(KitToast(paidOff)) else onOpen(LoanSheet.Due)
    }
    DetailRow(
        label = stringResource(R.string.k3_loan_due),
        value = next?.let { dueText(it) },
        empty = stringResource(if (isDone) R.string.k3_common_done else R.string.k3_common_add),
        onClick = open,
    )
    if (isCouponsStacked(page)) {
        val month = DateTimeFormatter.ofPattern("d MMM", kitLocale())
        dates.indices.drop(page.sum.paidCoupons + 1).forEach { i ->
            DetailRow(
                label = dates[i].format(month),
                value = money(page.sum.coupons[i].toDouble(), page.currency),
                onClick = open,
            )
        }
    }
}

@Composable
private fun dueText(date: LocalDate): String {
    val today = kitNow().toLocalDate()
    val late = ChronoUnit.DAYS.between(date, today).toInt()
    return when {
        late == 0 -> stringResource(R.string.k3_common_today)
        late > 0 -> androidx.compose.ui.res.pluralStringResource(R.plurals.k3_loan_overdue_days, late, late)
        else -> date.format(DateTimeFormatter.ofPattern("EEEE, d MMM", kitLocale()))
    }
}

internal fun dueLimits(today: LocalDate, next: LocalDate?): Pair<LocalDate, LocalDate> {
    val first = today.withDayOfMonth(1)
    return minOf(first, next ?: first) to today.plusYears(MaxYears)
}

/** "Hari ini", "Kemarin", else "28 Nov", with the year when it is another one. */
@Composable
private fun dayText(date: LocalDate): String {
    val today = kitNow().toLocalDate()
    return when (date) {
        today -> stringResource(R.string.k3_common_today)
        today.minusDays(1) -> stringResource(R.string.k3_common_yesterday)
        else -> {
            val pattern = if (date.year == today.year) "d MMM" else "d MMM yyyy"
            date.format(DateTimeFormatter.ofPattern(pattern, kitLocale()))
        }
    }
}

private fun LazyListScope.history(
    page: LoanPage,
    actions: LoanActions,
    form: (UUID?, Boolean) -> Unit,
    onDelete: (UUID) -> Unit,
) {
    item(key = HistoryKey) {
        val paid = page.sum.paid
        DayHeader(
            title = stringResource(R.string.k3_loan_history),
            value = paid.takeIf { it.signum() > 0 }?.let {
                stringResource(R.string.k3_loan_paid_sum, money(it.toDouble(), page.currency))
            },
        )
    }
    items(page.rows.size, key = { page.rows[it].record.id }) { i ->
        Record(page, page.rows[i], actions, form, onDelete)
    }
    item(key = "first") { FirstRecord(page, actions, form) }
}

/** +1 when the money of [kind] came into the account. */
private fun sign(kind: LoanStepKind, type: LoanType): Int {
    val isBack = kind == LoanStepKind.PAYMENT || kind == LoanStepKind.INTEREST
    return if (isBack == (type == LoanType.LEND)) 1 else -1
}

private fun LoanStepKind.nameRes(): Int = when (this) {
    LoanStepKind.PAYMENT -> R.string.k3_loan_record_pay
    LoanStepKind.INTEREST -> R.string.k3_loan_interest
    LoanStepKind.MORE -> R.string.k3_loan_record_more
    LoanStepKind.RETURN -> R.string.k3_loan_record_return
}

@Composable
private fun Record(
    page: LoanPage,
    row: LoanRow,
    actions: LoanActions,
    form: (UUID?, Boolean) -> Unit,
    onDelete: (UUID) -> Unit,
) {
    val record = row.record
    val note = record.note?.takeIf { it.isNotBlank() }
    val kind = stringResource(row.kind.nameRes())
    val sub = listOfNotNull(
        kind.takeIf { note != null },
        row.date?.let { dayText(it) },
        row.accountName,
    )
    val sign = sign(row.kind, page.loan.type)
    KitRow(
        title = note ?: kind,
        subtitle = sub.joinToString(", "),
        value = money(sign * (record.convertedAmount ?: record.amount), page.currency, KitSign.Both),
        subvalue = if (row.accountCurrency == page.currency) {
            null
        } else {
            money(sign * record.amount, row.accountCurrency, KitSign.Both)
        },
        actions = holdActions(
            account = record.accountId?.takeIf { row.accountName != null }?.let { it to row.accountName },
            actions = actions,
            onEdit = { form(record.id, false) },
            onDelete = { onDelete(record.id) },
        ),
        onClick = { form(record.id, false) },
    )
}

@Composable
private fun FirstRecord(page: LoanPage, actions: LoanActions, form: (UUID?, Boolean) -> Unit) {
    val account = page.account
    val sub = listOfNotNull(page.startDate?.let { dayText(it) }, account?.name)
    KitRow(
        title = stringResource(R.string.k3_loan_record_first),
        subtitle = sub.joinToString(", "),
        value = money(
            sign(LoanStepKind.MORE, page.loan.type) * page.loan.amount,
            page.currency,
            KitSign.Both,
        ),
        actions = holdActions(
            account = account?.let { it.id to it.name },
            actions = actions,
            onEdit = { form(null, true) },
            onDelete = null,
        ),
        onClick = { form(null, true) },
    )
}

@Composable
private fun holdActions(
    account: Pair<UUID, String?>?,
    actions: LoanActions,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
): List<HoldAction> {
    val edit = stringResource(R.string.k3_common_edit)
    val open = account?.let { stringResource(R.string.k3_common_open_item, it.second.orEmpty()) }
    val delete = stringResource(R.string.k3_common_delete)
    return buildList {
        add(HoldAction(edit, R.drawable.kit_edit, onClick = onEdit))
        if (account != null && open != null) {
            add(
                HoldAction(open, R.drawable.kit_card) {
                    actions.open(TransactionsScreen(accountId = account.first, categoryId = null))
                }
            )
        }
        if (onDelete != null) add(HoldAction(delete, R.drawable.kit_trash, onClick = onDelete))
    }
}

@Composable
private fun DeleteRecord(page: LoanPage, row: LoanRow, actions: LoanActions, onClose: () -> Unit) {
    val toast = rememberDeletedToast()
    val record = row.record
    LoanRecordDeletePopup(
        kind = row.kind,
        amount = money(record.convertedAmount ?: record.amount, page.currency),
        name = page.loan.name,
        account = row.accountName.takeIf { row.hasTransaction },
        onConfirm = {
            onClose()
            actions.save { LoanPageEvent.DeleteRecord(record.id, toast, it) }
        },
        onDismiss = onClose,
    )
}
