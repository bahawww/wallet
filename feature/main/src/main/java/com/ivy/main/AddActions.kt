package com.ivy.main

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.TemplatesScreen
import com.ivy.ui.motion.fadingBlur
import java.util.UUID

val AddButtonSize: Dp = 64.dp

/** Below the add button and the tabs. */
val AddMargin: Dp = 14.dp

@Stable
class AddMenuState {
    var expanded by mutableStateOf(false)
}

@Immutable
class AddActions(
    val expense: () -> Unit,
    val income: () -> Unit,
    val transfer: () -> Unit,
    val plannedPayment: () -> Unit,
    /** Null while there is no template. */
    val fromTemplate: (() -> Unit)?,
)

/** What the add menu opens. A new transaction starts in the account or the category of the screen. */
@Composable
fun rememberAddActions(
    navigation: Navigation,
    accountId: UUID? = null,
    categoryId: UUID? = null,
    hasTemplates: Boolean = false,
): AddActions = remember(navigation, accountId, categoryId, hasTemplates) {
    fun add(type: TransactionType) = {
        navigation.navigateTo(
            EditTransactionScreen(
                initialTransactionId = null,
                type = type,
                accountId = accountId,
                categoryId = categoryId
            )
        )
    }
    AddActions(
        expense = add(TransactionType.EXPENSE),
        income = add(TransactionType.INCOME),
        transfer = add(TransactionType.TRANSFER),
        plannedPayment = {
            navigation.navigateTo(
                EditPlannedScreen(
                    type = TransactionType.EXPENSE,
                    plannedPaymentRuleId = null,
                    accountId = accountId,
                    categoryId = categoryId
                )
            )
        },
        fromTemplate = if (hasTemplates) {
            { navigation.navigateTo(TemplatesScreen) }
        } else {
            null
        }
    )
}

/** Covers the content and, from Android 12, blurs it while the add menu is open. */
@Suppress("ModifierComposable")
@Composable
fun Modifier.behindAddMenu(state: AddMenuState): Modifier {
    val progress: State<Float> = animateFloatAsState(
        targetValue = if (state.expanded) 1f else 0f,
        animationSpec = tween(VeilMillis),
        label = "Behind the add menu"
    )
    val background = MaterialTheme.colorScheme.surface
    return this
        .drawWithContent {
            drawContent()
            drawRect(background, alpha = VeilAlpha * progress.value)
        }
        .fadingBlur({ progress.value }, background = background, radius = VeilBlur)
}

private const val VeilMillis = 250
private const val VeilAlpha = 0.55f
private val VeilBlur = 18.dp
