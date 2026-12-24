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

private val NoMetadata = TransactionMetadata(
    recurringRuleId = null,
    paidForDateTime = null,
    loanRecordId = null
)

private fun value(amount: Double): PositiveValue =
    PositiveValue(PositiveDouble.unsafe(amount), AssetCode.unsafe("USD"))

private fun newId(): TransactionId = TransactionId(UUID.randomUUID())

fun income(account: UUID, amount: Double, time: Instant, settled: Boolean = true): Transaction =
    Income(
        id = newId(),
        title = null,
        description = null,
        category = null,
        time = time,
        settled = settled,
        metadata = NoMetadata,
        tags = emptyList(),
        value = value(amount),
        account = AccountId(account),
    )

fun expense(account: UUID, amount: Double, time: Instant, settled: Boolean = true): Transaction =
    Expense(
        id = newId(),
        title = null,
        description = null,
        category = null,
        time = time,
        settled = settled,
        metadata = NoMetadata,
        tags = emptyList(),
        value = value(amount),
        account = AccountId(account),
    )

fun transfer(
    from: UUID,
    to: UUID,
    amount: Double,
    time: Instant,
    toAmount: Double = amount,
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
    toValue = value(toAmount),
)
