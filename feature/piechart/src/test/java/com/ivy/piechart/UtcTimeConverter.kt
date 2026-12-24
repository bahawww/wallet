package com.ivy.piechart

import com.ivy.base.time.TimeConverter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

internal object UtcTimeConverter : TimeConverter {
    override fun Instant.toLocalDateTime(): LocalDateTime =
        LocalDateTime.ofInstant(this, ZoneOffset.UTC)

    override fun Instant.toLocalDate(): LocalDate = toLocalDateTime().toLocalDate()

    override fun Instant.toLocalTime(): LocalTime = toLocalDateTime().toLocalTime()

    override fun LocalDateTime.toUTC(): Instant = toInstant(ZoneOffset.UTC)
}
