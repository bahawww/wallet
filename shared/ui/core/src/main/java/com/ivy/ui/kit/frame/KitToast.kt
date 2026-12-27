package com.ivy.ui.kit.frame

import androidx.compose.runtime.Immutable

/**
 * `LocalKitOverlay.current.show(KitToast("Udah dihapus", undo) { ... })`. With an [action] it stays until it is used.
 * Up to two lines. [onAction] may run after the page and its ViewModel are gone: call a use case in the scope of the app (`UndoUseCase.launch(token)`), not the ViewModel.
 */
@Immutable
class KitToast(
    val text: String,
    val action: String? = null,
    val isError: Boolean = false,
    val onAction: () -> Unit = {},
)
