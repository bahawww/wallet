package com.ivy.budgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R
import com.ivy.ui.kit.frame.SheetLink
import com.ivy.ui.kit.input.CategorySheet
import com.ivy.ui.kit.input.ExtraCell
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.model.CategoryUi
import kotlinx.collections.immutable.ImmutableList
import java.util.UUID

/**
 * The categories of a budget (layar/satu-budget.md, "Kategori"): one of them, "Semua" = none,
 * or with "Beberapa" several. [onPick] gets them in the order of the user.
 */
@Composable
internal fun BudgetCategorySheet(
    categories: ImmutableList<CategoryUi>,
    selected: ImmutableList<UUID>,
    onPick: (List<UUID>) -> Unit,
    onMark: (List<UUID>) -> Unit,
    onNew: (isMany: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var isMany by rememberSaveable { mutableStateOf(selected.size > 1) }
    // "Satu aja" after "Beberapa" has no mark
    var wasMany by rememberSaveable { mutableStateOf(selected.size > 1) }
    val choice = if (isMany) {
        KitChoice.Many(selected.toSet(), onLeave = { onMark(it.filterNotNull()) }) { picked ->
            val known = categories.mapNotNull { it.id }.filter { it in picked }
            val kept = picked.filterNotNull().filterNot { it in known }
            if (picked.isEmpty()) onDismiss() else onPick(known + kept)
        }
    } else {
        KitChoice.One(
            selected = selected.singleOrNull(),
            hasSelection = !wasMany,
            onPick = { onPick(listOfNotNull(it)) },
        )
    }
    val all = ExtraCell(
        name = stringResource(R.string.k3_common_all),
        icon = R.drawable.kit_budget,
        selected = !wasMany && selected.isEmpty(),
        onClick = { onPick(emptyList()) },
    )
    val link = if (isMany) R.string.k3_budget_pick_one else R.string.k3_budget_pick_several
    // Another kind of choice starts from what is saved. The kit swaps the sheet in its place.
    key(isMany) {
        CategorySheet(
            categories = categories,
            choice = choice,
            onDismiss = onDismiss,
            allowsNone = false,
            first = all.takeUnless { isMany },
            onNew = { onNew(isMany) },
            action = {
                SheetLink(
                    text = stringResource(link),
                    onClick = {
                        isMany = !isMany
                        wasMany = true
                    },
                )
            },
        )
    }
}

/** The name that the categories give a budget. */
@Composable
internal fun autoNameOf(ids: ImmutableList<UUID>, categories: ImmutableList<CategoryUi>): String = autoName(
    categories = ids.mapNotNull { id -> categories.find { it.id == id }?.name },
    forAll = stringResource(R.string.k3_budget_all),
    many = stringResource(R.string.k3_budget_category_many_name),
)
