package com.ivy.onboarding.steps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Category
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.utils.toLowerCaseLocal
import com.ivy.navigation.navigation
import com.ivy.onboarding.components.NextOrSkipButton
import com.ivy.onboarding.components.OnboardingFrame
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.OptionChip
import com.ivy.ui.component.QuickChip
import com.ivy.wallet.domain.deprecated.logic.model.CreateCategoryData
import com.ivy.wallet.ui.theme.modal.edit.CategoryModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModalData

@Composable
fun BoxWithConstraintsScope.OnboardingCategories(
    suggestions: List<CreateCategoryData>,
    categories: List<Category>,

    onCreateCategory: (CreateCategoryData) -> Unit = { },
    onEditCategory: (Category) -> Unit = { _ -> },

    onSkip: () -> Unit = {},
    onDoneClick: () -> Unit = {}
) {
    var categoryModalData: CategoryModalData? by remember { mutableStateOf(null) }
    var selectedNames by rememberSaveable { mutableStateOf(listOf<String>()) }

    val existingNames = categories.map { it.name.value.toLowerCaseLocal() }
    val available = suggestions.filter { it.name.toLowerCaseLocal() !in existingNames }
    val selected = available.filter { it.name in selectedNames }

    val nav = navigation()
    OnboardingFrame(
        title = stringResource(R.string.add_categories),
        step = 4,
        onBack = { nav.onBackPressed() },
        bottomAction = {
            NextOrSkipButton(
                nextText = stringResource(R.string.finish),
                count = categories.size + selected.size,
                onNext = {
                    selected.forEach(onCreateCategory)
                    onDoneClick()
                },
                onSkip = onSkip
            )
        }
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = GroupedListArrangement
        ) {
            itemsIndexed(categories, key = { _, it -> it.id.value }) { index, category ->
                CategoryItem(
                    index = index,
                    count = categories.size,
                    category = category
                ) {
                    categoryModalData = CategoryModalData(
                        category = category,
                        autoFocusKeyboard = false
                    )
                }
            }

            if (categories.isNotEmpty()) {
                item {
                    GroupTitle(text = stringResource(R.string.suggestions))
                }
            }

            item {
                SuggestionChips(
                    suggestions = available,
                    selected = selected,
                    onToggle = { suggestion ->
                        selectedNames = if (suggestion in selected) {
                            selectedNames - suggestion.name
                        } else {
                            selectedNames + suggestion.name
                        }
                    },
                    onAddNew = {
                        categoryModalData = CategoryModalData(category = null)
                    }
                )
            }
        }
    }

    CategoryModal(
        modal = categoryModalData,
        onCreateCategory = onCreateCategory,
        onEditCategory = onEditCategory,
        dismiss = {
            categoryModalData = null
        }
    )
}

@Composable
internal fun SuggestionChips(
    suggestions: List<CreateCategoryData>,
    selected: List<CreateCategoryData>,
    onToggle: (CreateCategoryData) -> Unit,
    onAddNew: () -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        suggestions.forEach { suggestion ->
            OptionChip(
                modifier = Modifier.heightIn(min = 48.dp),
                text = suggestion.name,
                isSelected = suggestion in selected,
                onClick = { onToggle(suggestion) },
                icon = { CategoryIcon(iconName = suggestion.icon, size = 28.dp) }
            )
        }
        QuickChip(
            modifier = Modifier.heightIn(min = 48.dp),
            text = stringResource(R.string.add_new),
            onClick = onAddNew,
            icon = {
                Icon(
                    modifier = Modifier.size(20.dp),
                    painter = painterResource(R.drawable.ic_plus),
                    contentDescription = null
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CategoryItem(
    index: Int,
    count: Int,
    category: Category,
    onClick: () -> Unit
) {
    GroupedListItem(
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            CategoryIcon(iconName = category.icon?.id)
        },
        trailing = {
            Icon(
                painter = painterResource(R.drawable.ic_edit),
                contentDescription = stringResource(R.string.edit)
            )
        }
    ) {
        Text(
            text = category.name.value,
            style = MaterialTheme.typography.bodyLargeEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview
@Composable
private fun Preview_Categories() {
    IvyWalletPreview {
        OnboardingCategories(
            suggestions = listOf(
                CreateCategoryData(
                    name = "Food & Drinks",
                    color = MaterialTheme.colorScheme.primary,
                    icon = "fooddrink"
                ),
                CreateCategoryData(
                    name = "Bills & Fees",
                    color = MaterialTheme.colorScheme.error,
                    icon = "bills"
                ),
            ),
            categories = listOf()
        )
    }
}
