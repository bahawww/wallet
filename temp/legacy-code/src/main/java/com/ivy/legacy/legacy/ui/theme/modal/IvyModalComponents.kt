package com.ivy.wallet.ui.theme.modal

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ivy.design.l0_system.style
import com.ivy.ui.R
import com.ivy.ui.component.NeutralButton
import com.ivy.ui.component.NeutralIconButton
import com.ivy.ui.component.PrimaryButton

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ModalDynamicPrimaryAction(
    initialEmpty: Boolean,
    initialChanged: Boolean,

    testTagSave: String = "tag_save",
    testTagDelete: String = "tag_delete",

    onDelete: () -> Unit,
    dismiss: () -> Unit,
    onSave: () -> Unit
) {
    when {
        initialEmpty -> {
            ModalAdd(
                testTag = testTagSave
            ) {
                onSave()
                dismiss()
            }
        }
        else -> {
            if (!initialChanged) {
                NeutralButton(
                    modifier = Modifier.testTag(testTagDelete),
                    text = stringResource(R.string.delete),
                    contentColor = MaterialTheme.colorScheme.error,
                    onClick = {
                        onDelete()
                        dismiss()
                    }
                )
            } else {
                ModalSave(
                    modifier = Modifier.testTag(testTagSave)
                ) {
                    onSave()
                    dismiss()
                }
            }
        }
    }
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ModalSet(
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.set),
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    ModalCheck(
        modifier = modifier,
        label = label,
        enabled = enabled,
        onClick = onClick
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ModalCheck(
    modifier: Modifier = Modifier,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    ModalPositiveButton(
        modifier = modifier,
        text = label,
        enabled = enabled,
        onClick = onClick
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun <T> ModalAddSave(
    item: T,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    if (item != null) {
        ModalSave(
            enabled = enabled,
            onClick = onClick
        )
    } else {
        ModalAdd(
            enabled = enabled,
            onClick = onClick
        )
    }
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ModalSave(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    ModalPositiveButton(
        modifier = modifier,
        text = stringResource(R.string.save),
        enabled = enabled,
        onClick = onClick
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ModalAdd(
    enabled: Boolean = true,
    testTag: String = "modal_add",
    onClick: () -> Unit
) {
    ModalPositiveButton(
        modifier = Modifier.testTag(testTag),
        text = stringResource(R.string.add),
        enabled = enabled,
        onClick = onClick
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ModalNegativeButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    PrimaryButton(
        text = text,
        containerColor = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.onError,
        onClick = onClick,
        enabled = enabled
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ModalPositiveButton(
    modifier: Modifier = Modifier,
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    PrimaryButton(
        modifier = modifier,
        text = text,
        onClick = onClick,
        enabled = enabled
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ModalDelete(
    testTag: String = "modal_delete",
    onClick: () -> Unit
) {
    NeutralIconButton(modifier = Modifier.testTag(testTag), onClick = onClick) {
        Icon(
            painter = painterResource(R.drawable.ic_delete),
            contentDescription = stringResource(R.string.delete),
            tint = MaterialTheme.colorScheme.error
        )
    }
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ModalTitle(
    text: String
) {
    Text(
        modifier = Modifier.padding(horizontal = 20.dp),
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
    )
}
