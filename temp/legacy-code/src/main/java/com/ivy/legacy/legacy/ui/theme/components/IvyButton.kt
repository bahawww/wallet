package com.ivy.wallet.ui.theme.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.design.system.contentColorOn
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.ui.R

/** A filled Material 3 button with optional icons from drawable resources. */
@Composable
fun IvyButton(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = contentColorFor(containerColor).takeOrElse { contentColorOn(containerColor) },
    @DrawableRes iconStart: Int? = null,
    @DrawableRes iconEnd: Int? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        modifier = modifier,
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = if (iconStart != null) {
            ButtonDefaults.ButtonWithIconContentPadding
        } else {
            ButtonDefaults.ContentPadding
        },
    ) {
        if (iconStart != null) {
            ButtonIcon(iconStart)
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        }
        Text(text = text, maxLines = 1)
        if (iconEnd != null) {
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            ButtonIcon(iconEnd)
        }
    }
}

@Composable
private fun ButtonIcon(@DrawableRes icon: Int) {
    Icon(
        modifier = Modifier.size(ButtonDefaults.IconSize),
        painter = painterResource(icon),
        contentDescription = null,
    )
}

@Preview
@Composable
private fun PreviewIvyButton() {
    IvyWalletComponentPreview {
        IvyButton(text = "Add new", iconStart = R.drawable.ic_plus, onClick = {})
    }
}
