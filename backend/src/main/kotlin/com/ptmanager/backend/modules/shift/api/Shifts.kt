package com.ptmanager.backend.modules.shift.api

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class ShiftResponse(
    val id: Long?,
    val workplaceId: Long,
    val employeeId: Long,
    val employeeName: String?,
    val workDate: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val checkedInAt: Instant?,
    val checkedOutAt: Instant?,
    val attendanceStatus: AttendanceStatus,
    val published: Boolean,
    val createdAt: Instant?,
    val updatedAt: Instant?,
    // 매장명과 동료는 상세 전용이다. 예상 급여는 본인과 사장에게만 표시한다.
    val workplaceName: String? = null,
    val coworkers: List<String>? = null,
    val estimatedPay: Int? = null,
    val scheduleChanges: Int = 0,
) {
    companion object
}

/** 삭제 직전에 같은 트랜잭션에서 처리한다. 대기 중인 대타가 있으면 삭제를 중단한다. */
data class ShiftDeleting(val shiftId: Long)

interface Shifts {
    fun find(id: Long): ShiftResponse?
    fun lockPublished(id: Long): ShiftResponse?
    fun scheduled(ids: Collection<Long>): List<ShiftResponse>
    fun nearby(employeeId: Long, date: LocalDate): List<ShiftResponse>
    fun forPayroll(workplaceId: Long, from: LocalDate, to: LocalDate): List<ShiftResponse>
    fun reassign(id: Long, employeeId: Long)
}
