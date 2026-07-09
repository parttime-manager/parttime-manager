package com.ptmanager.backend.modules.shift.adapter.out.persistence

import com.ptmanager.backend.modules.shift.api.AttendanceStatus
import com.ptmanager.backend.modules.shift.domain.Shift
import com.ptmanager.backend.modules.shift.domain.AttendanceCorrection
import java.time.LocalDate
import org.springframework.data.jpa.repository.JpaRepository

interface ShiftRepository : JpaRepository<Shift, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    fun findOneById(id: Long): Shift?

    fun findByEmployeeIdOrderByWorkDateAscStartTimeAsc(employeeId: Long): List<Shift>

    fun findByEmployeeIdAndWorkDateBetween(employeeId: Long, from: LocalDate, to: LocalDate): List<Shift>

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    fun findByPublishedTrueAndAttendanceStatusAndWorkDateLessThanEqual(
        status: AttendanceStatus,
        workDate: LocalDate,
    ): List<Shift>

    fun findByWorkplaceIdOrderByWorkDateAscStartTimeAsc(workplaceId: Long): List<Shift>

    fun findByWorkplaceIdAndWorkDateBetween(workplaceId: Long, from: LocalDate, to: LocalDate): List<Shift>
}

interface AttendanceCorrectionRepository : JpaRepository<AttendanceCorrection, Long> {
    fun findByShiftIdOrderByIdDesc(shiftId: Long): List<AttendanceCorrection>
    fun existsByShiftId(shiftId: Long): Boolean
    fun existsByShiftIdAndApprovedIsNull(shiftId: Long): Boolean
}
