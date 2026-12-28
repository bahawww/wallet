package com.ivy.transaction

import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.domain.usecase.template.Template
import com.ivy.legacy.data.EditTransactionDisplayLoan
import com.ivy.legacy.datamodel.Account
import com.ivy.wallet.domain.data.CustomExchangeRateState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/** The entries of the mockup. */
internal object EntryFixture {
    private val GoPay = Account(name = "GoPay", color = 0, currency = "IDR")
    private val Bca = Account(name = "BCA", color = 0, currency = "IDR", icon = "bank")
    private val Emergency = Account(name = "Dana darurat", color = 0, currency = "IDR")
    private val Cash = Account(name = "Tunai", color = 0, currency = "IDR", icon = "cash")
    private val Dollar = Account(name = "Jenius USD", color = 0, currency = "USD")
    private val Food = category("Makan", "restaurant")
    private val Categories = persistentListOf(
        Food,
        category("Belanja", "shopping"),
        category("Tagihan", "bills"),
        category("Transport", "transport"),
        category("Hiburan", "atom"),
        category("Kesehatan dan olahraga", "health"),
    )

    fun entry(
        type: TransactionType = TransactionType.EXPENSE,
        amount: Double = 0.0,
        title: String? = null,
        dateTime: Instant? = null,
        fee: Double? = null,
    ): EditTransactionViewState {
        val isTransfer = type == TransactionType.TRANSFER
        return EditTransactionViewState(
            isLoading = false,
            transactionType = type,
            title = title,
            titleSuggestions = persistentSetOf(),
            currency = "IDR",
            baseCurrency = "IDR",
            description = null,
            dateTime = dateTime,
            dueDate = null,
            accounts = persistentListOf(Bca, Emergency, GoPay, Cash, Dollar),
            categories = Categories,
            account = if (isTransfer) Bca else GoPay,
            toAccount = GoPay.takeIf { isTransfer },
            category = Food.takeIf { type == TransactionType.EXPENSE },
            amount = amount,
            fee = fee,
            canHaveFee = type != TransactionType.INCOME,
            hasUnsavedInput = false,
            others = persistentListOf(),
            templates = persistentListOf(),
            displayLoanHelper = EditTransactionDisplayLoan(),
            backgroundProcessingStarted = false,
            customExchangeRateState = CustomExchangeRateState(),
            tags = persistentListOf(),
            transactionAssociatedTags = persistentListOf(),
            entry = NewEntryData.Empty,
        )
    }

    val Meal = entry(amount = 28_000.0, title = "Warung Bu Sri", dateTime = noon(24)).copy(
        others = persistentListOf(
            meal(day = 17, amount = 28_000.0),
            meal(day = 16, amount = 28_000.0),
            meal(day = 14, amount = 26_000.0),
        )
    )

    val Transfer = entry(
        type = TransactionType.TRANSFER,
        amount = 500_000.0,
        title = "Isi GoPay",
        dateTime = noon(23)
    )

    fun EditTransactionViewState.toDollar() = copy(
        toAccount = Dollar,
        customExchangeRateState = CustomExchangeRateState(
            showCard = true,
            toCurrencyCode = "USD",
            fromCurrencyCode = "IDR",
            exchangeRate = 0.0000612,
        )
    )

    fun EditTransactionViewState.inDollar() = copy(
        account = Dollar,
        currency = "USD",
        amount = 12.5
    )

    /** Longer than the screen, from a loan, and due next week. */
    val LongDue = entry(amount = 1_250_450_000.0).copy(
        title = "Cicilan rumah Bank Tabungan Negara cabang Jakarta Selatan",
        dueDate = noon(31),
        description = "Jatuh tempo tiap akhir bulan, bayar lewat aplikasi",
        displayLoanHelper = EditTransactionDisplayLoan(
            isLoan = true,
            loanCaption = "* Transaksi ini terkait dengan pinjaman: KPR"
        )
    )

    val Templates = listOf(
        template(TransactionType.EXPENSE, 28_000.0, "Makan siang", Food),
        template(TransactionType.EXPENSE, 385_000.0, "IndiHome bulanan untuk rumah dan kantor", null),
        template(TransactionType.TRANSFER, 500_000.0, "Isi GoPay", null),
    )

    private fun meal(day: Int, amount: Double) = OtherEntry(
        id = UUID(0, day.toLong()),
        type = TransactionType.EXPENSE,
        amount = amount,
        currency = "IDR",
        dateTime = noon(day)
    )

    private fun template(
        type: TransactionType,
        amount: Double,
        title: String,
        category: Category?,
    ) = Template(
        entity = TransactionTemplateEntity(
            title = title,
            type = type,
            amount = amount,
            accountId = Bca.id,
            toAccountId = null,
            toAmount = null,
            categoryId = category?.id?.value,
            description = null,
            id = UUID.randomUUID()
        ),
        account = null,
        toAccount = null,
        category = category
    )

    private fun category(name: String, icon: String) = Category(
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(0),
        icon = IconAsset.unsafe(icon),
        id = CategoryId(UUID.nameUUIDFromBytes(name.toByteArray())),
        orderNum = 0.0,
    )

    private fun noon(day: Int): Instant =
        LocalDate.of(2026, 12, day).atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC)

    object Clock : TimeProvider {
        private val Now: LocalDateTime = LocalDateTime.of(2026, 12, 24, 17, 20)

        override fun getZoneId(): ZoneId = ZoneOffset.UTC
        override fun utcNow(): Instant = Now.toInstant(ZoneOffset.UTC)
        override fun localNow(): LocalDateTime = Now
        override fun localDateNow(): LocalDate = Now.toLocalDate()
        override fun localTimeNow(): LocalTime = Now.toLocalTime()
    }
}
