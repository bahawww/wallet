package com.ivy.attributions

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.navigation.IvyPreview
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.WalletScaffold
import kotlinx.collections.immutable.persistentListOf

@Composable
fun AttributionsScreenImpl(
    viewModel: AttributionsViewModel = screenScopedViewModel()
) {
    val uiState = viewModel.uiState()

    AttributionsUI(uiState = uiState)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AttributionsUI(
    uiState: AttributionsState
) {
    val nav = navigation()
    val browser = LocalUriHandler.current
    val sections = sections(uiState.attributionItems)

    WalletScaffold(
        title = stringResource(R.string.attributions),
        onBack = { nav.back() }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
        ) {
            item {
                Text(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    text = stringResource(R.string.based_on_ivy_wallet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            sections.forEach { (title, items) ->
                item { GroupTitle(title) }
                itemsIndexed(items) { index, attribution ->
                    GroupedListItem(
                        index = index,
                        count = items.size,
                        onClick = { attribution.link?.let(browser::openUri) },
                        supporting = attribution.link?.let { link ->
                            {
                                Text(
                                    text = link.removePrefix("https://"),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    ) {
                        Text(
                            text = attribution.name,
                            style = MaterialTheme.typography.bodyLargeEmphasized
                        )
                    }
                }
            }
        }
    }
}

private fun sections(
    items: List<AttributionItem>
): List<Pair<String, List<AttributionItem.Attribution>>> {
    val sections = mutableListOf<Pair<String, MutableList<AttributionItem.Attribution>>>()
    items.forEach { item ->
        when (item) {
            is AttributionItem.Divider -> sections.add(item.sectionName to mutableListOf())
            is AttributionItem.Attribution -> sections.lastOrNull()?.second?.add(item)
        }
    }
    return sections
}

@Preview
@Composable
private fun AttributionsUIPreview(isDark: Boolean = false) {
    val attributionItems = persistentListOf<AttributionItem>(
        AttributionItem.Divider(sectionName = stringResource(R.string.icons)),
        AttributionItem.Attribution(name = "iconsax", link = "https://iconsax.io"),
        AttributionItem.Attribution(
            name = "Material Symbols Google",
            link = "https://fonts.google.com/icons"
        ),
        AttributionItem.Attribution(
            name = "coolicons",
            link = "https://coolicons.cool"
        ),
        AttributionItem.Attribution(
            name = "Phosphor Icons (MIT License)",
            link = "https://phosphoricons.com"
        ),
    )

    IvyPreview(isDark) {
        AttributionsUI(uiState = AttributionsState(attributionItems))
    }
}

/** For screenshot testing */
@Composable
fun AttributionScreenUiTest(isDark: Boolean) {
    AttributionsUIPreview(isDark)
}