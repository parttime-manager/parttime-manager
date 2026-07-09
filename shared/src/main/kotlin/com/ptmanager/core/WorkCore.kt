package com.ptmanager.core

import java.math.BigInteger
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Pure Kotlin scheduling and payroll rules shared by Spring Boot backend and both Android apps.
 * Times in internal helpers are nanoseconds since local midnight.
 */
object WorkCore {
    internal const val SECOND: Long = 1_000_000_000L
    internal const val MINUTE: Long = 60L * SECOND
    internal const val DAY: Long = 1440L * MINUTE

    private val SIXTY: BigInteger = BigInteger.valueOf(60L)
    private val MAX_LONG: BigInteger = BigInteger.valueOf(Long.MAX_VALUE)

    /**
     * Returns worked minutes for a shift. A positive attendance duration takes precedence
     * (even when shorter than one minute); otherwise the scheduled duration is used.
     */
    fun minutes(start: LocalTime, end: LocalTime, actual: Duration? = null): Long =
        workedMinutes(
            start.toNanoOfDay(),
            end.toNanoOfDay(),
            actual?.seconds ?: 0L,
            actual?.nano ?: 0,
        )

    /** Computes the scheduled end timestamp, rolling into the next day when end <= start. */
    fun scheduledEnd(date: LocalDate, start: LocalTime, end: LocalTime): LocalDateTime =
        date.atTime(start).plusNanos(scheduledNanos(start.toNanoOfDay(), end.toNanoOfDay()))

    /** Checks half-open overlap between two shifts, including overnight shifts across adjacent days. */
    fun conflicts(
        date: LocalDate,
        start: LocalTime,
        end: LocalTime,
        otherDate: LocalDate,
        otherStart: LocalTime,
        otherEnd: LocalTime,
    ): Boolean = overlaps(
        start.toNanoOfDay(),
        end.toNanoOfDay(),
        otherDate.toEpochDay() - date.toEpochDay(),
        otherStart.toNanoOfDay(),
        otherEnd.toNanoOfDay(),
    )

    /** Computes floor(minutes * hourlyWage / 60) with overflow-safe BigInteger arithmetic. */
    fun pay(minutes: Long, hourlyWage: Int): Long {
        val result = payOrNull(minutes, hourlyWage)
        require(result != null) { "근무 시간 또는 시급이 계산 범위를 벗어났습니다." }
        return result
    }

    /** Maps day of month into 0-based 4-week payroll buckets: 1-7 -> 0, 8-14 -> 1, 15-21 -> 2, 22+ -> 3. */
    fun weekBucket(date: LocalDate): Int = weekBucket(date.dayOfMonth)

    internal fun scheduledNanos(start: Long, end: Long): Long =
        if (end <= start) DAY + end - start else end - start

    internal fun workedMinutes(start: Long, end: Long, actualSeconds: Long, actualNanos: Int): Long =
        // java.time.Duration normalizes negative fractions to negative seconds + positive nanos.
        if (actualSeconds > 0L || (actualSeconds == 0L && actualNanos > 0)) {
            actualSeconds / 60L
        } else {
            scheduledNanos(start, end) / MINUTE
        }

    internal fun overlaps(
        start: Long,
        end: Long,
        dayOffset: Long,
        otherStart: Long,
        otherEnd: Long,
    ): Boolean {
        if (dayOffset !in -1L..1L) return false
        val left = dayOffset * DAY + otherStart
        return start < left + scheduledNanos(otherStart, otherEnd) &&
            left < start + scheduledNanos(start, end)
    }

    internal fun payOrNull(minutes: Long, hourlyWage: Int): Long? {
        if (minutes < 0L || hourlyWage < 0) return null
        val amount = BigInteger.valueOf(minutes)
            .multiply(BigInteger.valueOf(hourlyWage.toLong()))
            .divide(SIXTY)
        if (amount > MAX_LONG) return null
        return amount.longValueExact()
    }

    internal fun weekBucket(day: Int): Int = minOf((day - 1) / 7, 3)
}
