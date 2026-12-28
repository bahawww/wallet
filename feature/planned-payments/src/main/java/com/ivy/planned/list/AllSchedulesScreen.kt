package com.ivy.planned.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditPlannedScreen
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.intervalName
import com.ivy.ui.kit.kitBillDay
import kotlinx.collections.immutable.persistentListOf
import java.util.UUID

/** As wide as the number while it loads. */
private const val LoadingAverage = "1.417.667"
private const val LoadingCount = 6

private val EmptyTop = 24.dp
private val PopupTile = 60.dp
private val HeaderTop = 30.dp
private val HeaderBottom = 6.dp
private val HeaderHeight = 32.dp
private val TitleRadius = 8.dp

/** "Semua jadwal". [askedToDelete] = the popup is open for that rule from the start. */
@Composable
internal fun SemuaJadwalUi(
    state: AllSchedulesState,
    onEvent: (AllSchedulesEvent) -> Unit,
    modifier: Modifier = Modifier,
    askedToDelete: UUID? = null,
) {
    var deleting by remember { mutableStateOf(askedToDelete) }
    val schedules = state.schedules
    val deleted = writeToast(stringResource(R.string.k3_common_deleted))

    KitPage(
        bar = {
            KitBar(
                title = stringResource(R.string.k3_schedules_title),
                onBack = { onEvent(AllSchedulesEvent.Back) },
                mini = schedules?.let { money(it.average, LocalBaseCurrency.current) },
            )
        },
        modifier = modifier,
    ) {
        item(key = "average") {
            BigNumber(
                value = schedules?.average,
                label = stringResource(R.string.k3_schedules_average),
                loadingText = LoadingAverage,
            )
        }
        if (schedules == null) {
            item(key = "loading") { LoadingSchedules() }
        } else {
            groups(schedules, onEvent) { deleting = it }
        }
    }

    val asked = schedules?.stopped?.firstOrNull { it.bill.ruleId == deleting }
    if (asked != null) {
        DeletePopup(
            schedule = asked,
            onDelete = {
                deleting = null
                asked.bill.ruleId?.let { onEvent(AllSchedulesEvent.Delete(it, deleted)) }
            },
            onDismiss = { deleting = null },
        )
    }
}

private fun LazyListScope.groups(
    schedules: AllSchedules,
    onEvent: (AllSchedulesEvent) -> Unit,
    onDelete: (UUID?) -> Unit,
) {
    val isEmpty = schedules.expenses.isEmpty() && schedules.incomes.isEmpty() && schedules.stopped.isEmpty()
    if (isEmpty) {
        item(key = "empty") {
            KitRow(
                title = stringResource(R.string.k3_common_add_subscription),
                modifier = Modifier.padding(top = EmptyTop),
                tile = { PlainTile(R.drawable.kit_plus) },
                onClick = {
                    val add = EditPlannedScreen(plannedPaymentRuleId = null, type = TransactionType.EXPENSE)
                    onEvent(AllSchedulesEvent.Open(add))
                },
            )
        }
    }
    running("expense", R.string.k3_common_expense, schedules.expenses, onEvent)
    running("income", R.string.k3_common_income, schedules.incomes, onEvent)
    if (schedules.stopped.isEmpty()) return
    title("stopped", R.string.k3_schedules_stopped)
    items(schedules.stopped, key = { "stopped-${it.bill.id}" }, contentType = { "stopped" }) { schedule ->
        val open = { onEvent(AllSchedulesEvent.Open(schedule.bill.screen())) }
        val edit = stringResource(R.string.k3_common_edit)
        val delete = stringResource(R.string.k3_common_delete)
        ScheduleRow(
            bill = schedule.bill,
            subtitle = intervalName(schedule.bill.every),
            onClick = open,
            actions = persistentListOf(
                HoldAction(edit, R.drawable.kit_edit, onClick = open),
                HoldAction(delete, R.drawable.kit_trash, isApart = true) { onDelete(schedule.bill.ruleId) },
            ),
        )
    }
}

private fun LazyListScope.title(key: String, name: Int) {
    item(key = key, contentType = "header") { DayHeader(stringResource(name)) }
}

private fun LazyListScope.running(
    key: String,
    name: Int,
    schedules: List<ScheduleUi>,
    onEvent: (AllSchedulesEvent) -> Unit,
) {
    if (schedules.isEmpty()) return
    title(key, name)
    items(schedules, key = { "$key-${it.bill.id}" }, contentType = { "schedule" }) { schedule ->
        ScheduleRow(
            bill = schedule.bill,
            subtitle = if (schedule.isLate) late(schedule) else billDate(schedule.bill),
            onClick = { onEvent(AllSchedulesEvent.Open(schedule.bill.screen())) },
        )
    }
}

/** "Telat, 20 Des", without the cycle. */
@Composable
private fun late(schedule: ScheduleUi): String = stringResource(
    R.string.k3_schedules_overdue,
    kitBillDay(schedule.bill.due, kitNow().toLocalDate(), kitLocale(), weekday = false),
)

@Composable
private fun DeletePopup(schedule: ScheduleUi, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val bill = schedule.bill
    val title = if (bill.isIncome) R.string.k3_schedules_delete_title_income else R.string.k3_schedules_delete_title
    val text = if (bill.isIncome) R.string.k3_sub_stop_text_income else R.string.k3_schedules_delete_text
    val tile = billTile(bill)
    ConfirmPopup(
        title = stringResource(title, billName(bill)),
        confirm = stringResource(R.string.k3_common_delete),
        onConfirm = onDelete,
        onDismiss = onDismiss,
        text = if (schedule.hasPaid) stringResource(text) else null,
        item = { KitTile(tile, size = PopupTile) },
    )
}

/** The title of the first group and its rows. */
@Composable
private fun LoadingSchedules() {
    val size = rememberTextMeasurer().measure(stringResource(R.string.k3_common_expense), Kit.type.section).size
    val density = LocalDensity.current
    Skeleton {
        Box(
            Modifier
                .padding(top = HeaderTop, bottom = HeaderBottom)
                .height(HeaderHeight),
            contentAlignment = Alignment.CenterStart,
        ) {
            with(density) { SkeletonBox(size.width.toDp(), size.height.toDp(), radius = TitleRadius) }
        }
        SkeletonRows(LoadingCount)
    }
}
