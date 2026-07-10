package com.example.ptmanageremployer.domain

import com.example.ptmanageremployer.domain.model.*
import com.ptmanager.core.WorkCore
import java.io.InputStream
import java.time.*

internal fun readSales(input: InputStream, month: YearMonth, now: LocalDateTime): Map<String, String> {
    val buffer = ByteArray(65537)
    var size = 0
    while (size < buffer.size) {
        val count = input.read(buffer, size, buffer.size - size)
        if (count < 0) break
        require(count > 0)
        size += count
    }
    require(size < buffer.size) { "64KB 이하의 파일을 선택하세요." }
    val lines = String(buffer, 0, size, Charsets.UTF_8).removePrefix("\uFEFF").trimEnd().lines()
    require(lines.first() == "date,hour,sales" && lines.size > 1) { "date,hour,sales 헤더와 데이터가 필요합니다." }
    val entries = mutableMapOf<String, String>()
    lines.drop(1).forEachIndexed { index, line ->
        val error = "${index + 2}행의 날짜·시간·매출 또는 중복을 확인하세요."
        val fields = line.split(',')
        require(fields.size == 3) { error }
        val date = runCatching { LocalDate.parse(fields[0]) }.getOrNull()
        val hour = fields[1].toIntOrNull()
        require(date != null && YearMonth.from(date) == month && hour != null && hour in 0..23 &&
            fields[1].matches(Regex("[0-9]{1,2}")) && fields[2].matches(Regex("[0-9]{1,12}")) &&
            date.atTime(hour, 0).plusHours(1) <= now) { error }
        require(entries.put("$date.$hour.actual", fields[2]) == null) { error }
    }
    return entries
}

internal data class Recommendation(val hour: Int, val gap: Long, val names: List<String>)

internal fun roster(date: LocalDate, shifts: List<ShiftDto>, people: List<PayrollItem>,
                    availability: Map<Long, Map<String, String>>, demand: Map<Int, Long>): List<Recommendation> {
    val month = YearMonth.from(date).toString()
    val minutes = shifts.filter { it.workDate!!.startsWith(month) }.groupBy { it.employeeId }
        .mapValues { (_, rows) -> rows.sumOf { shiftMinutes(it.startTime, it.endTime) } }.toMutableMap()
    val slots = people.mapNotNull { person ->
        val range = availability[person.employeeId]?.get(date.toString()) ?: return@mapNotNull null
        person to (range.substringBefore('-').toInt() until range.substringAfter('-').toInt())
    }
    return demand.toSortedMap().mapNotNull { (hour, target) ->
        val gap = target - shifts.count { it.covers(date, hour) }
        if (gap == 0L) return@mapNotNull null
        val selected = slots.filter { (person, hours) ->
            hour in hours && shifts.none { row ->
                row.employeeId == person.employeeId && WorkCore.conflicts(date, LocalTime.of(hour, 0),
                    LocalTime.of((hour + 1) % 24, 0), LocalDate.parse(row.workDate),
                    LocalTime.parse(row.startTime), LocalTime.parse(row.endTime))
            }
        }.map { it.first }.sortedWith(compareBy({ minutes[it.employeeId] ?: 0L }, { it.employeeId }))
            .take(gap.coerceIn(0L, slots.size.toLong()).toInt())
        selected.forEach { minutes[it.employeeId] = (minutes[it.employeeId] ?: 0L) + 60 }
        Recommendation(hour, gap, selected.map { it.employeeName ?: "#${it.employeeId}" })
    }
}

internal fun requiredSales(cost: Long, percent: Int): Long = (cost * 100 + percent - 1) / percent
