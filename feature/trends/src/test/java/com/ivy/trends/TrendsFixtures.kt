package com.ivy.trends

import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.AccountId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.Transfer
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.MoneyContext
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

class FakeTime(
    private val zone: ZoneId = ZoneId.of("Asia/Jakarta"),
    private val now: LocalDateTime = LocalDateTime.of(2026, 12, 24, 12, 0),
) : TimeProvider, TimeConverter {
    override fun getZoneId(): ZoneId = zone
    override fun utcNow(): Instant = now.toUTC()
    override fun localNow(): LocalDateTime = now
    override fun localDateNow(): LocalDate = now.toLocalDate()
    override fun localTimeNow(): LocalTime = now.toLocalTime()
    override fun Instant.toLocalDateTime(): LocalDateTime = LocalDateTime.ofInstant(this, zone)
    override fun Instant.toLocalDate(): LocalDate = toLocalDateTime().toLocalDate()
    override fun Instant.toLocalTime(): LocalTime = toLocalDateTime().toLocalTime()
    override fun LocalDateTime.toUTC(): Instant = atZone(zone).toInstant()

    /** A local time such as "2026-12-01T00:00". */
    fun at(local: String): Instant = LocalDateTime.parse(local).toUTC()
}

private val KitAsset = AssetCode.unsafe(KitFixture.Currency)

/** The money of the pictures: all of it in rupiah, on the day of the fixtures. */
fun kitMoneyContext(): MoneyContext = MoneyContext(
    today = KitFixture.Today,
    base = KitAsset,
    decimals = 0,
    knownCategories = KitFixtureDomain.categories().map { it.id.value }.toSet(),
    dayOf = { it.atZone(KitFixture.Zone).toLocalDate() },
    toBase = { it.amount.value.toBigDecimal() },
)

/** The calculator over the data of the pictures. */
internal fun kitCalculator(
    transactions: List<Transaction> = KitFixtureDomain.transactions(KitFixture.All),
    filter: InsightFilter = InsightFilter(),
    startDay: Int = 1,
    unfilled: Set<UUID> = emptySet(),
): TrendsCalculator = TrendsCalculator(
    transactions = transactions,
    money = kitMoneyContext(),
    accounts = KitFixtureDomain.accounts(),
    unfilled = unfilled,
    filter = filter,
    startDay = startDay,
)

private val NoMetadata = TransactionMetadata(
    recurringRuleId = null,
    paidForDateTime = null,
    loanRecordId = null
)

private fun value(amount: Double, currency: String = "USD"): PositiveValue =
    PositiveValue(PositiveDouble.unsafe(amount), AssetCode.unsafe(currency))

private fun newId(): TransactionId = TransactionId(UUID.randomUUID())

fun income(
    account: UUID,
    amount: Double,
    time: Instant,
    settled: Boolean = true,
    currency: String = "USD",
): Transaction =
    Income(
        id = newId(),
        title = null,
        description = null,
        category = null,
        time = time,
        settled = settled,
        metadata = NoMetadata,
        tags = emptyList(),
        value = value(amount, currency),
        account = AccountId(account),
    )

fun expense(
    account: UUID,
    amount: Double,
    time: Instant,
    settled: Boolean = true,
    currency: String = "USD",
): Transaction =
    Expense(
        id = newId(),
        title = null,
        description = null,
        category = null,
        time = time,
        settled = settled,
        metadata = NoMetadata,
        tags = emptyList(),
        value = value(amount, currency),
        account = AccountId(account),
    )

fun transfer(
    from: UUID,
    to: UUID,
    amount: Double,
    time: Instant,
    toAmount: Double = amount,
    toCurrency: String = "USD",
): Transaction = Transfer(
    id = newId(),
    title = null,
    description = null,
    category = null,
    time = time,
    settled = true,
    metadata = NoMetadata,
    tags = emptyList(),
    fromAccount = AccountId(from),
    fromValue = value(amount),
    toAccount = AccountId(to),
    toValue = value(toAmount, toCurrency),
)
