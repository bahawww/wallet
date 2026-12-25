package com.ivy.wallet.ui.theme.components

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.utils.toLowerCaseLocal
import com.ivy.ui.R
import java.util.concurrent.ConcurrentHashMap

private val SmallIconSize = 24.dp
private val MediumIconSize = 40.dp

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ItemIconMDefaultIcon(
    modifier: Modifier = Modifier,
    iconName: String?,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    @DrawableRes defaultIcon: Int
) {
    ItemIcon(
        modifier = modifier.size(MediumIconSize),
        iconName = iconName,
        defaultIcon = defaultIcon,
        tint = tint
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ItemIconSDefaultIcon(
    modifier: Modifier = Modifier,
    iconName: String?,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    @DrawableRes defaultIcon: Int
) {
    ItemIcon(
        modifier = modifier.size(SmallIconSize),
        iconName = iconName,
        defaultIcon = defaultIcon,
        tint = tint
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun ItemIconS(
    modifier: Modifier = Modifier,
    iconName: String?,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    Default: (@Composable () -> Unit)? = null
) {
    val iconId = getCustomIconId(LocalContext.current, iconName, size = "s")?.iconId
    if (iconId != null) {
        IconImage(
            modifier = modifier.size(SmallIconSize),
            iconId = iconId,
            tint = tint
        )
    } else {
        Default?.invoke()
    }
}

@Composable
private fun ItemIcon(
    modifier: Modifier,
    iconName: String?,
    @DrawableRes defaultIcon: Int,
    tint: Color
) {
    IconImage(
        modifier = modifier,
        iconId = getCustomIconIdS(iconName, defaultIcon),
        tint = tint
    )
}

@Composable
private fun IconImage(
    modifier: Modifier,
    @DrawableRes iconId: Int,
    tint: Color
) {
    Image(
        modifier = modifier,
        painter = painterResource(id = iconId),
        colorFilter = ColorFilter.tint(tint),
        contentScale = ContentScale.Fit,
        // Every caller shows or describes the name of the item
        contentDescription = null
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@DrawableRes
@Composable
fun getCustomIconIdS(
    iconName: String?,
    @DrawableRes defaultIcon: Int
): Int {
    val context = LocalContext.current
    return getCustomIconId(
        context = context,
        iconName = iconName,
        size = "s"
    )?.iconId ?: defaultIcon
}

/** The lookup of a resource by its name is slow, and the rows of a list repeat a few icons. */
private val customIcons = ConcurrentHashMap<String, IconInfo>()

/** Every icon is one vector for all sizes, so [size] doesn't change the result. */
@Suppress("UnusedParameter")
@Deprecated("Old design system. Use `:ivy-design` and Material3")
fun getCustomIconId(
    context: Context,
    iconName: String?,
    size: String,
): IconInfo? {
    if (iconName == null) return null
    return customIcons[iconName]
        ?: findIcon(context, iconName)?.also { customIcons[iconName] = it }
}

private fun findIcon(
    context: Context,
    iconName: String,
): IconInfo? {
    val name = iconName
        .replace(" ", "")
        .trim()
        .toLowerCaseLocal()

    return sequenceOf("ic_custom_$name", name)
        .map { context.resources.getIdentifier(it, "drawable", context.packageName) }
        .firstOrNull { it != 0 }
        ?.let(::IconInfo)
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
data class IconInfo(
    @DrawableRes
    val iconId: Int
)

@Preview
@Composable
private fun Preview_M() {
    IvyWalletComponentPreview {
        ItemIconMDefaultIcon(iconName = "document", defaultIcon = R.drawable.ic_custom_category)
    }
}

@Preview
@Composable
private fun Preview_S() {
    IvyWalletComponentPreview {
        ItemIconS(iconName = "fooddrink")
    }
}
