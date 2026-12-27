package com.ivy.ui.kit.input

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R
import com.ivy.ui.kit.KitIcon
import com.ivy.ui.kit.KitIconGroups
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.TagUi
import java.util.UUID

/** [One]: a tap picks, [Many] has "Pakai"; the page then stops composing the sheet. In CategorySheet null is "Tanpa kategori". */
sealed interface KitChoice {
    class One(val selected: UUID?, val hasSelection: Boolean = true, val onPick: (UUID?) -> Unit) : KitChoice
    class Many(val selected: Set<UUID?>, val onUse: (Set<UUID?>) -> Unit) : KitChoice
}

/** A first cell that is no category: "Semua" of a budget. */
class ExtraCell(val name: String, @DrawableRes val icon: Int, val selected: Boolean, val onClick: () -> Unit)

/** [categories] are already of the type and in the order of the user. [onNew] and [onEdit] (hold) open the page of a category; it comes back with `takeResult`. */
@Composable
fun CategorySheet(
    categories: List<CategoryUi>,
    choice: KitChoice,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.k3_common_category),
    allowsNone: Boolean = true,
    first: ExtraCell? = null,
    onNew: (() -> Unit)? = null,
    onEdit: ((UUID) -> Unit)? = null,
    action: @Composable RowScope.() -> Unit = {},
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04 CategorySheet") }
}

/** Rows. The cards of a new transaction are AccountCardSheet of that screen. */
@Composable
fun AccountSheet(
    accounts: List<AccountUi>,
    choice: KitChoice,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.k3_common_account),
    exclude: Set<UUID> = emptySet(),
    onNew: (() -> Unit)? = null,
    onEdit: ((UUID) -> Unit)? = null,
    action: @Composable RowScope.() -> Unit = {},
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04 AccountSheet") }
}

/** [onSave] gets the tags and what is still in the field, null = nothing. [onRename] to a name that exists joins the two. */
@Composable
fun TagSheet(
    tags: List<TagUi>,
    selected: Set<UUID>,
    onSave: (selected: Set<UUID>, newName: String?) -> Unit,
    onCreate: (String) -> Unit,
    onRename: (UUID, String) -> Unit,
    onDelete: (UUID) -> Unit,
    onDismiss: () -> Unit,
    isEditing: Boolean = false,
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04 TagSheet") }
}

/** [selected] = the saved value. [query] for a snapshot. */
@Composable
fun IconSheet(
    selected: String?,
    onPick: (KitIcon) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.k3_common_icon),
    query: String = "",
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04 IconSheet") }
}

/** The strip of the 17 groups. On the page of a category it sticks below the bar. */
@Composable
fun IconGroupStrip(current: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    TODO("04 IconSheet")
}

/** Lazy items of [iconGroups] before the title of [group]: a title and one item for each row of 6. */
fun iconGroupStart(group: Int): Int = KitIconGroups.take(
    group
).sumOf { 1 + (it.icons.size + IconsInRow - 1) / IconsInRow }

/** The group of lazy item [item], counted from the first one of [iconGroups]. */
fun iconGroupAt(item: Int): Int = KitIconGroups.indices.last { it == 0 || iconGroupStart(it) <= item }

private const val IconsInRow = 6

/** The groups themselves on a page: for each group one item for the title and one for each row of 6. */
fun LazyListScope.iconGroups(selected: String?, onPick: (KitIcon) -> Unit) {
    TODO("04 IconSheet")
}
