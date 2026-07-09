package com.ptmanager.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class WorkCoreTest {
    private val second = WorkCore.SECOND
    private val minute = WorkCore.MINUTE
    private val hour = 60L * minute
    private val day = WorkCore.DAY

    @Test
    fun overnightAndSubminuteShifts() {
        assertEquals(480L, WorkCore.workedMinutes(22 * hour, 6 * hour, 0L, 0))
        assertEquals(1440L, WorkCore.workedMinutes(hour, hour, 0L, 0))
        assertEquals(0L, WorkCore.workedMinutes(0L, 30 * second, 0L, 0))
        assertEquals(0L, WorkCore.workedMinutes(day - second, second, 0L, 0))
    }

    @Test
    fun useOnlyPositiveAttendanceAndTruncateAfterSelection() {
        assertEquals(60L, WorkCore.workedMinutes(0L, hour, -1L, 999_999_999))
        assertEquals(60L, WorkCore.workedMinutes(0L, hour, 0L, 0))
        assertEquals(0L, WorkCore.workedMinutes(0L, hour, 0L, 1))
        assertEquals(0L, WorkCore.workedMinutes(0L, hour, 59L, 0))
        assertEquals(2L, WorkCore.workedMinutes(0L, hour, 125L, 0))
    }

    @Test
    fun halfOpenIntervalsAcrossDates() {
        fun night(dayOffset: Long, start: Long, end: Long): Boolean =
            WorkCore.overlaps(22 * hour, 6 * hour, dayOffset, start, end)

        assertTrue(night(0L, 23 * hour, hour))
        assertTrue(night(1L, 0L, 6 * hour))
        assertTrue(WorkCore.overlaps(0L, hour, -1L, 22 * hour, 6 * hour))
        assertFalse(night(1L, 6 * hour, 8 * hour))
        assertFalse(night(0L, 20 * hour, 22 * hour))
        assertFalse(night(2L, 0L, hour))
        assertTrue(WorkCore.overlaps(0L, 0L, 0L, day - 1L, 0L))
    }

    @Test
    fun roundingAndMonthBuckets() {
        assertEquals(166L, WorkCore.payOrNull(1L, 10_000))
        assertEquals(333L, WorkCore.payOrNull(2L, 10_000))
        assertEquals(Long.MAX_VALUE, WorkCore.payOrNull(Long.MAX_VALUE, 60))
        assertNull(WorkCore.payOrNull(Long.MAX_VALUE, 61))
        assertNull(WorkCore.payOrNull(-1L, 1))
        assertNull(WorkCore.payOrNull(1L, -1))
        assertEquals(listOf(0, 0, 1, 2, 3, 3), listOf(1, 7, 8, 15, 22, 31).map(WorkCore::weekBucket))
    }

    @Test
    fun publicApiCoversLocalDateTimeDurationAndOverflowValidation() {
        val date = LocalDate.of(2026, 7, 1)
        assertEquals(480L, WorkCore.minutes(LocalTime.of(22, 0), LocalTime.of(6, 0)))
        assertEquals(0L, WorkCore.minutes(LocalTime.of(9, 0), LocalTime.of(10, 0), Duration.ofNanos(1)))
        assertEquals(60L, WorkCore.minutes(LocalTime.of(9, 0), LocalTime.of(10, 0), Duration.ofNanos(-1)))
        assertEquals(
            LocalDateTime.of(2026, 7, 2, 6, 0),
            WorkCore.scheduledEnd(date, LocalTime.of(22, 0), LocalTime.of(6, 0)),
        )
        assertTrue(
            WorkCore.conflicts(
                date, LocalTime.of(22, 0), LocalTime.of(6, 0),
                date.plusDays(1), LocalTime.of(5, 59), LocalTime.of(10, 0),
            ),
        )
        assertFalse(
            WorkCore.conflicts(
                date, LocalTime.of(22, 0), LocalTime.of(6, 0),
                date.plusDays(1), LocalTime.of(6, 0), LocalTime.of(10, 0),
            ),
        )
        assertEquals(166L, WorkCore.pay(1L, 10_000))
        assertEquals(Long.MAX_VALUE, WorkCore.pay(Long.MAX_VALUE, 60))
        assertThrows(IllegalArgumentException::class.java) { WorkCore.pay(Long.MAX_VALUE, 61) }
        assertThrows(IllegalArgumentException::class.java) { WorkCore.pay(-1L, 10_000) }
        assertEquals(0, WorkCore.weekBucket(LocalDate.of(2026, 7, 7)))
        assertEquals(3, WorkCore.weekBucket(LocalDate.of(2026, 7, 31)))
    }
}
