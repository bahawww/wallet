package com.ivy.transaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.domain.usecase.template.Template
import com.ivy.legacy.data.EditTransactionDisplayLoan
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.NavigationRoot
import com.ivy.ui.kit.model.FixedEntry
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import com.ivy.wallet.domain.data.CustomExchangeRateState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import org.junit.Test
import org.junit.runner.RunWith

private const val Meal = 28_000.0
private const val TopUp = 500_000.0
private const val Exchange = 1_670_000.0
private const val Today = 16_700.0
private const val Typed = 16_000.0
private const val GreenCard = 0xFF1B7F42.toInt()
private const val DollarBalance = 60.0

/** The pictures `transaksi-baru-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class NewEntryShot : KitShot() {
    private val accounts = KitFixtureDomain.legacyAccounts()
    private val bca = account("bca")
    private val emergency = account("darurat")
    private val goPay = account("gopay")
    private val cash = account("tunai")
    private val wise = Account(
        name = "Wise",
        currency = "USD",
        color = GreenCard,
        icon = "bank",
        orderNum = 4.0
    )
    private val categories = KitFixtureDomain.categories()
    private val expense = categories.filterNot { it.id.value == KitFixtureDomain.categoryId("gaji") }
    private val names = namesByType(KitFixtureDomain.transactions(KitFixture.December))

    @Test
    fun entry(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        form("transaksi-baru", frame, expense())

    @Test
    fun empty(): Unit = form("transaksi-baru-kosong", KitFrame.L, expense(amount = 0.0))

    @Test
    fun income(): Unit = form(
        "transaksi-baru-masuk",
        KitFrame.L,
        expense(amount = 750_000.0).copy(
            transactionType = TransactionType.INCOME,
            categories = categories.filter { it.id.value == KitFixtureDomain.categoryId("gaji") }
                .toImmutableList(),
            category = categories.first { it.id.value == KitFixtureDomain.categoryId("gaji") },
        )
    )

    @Test
    fun transfer(@TestParameter("L", "D") frame: KitFrame): Unit =
        form("transaksi-baru-transfer", frame, transfer(bca, goPay, TopUp))

    @Test
    fun transferLargeText(): Unit =
        form("transaksi-baru-transfer", KitFrame.K, transfer(bca, emergency, TopUp))

    @Test
    fun keypadDown(@TestParameter("L", "K") frame: KitFrame): Unit =
        form("transaksi-baru-turun", frame, filled(), isKeypadUp = false)

    @Test
    fun belowZero(): Unit =
        form("transaksi-baru-minus", KitFrame.L, transfer(goPay, bca, 9_900_000.0))

    @Test
    fun belowZeroLargeText(): Unit = form(
        "transaksi-baru-minus",
        KitFrame.K,
        expense(amount = 1_250_450_000.0).copy(account = emergency)
    )

    @Test
    fun rate(): Unit = form("transaksi-baru-kurs", KitFrame.L, exchange(Today))

    @Test
    fun dollar(): Unit = form(
        "transaksi-baru-dolar",
        KitFrame.D,
        expense(amount = 12.5).copy(account = wise, currency = "USD"),
        typed = FixedEntry(
            text = "12,5",
            value = 12.5,
            currency = "USD",
            hasDecimals = true,
            isCalculating = false,
            isNegative = false,
            isTouched = true
        )
    )

    @Test
    fun missingAmount(): Unit =
        form("transaksi-baru-kurang", KitFrame.D, expense(amount = 0.0), missing = MissingAmount)

    @Test
    fun calculator(): Unit = form(
        "transaksi-baru-kalkulator",
        KitFrame.L,
        expense(),
        typed = FixedEntry(
            text = "28.000 × 3",
            value = 3 * Meal,
            currency = "IDR",
            hasDecimals = false,
            isCalculating = true,
            isNegative = false,
            isTouched = true
        )
    )

    @Test
    fun noAccount(): Unit = form(
        "transaksi-baru-tanpa-akun",
        KitFrame.L,
        expense(amount = 0.0).copy(accounts = persistentListOf(), account = null)
    )

    @Test
    fun oneAccount(): Unit = form(
        "transaksi-baru-satu-akun",
        KitFrame.D,
        transfer(cash, to = null, amount = 0.0).let { state ->
            state.copy(
                accounts = persistentListOf(cash),
                entry = state.entry.copy(
                    balances = mapOf(cash.id to 0.0).toImmutableMap()
                )
            )
        }
    )

    @Test
    fun accountSheet(): Unit =
        form("transaksi-baru-akun", KitFrame.L, expense(), sheet = NewEntrySheet.Account)

    @Test
    fun destinationSheet(): Unit = form(
        "transaksi-baru-ke",
        KitFrame.D,
        transfer(bca, goPay, 0.0),
        sheet = NewEntrySheet.Destination
    )

    @Test
    fun nameSheet(@TestParameter("L", "D") frame: KitFrame): Unit =
        form("transaksi-baru-nama", frame, expense(), sheet = NewEntrySheet.Name)

    @Test
    fun feeSheet(): Unit = form(
        "transaksi-baru-biaya",
        KitFrame.L,
        transfer(goPay, bca, 0.0),
        sheet = NewEntrySheet.Fee
    )

    @Test
    fun rateSheet(): Unit = form(
        "transaksi-baru-rate",
        KitFrame.L,
        exchange(Typed).let { it.copy(entry = it.entry.copy(isRateTyped = true)) },
        sheet = NewEntrySheet.Rate
    )

    @Test
    fun noteSheet(): Unit = form(
        "transaksi-baru-catatan",
        KitFrame.D,
        expense(amount = 0.0),
        sheet = NewEntrySheet.Note
    )

    @Test
    fun templateSheet(): Unit = form(
        "transaksi-baru-template",
        KitFrame.L,
        expense().copy(templates = templates()),
        sheet = NewEntrySheet.Templates
    )

    @Test
    fun discard(): Unit = form("transaksi-baru-buang", KitFrame.L, expense(), isAsking = true)

    @Test
    fun hugeFont(): Unit = form(
        "transaksi-baru-besar",
        KitFrame.L,
        expense(),
        width = 360,
        height = 780,
        fontScale = 2f
    )

    @Test
    fun lowScreen(): Unit = form(
        "transaksi-baru-pendek",
        KitFrame.L,
        expense(),
        width = 360,
        height = 640
    )

    @Test
    fun loading(): Unit = form("transaksi-baru-memuat", KitFrame.L, state = null)

    private fun form(
        picture: String,
        frame: KitFrame,
        state: EditTransactionViewState?,
        sheet: NewEntrySheet? = null,
        isKeypadUp: Boolean = true,
        missing: String? = null,
        isAsking: Boolean = false,
        typed: KitEntry? = null,
        width: Int = frame.width,
        height: Int = frame.height,
        fontScale: Float = frame.fontScale,
    ): Unit = shot(
        picture = picture,
        frame = frame,
        width = width,
        height = height,
        fontScale = fontScale
    ) {
        NavigationRoot(navigation = remember { Navigation() }) {
            Screen(
                state = state,
                form = rememberNewEntryForm(sheet, isKeypadUp, missing, isAsking),
                typed = typed
            )
        }
    }

    @Composable
    private fun Screen(
        state: EditTransactionViewState?,
        form: NewEntryForm,
        typed: KitEntry?,
    ) {
        val type = state?.transactionType ?: TransactionType.EXPENSE
        val entry = typed ?: rememberKitEntry(
            0,
            value = state?.amount ?: 0.0,
            currency = state?.currency ?: "IDR"
        )
        NewEntry(
            screen = EditTransactionScreen(null, type),
            state = state,
            type = type,
            entry = entry,
            onEvent = {},
            form = form
        )
    }

    private fun account(id: String): Account =
        accounts.first { it.id == KitFixtureDomain.accountId(id) }

    private fun expense(amount: Double = Meal): EditTransactionViewState {
        val all = (accounts + wise).toImmutableList()
        return EditTransactionViewState(
            isLoading = false,
            transactionType = TransactionType.EXPENSE,
            title = null,
            titleSuggestions = persistentSetOf(),
            currency = "IDR",
            baseCurrency = "IDR",
            description = null,
            dateTime = null,
            dueDate = null,
            accounts = all.filter { it != wise }.toImmutableList(),
            categories = expense.toImmutableList(),
            account = goPay,
            toAccount = null,
            category = expense.first(),
            amount = amount,
            fee = null,
            canHaveFee = true,
            hasUnsavedInput = amount != 0.0,
            others = persistentListOf(),
            templates = persistentListOf(),
            displayLoanHelper = EditTransactionDisplayLoan(),
            backgroundProcessingStarted = false,
            customExchangeRateState = CustomExchangeRateState(),
            tags = KitFixtureDomain.tags().toImmutableList(),
            transactionAssociatedTags = persistentListOf(),
            entry = data(all),
        )
    }

    private fun data(all: ImmutableList<Account>): NewEntryData {
        val balances = KitFixture.Accounts.associate {
            KitFixtureDomain.accountId(it.id) to it.balance.toDouble()
        } + (wise.id to DollarBalance)
        return NewEntryData.Empty.copy(
            balances = balances.toImmutableMap(),
            names = names[TransactionType.EXPENSE].orEmpty().toImmutableList(),
            accountOrder = all.map { it.id }.toImmutableList()
        )
    }

    private fun transfer(from: Account, to: Account?, amount: Double): EditTransactionViewState =
        expense(amount).copy(
            transactionType = TransactionType.TRANSFER,
            account = from,
            toAccount = to,
            category = null
        )

    /** BCA to Wise at [rupiah] for a dollar. */
    private fun exchange(rupiah: Double): EditTransactionViewState =
        transfer(bca, wise, Exchange).copy(
            accounts = (accounts + wise).toImmutableList(),
            customExchangeRateState = CustomExchangeRateState(
                showCard = true,
                toCurrencyCode = "USD",
                fromCurrencyCode = "IDR",
                exchangeRate = 1 / rupiah
            )
        )

    /** Every row has a value. */
    private fun filled(): EditTransactionViewState {
        val work = KitFixtureDomain.tags()[1]
        return expense().copy(
            title = "Warung Bu Sri",
            description = "Makan siang",
            transactionAssociatedTags = persistentListOf(work.id),
            fee = 2_500.0
        )
    }

    private fun templates(): ImmutableList<Template> {
        val domain = KitFixtureDomain.accounts().associateBy { it.id.value }
        return KitFixtureDomain.templates().map { entity: TransactionTemplateEntity ->
            Template(
                entity = entity,
                account = domain[entity.accountId],
                toAccount = entity.toAccountId?.let(domain::get),
                category = categories.find { it.id.value == entity.categoryId }
            )
        }.toImmutableList()
    }
}
