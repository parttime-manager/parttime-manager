package com.ptmanager.backend.modules.shift.application.port.out

import com.ptmanager.backend.modules.shift.api.AttendanceStatus
import com.ptmanager.backend.modules.shift.domain.AttendanceCorrection
import com.ptmanager.backend.modules.shift.domain.Shift
import java.time.LocalDate
import java.util.Optional

interface ShiftPort {
    fun findById(id: Long): Optional<Shift>
    fun findAllById(ids: Iterable<Long>): List<Shift>
    fun findOneById(id: Long): Shift?
    fun save(entity: Shift): Shift
    fun delete(entity: Shift)
    fun findByEmployeeIdOrderByWorkDateAscStartTimeAsc(employeeId: Long): List<Shift>
    fun findByEmployeeIdAndWorkDateBetween(employeeId: Long, from: LocalDate, to: LocalDate): List<Shift>
    fun findByPublishedTrueAndAttendanceStatusAndWorkDateLessThanEqual(
        status: AttendanceStatus,
        workDate: LocalDate,
    ): List<Shift>
    fun findByWorkplaceIdOrderByWorkDateAscStartTimeAsc(workplaceId: Long): List<Shift>
    fun findByWorkplaceIdAndWorkDateBetween(workplaceId: Long, from: LocalDate, to: LocalDate): List<Shift>
}

interface AttendanceCorrectionPort {
    fun findById(id: Long): Optional<AttendanceCorrection>
    fun save(entity: AttendanceCorrection): AttendanceCorrection
    fun findByShiftIdOrderByIdDesc(shiftId: Long): List<AttendanceCorrection>
    fun existsByShiftId(shiftId: Long): Boolean
    fun existsByShiftIdAndApprovedIsNull(shiftId: Long): Boolean
}
