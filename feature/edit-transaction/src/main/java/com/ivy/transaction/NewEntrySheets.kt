package com.ivy.transaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.data.model.TagId
import com.ivy.domain.usecase.template.Template
import com.ivy.legacy.ui.kit.categoryTile
import com.ivy.legacy.ui.kit.rememberAccountFace
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.legacy.ui.kit.toUi
import com.ivy.navigation.EditCategoryScreen
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitButtonKind
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.AmountShortcut
import com.ivy.ui.kit.input.CategorySheet
import com.ivy.ui.kit.input.DateTimeSheet
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.input.TagSheet
import com.ivy.ui.kit.input.TextSheet
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.TileUi
import java.time.ZoneId
import kotlinx.collections.immutable.toImmutableList

private const val RateDecimals = 4
private const val Rupiah = "IDR"
private val QuickFees = listOf(2_500.0, 6_500.0)
private const val SheetCard = 36
private const val SheetCardPerFont = 20
private val CardGap = 14.dp
private val SomeoneGap = 10.dp
private val SomeoneBottom = 12.dp

/** The sheets of the form. The keypads of the fee and the rate keep a draft while their sheet is closed. */
@Composable
internal fun NewEntrySheets(
    state: EditTransactionViewState,
    type: TransactionType,
    actions: NewEntryActions,
) {
    val fee = rememberKitEntry(state.fee, value = state.fee ?: 0.0, currency = state.currency, replaces = true)
    val quote = actions.numbers.quote
    val rate = rememberKitEntry(
        quote?.of,
        quote?.to,
        value = quote?.value ?: 0.0,
        currency = quote?.to ?: state.baseCurrency,
        decimals = RateDecimals,
        replaces = true
    )
    when (actions.form.sheet) {
        NewEntrySheet.Account -> AccountCardSheet(state, type, AccountSide.Source, actions)
        NewEntrySheet.Destination -> AccountCardSheet(state, type, AccountSide.Destination, actions)
        NewEntrySheet.Templates -> TemplateSheet(state, actions)
        NewEntrySheet.Name -> NameSheet(state, actions.onEvent, actions.form::close)
        NewEntrySheet.Date -> DateSheet(state, actions)
        NewEntrySheet.Note -> NoteSheet(state, actions.onEvent, actions.form::close)
        NewEntrySheet.Tags -> TagsSheet(state, actions.onEvent, actions.form::close)
        NewEntrySheet.Category -> TransferCategorySheet(state, actions)
        NewEntrySheet.Fee -> FeeSheet(state, fee, actions.onEvent, actions.form::close)
        NewEntrySheet.Rate -> quote?.let {
            val from = actions.numbers.from?.currency ?: state.baseCurrency
            RateSheet(state, it, from, rate, actions.form::close) { typed ->
                actions.onEvent(EditTransactionViewEvent.UpdateExchangeRate(typed))
                actions.form.close()
            }
        }
        null -> Unit
    }
}

/** The accounts as cards, the largest on top. */
@Composable
private fun AccountCardSheet(
    state: EditTransactionViewState,
    type: TransactionType,
    side: AccountSide,
    actions: NewEntryActions,
) {
    val form = actions.form
    val metrics = rememberEntryCardMetrics()
    val height = if (metrics.stacked) metrics.head else (SheetCard + SheetCardPerFont * metrics.k).dp
    val selected = if (side == AccountSide.Source) state.account else state.toAccount
    val places = state.entry.accountOrder.withIndex().associate { it.value to it.index }
    val title = when {
        side == AccountSide.Destination -> R.string.k3_common_to
        type == TransactionType.TRANSFER -> R.string.k3_common_from
        else -> R.string.k3_common_account
    }
    KitSheet(title = stringResource(title), onDismiss = form::close) {
        val isDestination = side == AccountSide.Destination
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = if (isDestination) SomeoneGap else 18.dp),
            verticalArrangement = Arrangement.spacedBy(CardGap)
        ) {
            state.accounts.sortedBy { places[it.id] ?: places.size }.forEach { account ->
                val face = rememberAccountFace(account.toKit(state))
                EntryAccountCard(
                    face = face,
                    look = CardLook(
                        lead = null,
                        height = height,
                        opens = false,
                        isSelected = account.id == selected?.id,
                        description = stringResource(
                            R.string.k3_common_pair,
                            account.name,
                            face.amount.orEmpty()
                        )
                    )
                ) {
                    actions.pickAccount(state, side, account.id)
                    form.close()
                }
            }
            NewAccountCard(height) { actions.addAccount(side) }
        }
        if (isDestination) {
            SomeoneElse {
                actions.lowerForChoice()
                form.close()
                actions.onEvent(EditTransactionViewEvent.OnSomeoneElse)
            }
        }
    }
}

/** A transfer to a person is an expense. */
@Composable
private fun SomeoneElse(onClick: () -> Unit) {
    KitRow(
        title = stringResource(R.string.k3_entry_someone_else),
        modifier = Modifier.padding(bottom = SomeoneBottom),
        tile = { PlainTile(R.drawable.kit_user) },
        onClick = onClick
    )
}

@Composable
private fun TemplateSheet(state: EditTransactionViewState, actions: NewEntryActions) {
    val form = actions.form
    val overlay = LocalKitOverlay.current
    val saved = stringResource(R.string.k3_template_saved)
    val savedWithoutFee = stringResource(R.string.k3_template_saved_no_fee)
    val exists = stringResource(R.string.k3_template_exists)
    val failed = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)
    fun save() {
        actions.saveTemplate { result ->
            overlay.show(
                when (result) {
                    TemplateResult.Saved -> KitToast(saved)
                    TemplateResult.SavedWithoutFee -> KitToast(savedWithoutFee)
                    TemplateResult.Exists -> KitToast(exists)
                    TemplateResult.Failed -> KitToast(failed, retry, isError = true) { save() }
                }
            )
        }
    }
    KitSheet(
        title = stringResource(R.string.k3_common_template),
        onDismiss = form::close,
        button = {
            KitButton(
                text = stringResource(R.string.k3_entry_template_save),
                onClick = ::save,
                kind = KitButtonKind.Alt
            )
        }
    ) {
        if (state.templates.isEmpty()) {
            BasicText(
                text = stringResource(R.string.k3_entry_template_empty),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                style = Kit.type.body.copy(color = Kit.colors.on2, textAlign = TextAlign.Center)
            )
        }
        state.templates.forEach { template ->
            TemplateRow(template) {
                form.close()
                actions.onEvent(EditTransactionViewEvent.FillFromTemplate(template))
            }
        }
    }
}

@Composable
private fun TemplateRow(template: Template, onClick: () -> Unit) {
    val type = template.entity.type
    val typeName = stringResource(
        when (type) {
            TransactionType.EXPENSE -> R.string.k3_common_expense
            TransactionType.INCOME -> R.string.k3_common_income
            TransactionType.TRANSFER -> R.string.k3_common_transfer
        }
    )
    val tile = if (type == TransactionType.TRANSFER) {
        TileUi.Icon(R.drawable.kit_cat_transfer)
    } else {
        categoryTile(
            icon = template.category?.let { it.icon?.id ?: "kit_cat_tag" },
            title = template.entity.title
        )
    }
    KitRow(
        title = template.name ?: typeName,
        subtitle = templateLine(template),
        tile = { KitTile(tile) },
        onClick = onClick
    )
}

/** "28.000, GoPay", "500.000, BCA ke GoPay": the amounts stand out. */
@Composable
private fun templateLine(template: Template): AnnotatedString {
    val entity = template.entity
    val deleted = stringResource(R.string.k3_common_account_deleted)
    val account = template.account
    val toAccount = template.toAccount
    val sent = entity.amount.takeIf { it > 0 }?.let { money(it, account?.asset?.code.orEmpty()) }
    val received = entity.toAmount
        ?.takeIf { toAccount != null && toAccount.asset != account?.asset }
        ?.let { money(it, toAccount?.asset?.code.orEmpty()) }
    val who = when {
        account == null -> deleted
        entity.type == TransactionType.TRANSFER -> stringResource(
            R.string.k3_common_route,
            account.name.value,
            toAccount?.name?.value ?: deleted
        )

        else -> account.name.value
    }
    val amounts = if (sent != null && received != null) {
        stringResource(R.string.k3_common_becomes, sent, received)
    } else {
        sent
    }
    val line = if (amounts == null) who else stringResource(R.string.k3_common_pair, amounts, who)
    val strong = SpanStyle(color = Kit.colors.on)
    return buildAnnotatedString {
        append(line)
        listOfNotNull(sent, received).forEach { amount ->
            val start = line.indexOf(amount)
            if (start >= 0) addStyle(strong, start, start + amount.length)
        }
    }
}

/** The name with the suggestions, also of a transaction that exists. */
@Composable
internal fun NameSheet(
    state: EditTransactionViewState,
    onEvent: (EditTransactionViewEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    val names = state.entry.names
    val suggest: ((String) -> List<String>)? = if (names.isEmpty()) {
        null
    } else {
        { typed -> suggestNames(names, typed, state.category?.id?.value, state.account?.id) }
    }
    TextSheet(
        title = stringResource(R.string.k3_common_name),
        value = state.title.orEmpty(),
        onSave = {
            onEvent(EditTransactionViewEvent.OnTitleChanged(it.trim().ifEmpty { null }))
            onDismiss()
        },
        onDismiss = onDismiss,
        placeholder = stringResource(R.string.k3_input_name_hint),
        isOptional = true,
        suggest = suggest
    )
}

@Composable
private fun DateSheet(state: EditTransactionViewState, actions: NewEntryActions) {
    val now = kitNow()
    DateTimeSheet(
        dateTime = state.dateTime?.atZone(ZoneId.systemDefault())?.toLocalDateTime() ?: now,
        onSave = {
            actions.onEvent(EditTransactionViewEvent.OnDateTimeChanged(it))
            actions.form.close()
        },
        onDismiss = actions.form::close
    )
}

@Composable
internal fun NoteSheet(
    state: EditTransactionViewState,
    onEvent: (EditTransactionViewEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    TextSheet(
        title = stringResource(R.string.k3_common_note),
        value = state.description.orEmpty(),
        onSave = {
            onEvent(EditTransactionViewEvent.OnDescriptionChanged(it.trim().ifEmpty { null }))
            onDismiss()
        },
        onDismiss = onDismiss,
        placeholder = stringResource(R.string.k3_input_note_hint),
        isOptional = true,
        isNote = true
    )
}

@Composable
internal fun TagsSheet(
    state: EditTransactionViewState,
    onEvent: (EditTransactionViewEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    TagSheet(
        tags = state.tags.map { it.toUi(state.entry.tagUses[it.id.value] ?: 0) },
        selected = (state.transactionAssociatedTags + state.entry.madeTags).map { it.value }.toSet(),
        onSave = { selected, newName ->
            onEvent(
                EditTransactionViewEvent.TagEvent.SetTags(selected.map(::TagId).toSet(), newName)
            )
            onDismiss()
        },
        onCreate = { onEvent(EditTransactionViewEvent.TagEvent.CreateTag(it)) },
        onRename = { id, name -> onEvent(EditTransactionViewEvent.TagEvent.RenameTag(TagId(id), name)) },
        onDelete = { id ->
            state.tags.find { it.id.value == id }?.let {
                onEvent(EditTransactionViewEvent.TagEvent.OnTagDelete(it))
            }
        },
        onDismiss = onDismiss
    )
}

/** The category of a transfer, among those of expenses. */
@Composable
private fun TransferCategorySheet(state: EditTransactionViewState, actions: NewEntryActions) {
    val form = actions.form
    CategorySheet(
        categories = state.categories.map { it.toUi(TransactionType.EXPENSE) }.toImmutableList(),
        choice = KitChoice.One(state.category?.id?.value) { id ->
            val category = state.categories.find { it.id.value == id }
            actions.onEvent(EditTransactionViewEvent.OnCategoryChanged(category))
            form.close()
        },
        onDismiss = form::close,
        onNew = {
            actions.open(EditCategoryScreen(categoryId = null, type = TransactionType.EXPENSE, name = null))
        },
        onEdit = { actions.open(EditCategoryScreen(it, TransactionType.EXPENSE, name = null)) }
    )
}

@Composable
internal fun FeeSheet(
    state: EditTransactionViewState,
    entry: KitEntry,
    onEvent: (EditTransactionViewEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    fun choose(fee: Double) {
        onEvent(EditTransactionViewEvent.OnFeeChanged(fee))
        onDismiss()
    }
    val quick = if (state.currency == Rupiah) {
        QuickFees.map { fee -> AmountShortcut(money(fee, Rupiah)) { choose(fee) } }
    } else {
        emptyList()
    }
    val remove = if (state.fee != null) {
        listOf(AmountShortcut(stringResource(R.string.k3_common_delete)) { choose(0.0) })
    } else {
        emptyList()
    }
    AmountSheet(
        title = stringResource(R.string.k3_common_fee),
        entry = entry,
        onSave = ::choose,
        onDismiss = onDismiss,
        allowsZero = true,
        shortcuts = quick + remove
    )
}

/** [onRate] gets destination per source, null = the one of today. */
@Composable
internal fun RateSheet(
    state: EditTransactionViewState,
    quote: RateQuote,
    from: String,
    entry: KitEntry,
    onDismiss: () -> Unit,
    onRate: (Double?) -> Unit,
) {
    val today = if (state.entry.isRateTyped) {
        listOf(AmountShortcut(stringResource(R.string.k3_entry_rate_today)) { onRate(null) })
    } else {
        emptyList()
    }
    AmountSheet(
        title = stringResource(R.string.k3_entry_rate_title, quote.of),
        entry = entry,
        onSave = { onRate(rateOfQuote(it, from, state.baseCurrency)) },
        onDismiss = onDismiss,
        shortcuts = today
    )
}
