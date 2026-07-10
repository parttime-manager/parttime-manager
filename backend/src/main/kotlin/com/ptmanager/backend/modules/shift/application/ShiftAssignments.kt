package com.ptmanager.backend.modules.shift.application

import com.ptmanager.backend.common.BusinessError
import com.ptmanager.backend.common.BusinessException
import com.ptmanager.backend.common.orNotFound
import com.ptmanager.backend.modules.shift.application.port.out.AttendanceCorrectionPort
import com.ptmanager.backend.modules.shift.api.ShiftResponse
import com.ptmanager.backend.modules.shift.api.Shifts
import com.ptmanager.backend.modules.shift.application.port.out.ShiftPort
import com.ptmanager.backend.modules.shift.domain.Shift
import java.time.LocalDate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

@Service
class ShiftAssignments(
    private val shifts: ShiftPort,
    private val corrections: AttendanceCorrectionPort,
) : Shifts {
    override fun find(id: Long) = shifts.findById(id).orElse(null)?.takeIf { it.published }?.let { ShiftResponse.from(it, null) }

    @Transactional(propagation = Propagation.MANDATORY)
    override fun lockPublished(id: Long): ShiftResponse? {
        val shift = shifts.findOneById(id)?.takeIf { it.published } ?: return null
        if (corrections.existsByShiftId(id)) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "근태 정정 이력이 있는 근무입니다.")
        }
        return ShiftResponse.from(shift, null)
    }

    override fun scheduled(ids: Collection<Long>) = shifts.findAllById(ids).snapshots()

    override fun nearby(employeeId: Long, date: LocalDate) = shifts.nearbyShifts(employeeId, date).snapshots()

    override fun forPayroll(workplaceId: Long, from: LocalDate, to: LocalDate) =
        shifts.findByWorkplaceIdAndWorkDateBetween(workplaceId, from, to).snapshots()

    @Transactional(propagation = Propagation.MANDATORY)
    override fun reassign(id: Long, employeeId: Long) {
        val shift = shifts.findById(id).orNotFound("Shift not found.")
        if (shift.published && shift.employeeId != employeeId) shift.scheduleChanges++
        shift.employeeId = employeeId
    }

    private fun List<Shift>.snapshots() = map { ShiftResponse.from(it, null) }
}
