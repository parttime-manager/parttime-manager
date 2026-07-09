package com.example.ptmanagercommon.domain.model

import com.ptmanager.core.WorkCore
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

/** Incomplete API rows cannot establish a local conflict. The server always validates writes. */
fun ShiftDto.conflictsWith(other: ShiftDto): Boolean {
    if (id == other.id || workDate == null || startTime == null || endTime == null ||
        other.workDate == null || other.startTime == null || other.endTime == null
    ) return false
    return try {
        WorkCore.conflicts(
            LocalDate.parse(workDate), LocalTime.parse(startTime), LocalTime.parse(endTime),
            LocalDate.parse(other.workDate), LocalTime.parse(other.startTime), LocalTime.parse(other.endTime),
        )
    } catch (_: DateTimeParseException) {
        false
    }
}
