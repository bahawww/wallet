package com.ivy.wallet.ui.theme.modal.edit

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.ivy.design.system.OnUserColor
import com.ivy.design.system.userColor
import com.ivy.legacy.utils.FocusOnStart
import com.ivy.legacy.utils.hideKeyboard
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.components.IvyOutlinedTextField
import com.ivy.wallet.ui.theme.components.ItemIconMDefaultIcon

/** How the account or the category will look, and its name. */
@Composable
internal fun ItemPreviewAndName(
    hint: String,
    @DrawableRes defaultIcon: Int,
    color: Color,
    shape: Shape,
    icon: String?,
    autoFocusKeyboard: Boolean,
    name: TextFieldValue,
    onNameChange: (TextFieldValue) -> Unit,
    onIconClick: () -> Unit
) {
    val nameFocus = remember { FocusRequester() }
    val view = LocalView.current
    val chooseIconLabel = stringResource(R.string.choose_icon)

    FocusOnStart(nameFocus, enabled = autoFocusKeyboard)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .padding(top = 16.dp, bottom = 8.dp)
                .size(96.dp)
                .clip(shape)
                .background(userColor(color))
                .clickable(role = Role.Button, onClick = onIconClick)
                .semantics { contentDescription = chooseIconLabel }
                .testTag("modal_item_icon"),
            contentAlignment = Alignment.Center
        ) {
            ItemIconMDefaultIcon(
                iconName = icon,
                defaultIcon = defaultIcon,
                tint = OnUserColor
            )
        }

        IvyOutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .focusRequester(nameFocus),
            value = name,
            hint = hint,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    hideKeyboard(view)
                }
            ),
            onValueChanged = onNameChange
        )
    }
}

/** Keeps the last data of a sheet, so its content does not reset while the sheet closes. */
@Composable
internal fun <T : Any> rememberLastShown(data: T?): T? {
    val holder = remember { LastShown(data) }
    if (data != null) holder.data = data
    return holder.data
}

private class LastShown<T>(var data: T?)
