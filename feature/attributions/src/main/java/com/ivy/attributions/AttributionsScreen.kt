package com.ivy.attributions

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import kotlinx.collections.immutable.ImmutableList

private val RowMinHeight = 56.dp
private val FirstHeaderTop = 8.dp

@Composable
fun AttributionsScreenImpl() {
    val viewModel: AttributionsViewModel = screenScopedViewModel()
    val nav = navigation()
    val uriHandler = LocalUriHandler.current
    val overlay = LocalKitOverlay.current
    val noBrowser = stringResource(R.string.k3_about_no_browser)
    AttributionsUi(
        items = viewModel.uiState().attributionItems,
        onBack = { nav.back() },
        onOpen = { link ->
            try {
                uriHandler.openUri(link)
            } catch (_: IllegalArgumentException) {
                overlay.show(KitToast(noBrowser, isError = true))
            }
        },
    )
}

@Composable
internal fun AttributionsUi(
    items: ImmutableList<AttributionItem>,
    onBack: () -> Unit,
    onOpen: (link: String) -> Unit,
) {
    KitPage(bar = { KitBar(title = stringResource(R.string.k3_common_licenses), onBack = onBack) }) {
        var groupLicense: String? = null
        items.forEachIndexed { index, item ->
            when (item) {
                is AttributionItem.Divider -> {
                    groupLicense = item.license
                    item {
                        val title = stringResource(item.sectionName)
                        if (index == 0) {
                            DayHeader(title, value = item.license, top = FirstHeaderTop)
                        } else {
                            DayHeader(title, value = item.license)
                        }
                    }
                }

                is AttributionItem.Attribution -> {
                    val spoken = item.license ?: groupLicense.orEmpty()
                    item { LicenseRow(item, spoken, onOpen) }
                }
            }
        }
    }
}

@Composable
private fun LicenseRow(
    item: AttributionItem.Attribution,
    spokenLicense: String,
    onOpen: (link: String) -> Unit,
) {
    val description = stringResource(R.string.k3_license_a11y, item.name, spokenLicense)
    KitRow(
        title = item.name,
        modifier = Modifier.semantics { contentDescription = description },
        value = item.license,
        minHeight = RowMinHeight,
        isValueQuiet = true,
        onClick = { onOpen(item.link) },
    )
}
