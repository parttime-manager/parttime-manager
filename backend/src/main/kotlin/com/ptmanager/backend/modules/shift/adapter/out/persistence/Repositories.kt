package com.ptmanager.backend.modules.shift.adapter.out.persistence

import com.ptmanager.backend.modules.shift.api.AttendanceStatus
import com.ptmanager.backend.modules.shift.domain.Shift
import java.time.LocalDate
import org.springframework.data.jpa.repository.JpaRepository

interface ShiftRepository : JpaRepository<Shift, Long> {

    fun findByEmployeeIdOrderByWorkDateAscStartTimeAsc(employeeId: Long): List<Shift>

    fun findByEmployeeIdAndWorkDateBetween(employeeId: Long, from: LocalDate, to: LocalDate): List<Shift>

    fun findByAttendanceStatusAndWorkDateLessThanEqual(
        status: AttendanceStatus,
        workDate: LocalDate,
    ): List<Shift>

    fun findByWorkplaceIdOrderByWorkDateAscStartTimeAsc(workplaceId: Long): List<Shift>

    fun findByWorkplaceIdAndWorkDateBetween(workplaceId: Long, from: LocalDate, to: LocalDate): List<Shift>
}
