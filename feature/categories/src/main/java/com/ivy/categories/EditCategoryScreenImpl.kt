package com.ivy.categories

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.ivy.navigation.EditCategoryScreen
import com.ivy.navigation.Picked
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.kit.component.LocalDraftCurrent
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay

@Composable
fun EditCategoryScreenImpl(screen: EditCategoryScreen) {
    val viewModel: EditCategoryViewModel = screenScopedViewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    val overlay = LocalKitOverlay.current
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.onEvent(EditCategoryEvent.Start(screen.categoryId, screen.type))
    }
    LaunchedEffect(state.done) {
        when (val done = state.done) {
            is EditCategoryDone.Saved -> {
                overlay.show(KitToast(context.getString(R.string.k3_common_saved)))
                nav.back(Picked.Category(done.id.value))
            }

            is EditCategoryDone.Exists -> {
                overlay.show(KitToast(context.getString(R.string.k3_category_exists, done.name)))
                when {
                    // The form of an existing category stays, its name in focus
                    screen.categoryId != null -> Unit
                    // Opened by Categories: to the one that is there
                    screen.name != null -> nav.backTo(TransactionsScreen(categoryId = done.id.value))
                    else -> nav.back(Picked.Category(done.id.value))
                }
            }

            is EditCategoryDone.Deleted -> {
                val category = done.category
                overlay.show(
                    KitToast(
                        context.getString(R.string.k3_common_deleted),
                        context.getString(R.string.k3_common_undo),
                    ) { viewModel.restore(category) }
                )
                // Its page has nothing to show any more
                nav.forget { it is TransactionsScreen && it.categoryId == category.id.value }
                nav.back()
            }

            null -> Unit
        }
    }
    CompositionLocalProvider(LocalDraftCurrent provides (nav.currentScreen == screen)) {
        EditCategoryPage(
            state = state,
            isNew = screen.categoryId == null,
            startName = screen.name.orEmpty(),
            onEvent = viewModel::onEvent,
            onBack = { nav.back() },
        )
    }
}
