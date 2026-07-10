package com.ptmanager.backend.modules.shift.adapter.out.persistence

import com.ptmanager.backend.modules.shift.api.AttendanceStatus
import com.ptmanager.backend.modules.shift.application.port.out.AttendanceCorrectionPort
import com.ptmanager.backend.modules.shift.application.port.out.ShiftPort
import com.ptmanager.backend.modules.shift.domain.AttendanceCorrection
import com.ptmanager.backend.modules.shift.domain.Shift
import java.time.LocalDate
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Component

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

@Component
class ShiftPersistenceAdapter(private val repo: ShiftRepository) : ShiftPort {
    override fun findById(id: Long) = repo.findById(id)
    override fun findAllById(ids: Iterable<Long>): List<Shift> = repo.findAllById(ids)
    override fun findOneById(id: Long) = repo.findOneById(id)
    override fun save(entity: Shift) = repo.save(entity)
    override fun delete(entity: Shift) = repo.delete(entity)
    override fun findByEmployeeIdOrderByWorkDateAscStartTimeAsc(employeeId: Long) =
        repo.findByEmployeeIdOrderByWorkDateAscStartTimeAsc(employeeId)
    override fun findByEmployeeIdAndWorkDateBetween(employeeId: Long, from: LocalDate, to: LocalDate) =
        repo.findByEmployeeIdAndWorkDateBetween(employeeId, from, to)
    override fun findByPublishedTrueAndAttendanceStatusAndWorkDateLessThanEqual(
        status: AttendanceStatus,
        workDate: LocalDate,
    ) = repo.findByPublishedTrueAndAttendanceStatusAndWorkDateLessThanEqual(status, workDate)
    override fun findByWorkplaceIdOrderByWorkDateAscStartTimeAsc(workplaceId: Long) =
        repo.findByWorkplaceIdOrderByWorkDateAscStartTimeAsc(workplaceId)
    override fun findByWorkplaceIdAndWorkDateBetween(workplaceId: Long, from: LocalDate, to: LocalDate) =
        repo.findByWorkplaceIdAndWorkDateBetween(workplaceId, from, to)
}

@Component
class AttendanceCorrectionPersistenceAdapter(
    private val repo: AttendanceCorrectionRepository,
) : AttendanceCorrectionPort {
    override fun findById(id: Long) = repo.findById(id)
    override fun save(entity: AttendanceCorrection) = repo.save(entity)
    override fun findByShiftIdOrderByIdDesc(shiftId: Long) = repo.findByShiftIdOrderByIdDesc(shiftId)
    override fun existsByShiftId(shiftId: Long) = repo.existsByShiftId(shiftId)
    override fun existsByShiftIdAndApprovedIsNull(shiftId: Long) = repo.existsByShiftIdAndApprovedIsNull(shiftId)
}
