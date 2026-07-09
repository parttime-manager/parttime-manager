package com.ptmanager.backend.modules.shift.application

import com.ptmanager.backend.modules.shift.api.ShiftResponse
import com.ptmanager.backend.modules.shift.domain.Shift
import jakarta.validation.constraints.NotBlank
import java.time.LocalDate
import java.time.LocalTime

data class CreateShiftRequest(
    val workplaceId: Long,
    val employeeId: Long,
    val workDate: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
)

data class UpdateShiftRequest(
    val employeeId: Long? = null,
    val workDate: LocalDate? = null,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
)

data class CheckInRequest(
    @field:NotBlank val qrToken: String,
)

internal fun ShiftResponse.Companion.from(shift: Shift, employeeName: String?) = ShiftResponse(
    id = shift.id,
    workplaceId = shift.workplaceId,
    employeeId = shift.employeeId,
    employeeName = employeeName,
    workDate = shift.workDate,
    startTime = shift.startTime,
    endTime = shift.endTime,
    checkedInAt = shift.checkedInAt,
    checkedOutAt = shift.checkedOutAt,
    attendanceStatus = shift.attendanceStatus,
    published = shift.published,
    createdAt = shift.createdAt,
    updatedAt = shift.updatedAt,
)
