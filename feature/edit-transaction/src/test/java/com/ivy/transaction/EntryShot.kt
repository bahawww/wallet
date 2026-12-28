package com.ivy.transaction

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.remember
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.legacy.datamodel.Account
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.NavigationRoot
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.wallet.domain.data.CustomExchangeRateState
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import org.junit.Test
import org.junit.runner.RunWith

private const val Meal = 28_000.0
private const val Fee = 2_500.0
private const val Rent = 1_670_000.0
private const val RentFee = 6_500.0
private const val Rate = 16_700.0
private const val GreenCard = 0xFF1B7F42.toInt()

/** The pictures `transaksi-*` of a transaction that exists. */
@RunWith(TestParameterInjector::class)
class EntryShot : KitShot() {
    private val accounts = KitFixtureDomain.legacyAccounts()
    private val bca = account("bca")
    private val emergency = account("darurat")
    private val goPay = account("gopay")
    private val cash = account("tunai")
    private val wise = Account(name = "Wise", currency = "USD", color = GreenCard, icon = "bank", orderNum = 4.0)
    private val categories = KitFixtureDomain.categories()
    private val id = UUID(0, 1)

    @Test
    fun expense(@TestParameter("L", "D", "K") frame: KitFrame): Unit = detail("transaksi", frame, meal())

    @Test
    fun transfer(): Unit = detail(
        "transaksi-transfer",
        KitFrame.L,
        transfer(bca, emergency, 1_750_000.0).copy(
            title = "Simpan ke Dana darurat",
            dateTime = at(23, 9, 51)
        )
    )

    @Test
    fun income(): Unit = detail(
        "transaksi-masuk",
        KitFrame.L,
        meal().copy(
            transactionType = TransactionType.INCOME,
            title = "Gaji Desember",
            category = category("gaji"),
            account = bca,
            amount = 10_000_000.0,
            dateTime = at(23, 14, 8),
            others = persistentListOf(),
            detail = DetailData.Empty.copy(
                subscription = DetailLink(UUID(0, 2), "Gaji", TransactionType.INCOME)
            )
        )
    )

    @Test
    fun everything() {
        val tags = KitFixtureDomain.tags()
        detail(
            "transaksi-penuh",
            KitFrame.L,
            meal().copy(
                fee = Fee,
                description = "Makan siang bareng Dimas",
                transactionAssociatedTags = listOf("Kerja", "Kuliah")
                    .map { name -> tags.first { it.name.value == name }.id }.toImmutableList()
            )
        )
    }

    @Test
    fun bare(): Unit = detail(
        "transaksi-tanpa",
        KitFrame.L,
        meal().copy(title = null, category = null, others = persistentListOf())
    )

    @Test
    fun fee(): Unit = detail(
        "transaksi-biaya",
        KitFrame.L,
        meal().copy(
            title = "Biaya admin",
            category = category("tagihan"),
            amount = Fee,
            canHaveFee = false,
            others = persistentListOf(),
            detail = DetailData.Empty.copy(
                feeParent = DetailLink(UUID(0, 3), "Warung Bu Sri", TransactionType.EXPENSE)
            )
        )
    )

    @Test
    fun foreign(@TestParameter("D", "K") frame: KitFrame): Unit = detail(
        "transaksi-dolar",
        frame,
        transfer(bca, wise, Rent).copy(
            accounts = (accounts + wise).toImmutableList(),
            title = "Bayar kos",
            fee = RentFee,
            description = "Kos Januari",
            dateTime = at(24, 17, 20),
            customExchangeRateState = CustomExchangeRateState(
                showCard = true,
                toCurrencyCode = "USD",
                fromCurrencyCode = "IDR",
                exchangeRate = 1 / Rate,
                convertedAmount = Rent / Rate
            )
        )
    )

    @Test
    fun longName(): Unit = detail(
        "transaksi-panjang",
        KitFrame.K,
        meal().copy(
            title = "Warung makan Bu Sri cabang Jatinangor",
            amount = 1_250_450_000.0,
            others = persistentListOf()
        )
    )

    @Test
    fun hidden(): Unit = detail("transaksi-hide", KitFrame.L, meal(), open = KitOpen(hidesAmounts = true))

    @Test
    fun amountSheet(@TestParameter("L", "K") frame: KitFrame): Unit =
        detail("transaksi-jumlah", frame, meal(), sheet = EntrySheet.Amount)

    @Test
    fun accountSheet(): Unit = detail("transaksi-akun", KitFrame.L, meal(), sheet = EntrySheet.Account)

    @Test
    fun moreSheet(): Unit = detail("transaksi-lainnya", KitFrame.L, meal(), sheet = EntrySheet.More)

    @Test
    fun deletePopup(@TestParameter("L", "D") frame: KitFrame): Unit =
        detail("transaksi-hapus", frame, meal(), sheet = EntrySheet.Delete)

    @Test
    fun planned(@TestParameter("L", "D", "K") frame: KitFrame): Unit = detail(
        "transaksi-jadwal",
        frame,
        meal().copy(
            title = "Iuran RT",
            category = category("tagihan"),
            account = cash,
            amount = 50_000.0,
            dateTime = null,
            dueDate = at(20, 12, 0),
            others = persistentListOf()
        )
    )

    @Test
    fun loading(@TestParameter("L", "D") frame: KitFrame): Unit = detail("transaksi-memuat", frame, null)

    private fun detail(
        picture: String,
        frame: KitFrame,
        state: EditTransactionViewState?,
        sheet: EntrySheet? = null,
        open: KitOpen = KitOpen(),
    ): Unit = shot(picture = picture, frame = frame, open = open) {
        NavigationRoot(navigation = remember { Navigation() }) {
            BoxWithConstraints {
                EntryDetail(
                    screen = EditTransactionScreen(initialTransactionId = id, type = TransactionType.EXPENSE),
                    state = state,
                    onEvent = {},
                    form = rememberDetailForm(sheet)
                )
            }
        }
    }

    private fun account(id: String): Account =
        accounts.first { it.id == KitFixtureDomain.accountId(id) }

    private fun category(id: String): Category =
        categories.first { it.id.value == KitFixtureDomain.categoryId(id) }

    private fun at(day: Int, hour: Int, minute: Int): Instant =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(ZoneId.systemDefault()).toInstant()

    private fun similar(day: Int, amount: Double): OtherEntry =
        OtherEntry(UUID(1, day.toLong()), TransactionType.EXPENSE, amount, "IDR", at(day, 12, 0))

    private fun meal(): EditTransactionViewState {
        val balances = KitFixture.Accounts.associate {
            KitFixtureDomain.accountId(it.id) to it.balance.toDouble()
        }
        return EditTransactionViewState(
            isLoading = false,
            transactionType = TransactionType.EXPENSE,
            title = "Warung Bu Sri",
            titleSuggestions = persistentSetOf(),
            currency = "IDR",
            baseCurrency = "IDR",
            description = null,
            dateTime = at(24, 12, 0),
            dueDate = null,
            accounts = accounts.toImmutableList(),
            categories = categories.toImmutableList(),
            account = goPay,
            toAccount = null,
            category = category("makan"),
            amount = Meal,
            fee = null,
            canHaveFee = true,
            hasUnsavedInput = false,
            others = persistentListOf(similar(17, Meal), similar(16, Meal), similar(14, 26_000.0)),
            templates = persistentListOf(),
            customExchangeRateState = CustomExchangeRateState(),
            tags = KitFixtureDomain.tags().toImmutableList(),
            transactionAssociatedTags = persistentListOf(),
            entry = NewEntryData.Empty.copy(balances = balances.toImmutableMap()),
            detail = DetailData.Empty,
        )
    }

    private fun transfer(from: Account, to: Account, amount: Double): EditTransactionViewState =
        meal().copy(
            transactionType = TransactionType.TRANSFER,
            account = from,
            toAccount = to,
            category = null,
            amount = amount,
            others = persistentListOf()
        )
}
