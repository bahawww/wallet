package com.ivy.legacy.ui.component.tags

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.data.repository.mapper.TagMapper.Companion.createNewTagId
import com.ivy.legacy.ui.SearchInput
import com.ivy.legacy.utils.hideKeyboard
import com.ivy.legacy.utils.onScreenStart
import com.ivy.legacy.utils.selectEndTextFieldValue
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.components.EditableFilterChip
import com.ivy.wallet.ui.theme.components.WrapContentRow
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalPositiveButton
import com.ivy.wallet.ui.theme.modal.ModalTitle
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList

@ExperimentalFoundationApi
@Suppress("ParameterNaming")
@Composable
fun BoxWithConstraintsScope.ShowTagModal(
    onDismiss: () -> Unit,
    allTagList: ImmutableList<Tag>,
    selectedTagList: ImmutableList<TagId>,
    onTagAdd: (String) -> Unit,
    onTagEdit: (oldTag: Tag, newTag: Tag) -> Unit,
    onTagDelete: (Tag) -> Unit,
    onTagSelected: (Tag) -> Unit,
    onTagDeSelected: (Tag) -> Unit,
    @Suppress("UNUSED_PARAMETER") modifier: Modifier = Modifier,
    id: UUID = UUID.randomUUID(),
    visible: Boolean = false,
    selectOnlyMode: Boolean = false,
    onTagSearch: (String) -> Unit
) {
    var showTagAddModal by remember {
        mutableStateOf(false)
    }

    var deleteTagModalVisible by remember {
        mutableStateOf(false)
    }

    var selectedTag by remember {
        mutableStateOf<Tag?>(null)
    }

    var selectedTagId by remember(selectedTag) {
        mutableStateOf(selectedTag?.id ?: createNewTagId())
    }

    var searchQueryTextFieldValue by remember(visible) {
        mutableStateOf(selectEndTextFieldValue(""))
    }

    val close = {
        // The next opening starts with an empty search, so the list must not stay filtered
        if (searchQueryTextFieldValue.text.isNotEmpty()) onTagSearch("")
        onDismiss()
    }

    IvyModal(
        visible = visible,
        dismiss = close,
        PrimaryAction = {
            ModalPositiveButton(
                onClick = close,
                text = stringResource(R.string.done),
                iconStart = R.drawable.ic_check
            )
        }
    ) {
        HideKeyboard()

        ModalTitle(text = stringResource(R.string.tags))

        Spacer(Modifier.height(16.dp))

        SearchInput(
            searchQueryTextFieldValue = searchQueryTextFieldValue,
            hint = stringResource(id = R.string.search_tags),
            focus = false,
            onSetSearchQueryTextField = {
                searchQueryTextFieldValue = it
                onTagSearch(it.text)
            }
        )

        Spacer(Modifier.height(16.dp))

        TagList(
            transactionTags = allTagList,
            selectedTagList = selectedTagList,
            selectOnlyMode = selectOnlyMode,
            onAddNewTag = {
                showTagAddModal = true
            },
            onTagSelected = {
                onTagSelected(it)
            },
            onTagDeSelected = {
                onTagDeSelected(it)
            },
            onTagLongClick = {
                if (!selectOnlyMode) {
                    selectedTag = it
                    showTagAddModal = true
                }
            }
        )
    }

    val view = LocalView.current

    AddOrEditTagModal(
        id = selectedTagId,
        initialTag = selectedTag,
        visible = showTagAddModal,
        onDismiss = {
            showTagAddModal = false
            selectedTag = null
            selectedTagId = createNewTagId()
        },
        onTagAdd = {
            onTagAdd(it)
            selectedTag = null
            selectedTagId = createNewTagId()
        },
        onTagDelete = {
            deleteTagModalVisible = true
            hideKeyboard(view)
        },
        onTagEdit = { oldTag, newTag ->
            onTagEdit(oldTag, newTag)
        }
    )

    DeleteModal(
        visible = deleteTagModalVisible,
        title = stringResource(R.string.confirm_deletion),
        description = stringResource(R.string.delete_tag_question, selectedTag?.name?.value.orEmpty()),
        dismiss = { deleteTagModalVisible = false }
    ) {
        if (selectedTag != null) {
            deleteTagModalVisible = false
            onTagDelete(selectedTag!!)
            showTagAddModal = false
            selectedTag = null
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Suppress("ParameterNaming")
@Composable
private fun ColumnScope.TagList(
    transactionTags: ImmutableList<Tag>,
    onAddNewTag: () -> Unit,
    selectedTagList: ImmutableList<TagId>,
    selectOnlyMode: Boolean,
    onTagSelected: (Tag) -> Unit = {},
    onTagDeSelected: (Tag) -> Unit = {},
    onTagLongClick: (Tag) -> Unit = {}
) {
    val tagListWithAddNewTag: List<Any> by remember(transactionTags) {
        if (selectOnlyMode) {
            mutableStateOf(transactionTags)
        } else {
            mutableStateOf(listOf(AddNewTag()) + transactionTags)
        }
    }

    WrapContentRow(
        modifier = Modifier
            .padding(horizontal = 24.dp),
        horizontalMarginBetweenItems = 8.dp,
        verticalMarginBetweenRows = 0.dp,
        items = tagListWithAddNewTag
    ) {
        when (it) {
            is Tag -> {
                ExistingTag(
                    tag = it,
                    selected = selectedTagList.contains(it.id),
                    onClick = { onTagSelected(it) },
                    onLongClick = { onTagLongClick(it) },
                    onDeselect = {
                        onTagDeSelected(it)
                    }
                )
            }

            is AddNewTag -> {
                AddNewTagButton(onClick = onAddNewTag)
            }
        }
    }
}

@ExperimentalFoundationApi
@Composable
private fun ExistingTag(
    tag: Tag,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeselect: () -> Unit,
) {
    EditableFilterChip(
        modifier = Modifier.testTag("choose_category_button"),
        label = "#${tag.name.value}",
        selected = selected,
        onClick = {
            if (selected) onDeselect() else onClick()
        },
        onLongClick = onLongClick
    )
}

@Composable
private fun HideKeyboard() {
    val view = LocalView.current
    onScreenStart { hideKeyboard(view) }
}

@Composable
private fun AddNewTagButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    AssistChip(
        modifier = modifier,
        onClick = onClick,
        label = {
            Text(text = stringResource(R.string.add_new))
        },
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_plus),
                contentDescription = null
            )
        }
    )
}

private class AddNewTag
