package com.example.ptmanagercommon.domain.model

import com.ptmanager.core.WorkCore
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

/** 백엔드 인건비 집계와 동일한 주차 버킷: 1–7→0, 8–14→1, 15–21→2, 22–말일→3 */
fun weekBucketIndex(date: LocalDate): Int = WorkCore.weekBucket(date)

/** Missing or malformed API times display as zero. */
fun shiftMinutes(start: String?, end: String?): Long {
    if (start == null || end == null) return 0
    return try {
        WorkCore.minutes(LocalTime.parse(start), LocalTime.parse(end))
    } catch (_: DateTimeParseException) {
        0
    }
}

fun shiftHours(start: String?, end: String?): Double = shiftMinutes(start, end) / 60.0

fun ShiftDto.estimatedCost(wage: Int): Long = estimatedPay?.toLong() ?: WorkCore.pay(shiftMinutes(startTime, endTime), wage)

fun ShiftDto.covers(date: LocalDate, hour: Int): Boolean {
    if (attendanceStatus == "ABSENT") return false
    val start = LocalDate.parse(workDate).atTime(LocalTime.parse(startTime))
    val point = date.atTime(hour, 0)
    return point >= start && point < start.plusMinutes(shiftMinutes(startTime, endTime))
}

fun recommendedStaff(minimum: Long?, demand: Long?, capacity: Long?): Long? {
    if (demand == null || capacity == null || capacity <= 0) return minimum
    return maxOf(minimum ?: 0L, demand / capacity + if (demand % capacity == 0L) 0 else 1)
}

fun longestRun(days: List<LocalDate>): Int {
    var last: LocalDate? = null
    var run = 0
    var longest = 0
    for (day in days.distinct().sorted()) {
        run = if (last?.plusDays(1) == day) run + 1 else 1
        longest = maxOf(longest, run)
        last = day
    }
    return longest
}
