package com.ivy.templates

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.domain.usecase.template.Template
import com.ivy.ui.R
import androidx.compose.foundation.layout.Spacer
import com.ivy.ui.kit.frame.LocalIsHeldRow
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.kitTap
import kotlinx.collections.immutable.ImmutableList

private val RowHeight = 62.dp
private val Touch = 48.dp
private val Circle = 36.dp
private val PlusSize = 18.dp
private val PastSide = 6.dp
private const val PressedScale = .92f
private const val PressMillis = 200

@Composable
internal fun TemplateRow(
    template: Template,
    actions: ImmutableList<HoldAction>,
    onRecord: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = template.displayName()
    val record = HoldAction(
        label = stringResource(R.string.k3_template_record_a11y, name),
        icon = R.drawable.kit_plus,
        isSpoken = true,
        onClick = onRecord,
    )
    KitRow(
        title = name,
        subtitle = templateWords(template),
        modifier = modifier,
        tile = { KitTile(template.tile()) },
        minHeight = RowHeight,
        actions = listOf(record) + actions,
        end = {
            if (LocalIsHeldRow.current) {
                Spacer(Modifier.size(Touch - PastSide, Circle))
            } else {
                RecordButton(name, onRecord)
            }
        },
        onClick = onClick
    )
}

/** "28.000, GoPay": the amount stands out, a template without one has only its account. */
@Composable
private fun templateWords(template: Template): AnnotatedString {
    val entity = template.entity
    val from = template.account
    val to = template.toAccount
    val currency = from?.asset?.code ?: LocalBaseCurrency.current
    val isTransfer = entity.type == TransactionType.TRANSFER
    val isIncome = entity.type == TransactionType.INCOME
    val sign = if (isIncome) KitSign.Both else KitSign.None
    var amount = money(entity.amount, currency, sign, isIncome)
    val received = entity.toAmount
    val arrivesIn = to?.asset?.code?.takeIf { isTransfer && from != null && from.asset != to.asset }
    if (arrivesIn != null && received != null) {
        amount = stringResource(R.string.k3_common_becomes, amount, money(received, arrivesIn, KitSign.None))
    }
    val route = if (isTransfer && from != null && to != null) {
        stringResource(R.string.k3_common_route, from.name.value, to.name.value)
    } else {
        from?.name?.value?.takeUnless { isTransfer }
    }
    val account = route ?: stringResource(R.string.k3_common_account_deleted)
    val strong = SpanStyle(color = Kit.colors.on, fontFeatureSettings = "tnum")
    return buildAnnotatedString {
        if (entity.amount != 0.0) {
            withStyle(strong) { append(amount) }
            append(", ")
        }
        append(account)
    }
}

/** 48 to touch, a circle of 36 that ends at the side of the page, the touch area 6 past it. */
@Composable
private fun RecordButton(name: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (isPressed) PressedScale else 1f,
        kitTap(PressMillis),
        label = "record"
    )
    val label = stringResource(R.string.k3_template_record_a11y, name)
    Box(
        Modifier
            .layout { measurable, constraints ->
                val button = measurable.measure(constraints)
                // As high as the circle, so the button does not make the row taller
                val height = Circle.roundToPx()
                layout(button.width - PastSide.roundToPx(), height) {
                    button.place(0, (height - button.height) / 2)
                }
            }
            .size(Touch)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(Circle)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .background(if (isPressed) Kit.colors.sel else Kit.colors.sf, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.kit_plus),
                contentDescription = label,
                modifier = Modifier.size(PlusSize),
                colorFilter = ColorFilter.tint(Kit.colors.on)
            )
        }
    }
}
