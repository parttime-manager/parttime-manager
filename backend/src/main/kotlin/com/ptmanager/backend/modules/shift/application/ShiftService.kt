package com.ptmanager.backend.modules.shift.application

import com.ptmanager.backend.common.BusinessError
import com.ptmanager.backend.common.BusinessException
import com.ptmanager.backend.modules.identity.api.Accounts
import com.ptmanager.backend.modules.identity.api.wageOn
import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.api.WorkplaceAccessGuard
import com.ptmanager.backend.modules.notification.api.NotificationType
import com.ptmanager.backend.modules.notification.api.Notifications
import com.ptmanager.backend.modules.shift.api.AttendanceStatus
import com.ptmanager.backend.modules.shift.api.ShiftDeleting
import com.ptmanager.backend.modules.shift.api.ShiftResponse
import com.ptmanager.backend.modules.shift.application.port.out.ShiftPort
import com.ptmanager.backend.modules.shift.domain.Shift
import com.ptmanager.backend.modules.shift.domain.AttendanceCorrection
import com.ptmanager.backend.modules.shift.application.port.out.AttendanceCorrectionPort
import com.ptmanager.backend.modules.workplace.api.Workplaces
import com.ptmanager.core.WorkCore
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.springframework.context.ApplicationEventPublisher
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ShiftService(
    private val corrections: AttendanceCorrectionPort,
    private val shiftRepository: ShiftPort,
    private val accounts: Accounts,
    private val events: ApplicationEventPublisher,
    private val notificationService: Notifications,
    private val accessGuard: WorkplaceAccessGuard,
    private val workplaces: Workplaces,
) {

    fun findShifts(
        workplaceId: Long?,
        employeeId: Long?,
        from: LocalDate?,
        to: LocalDate?,
        status: AttendanceStatus?,
    ): List<ShiftResponse> {
        if (workplaceId != null) {
            accessGuard.requireMemberOf(workplaceId)
        }
        if (employeeId != null && employeeId != accessGuard.currentUserId()) {
            val target = accounts.find(employeeId)
                ?: throw NoSuchElementException("User not found.")
            accessGuard.requireMemberOf(
                target.workplaceId
                    ?: throw BusinessException(BusinessError.ACCESS_DENIED, "해당 직원에 접근 권한이 없습니다."),
            )
        }
        val base = when {
            employeeId != null ->
                shiftRepository.findByEmployeeIdOrderByWorkDateAscStartTimeAsc(employeeId)
            workplaceId != null && from != null && to != null ->
                shiftRepository.findByWorkplaceIdAndWorkDateBetween(workplaceId, from, to)
            workplaceId != null ->
                shiftRepository.findByWorkplaceIdOrderByWorkDateAscStartTimeAsc(workplaceId)
            else -> emptyList()
        }
        // 날짜 범위는 모든 조회 경로에 일괄 적용한다. (employee 조회에서도 from/to가 반영되도록)
        val current = accessGuard.currentWorkplaceId()
        val employer = viewerIsEmployer()
        val shifts = base.filter {
            it.workplaceId == current && (from == null || !it.workDate.isBefore(from)) &&
                (to == null || !it.workDate.isAfter(to)) &&
                (status == null || it.attendanceStatus == status) &&
                (employer || it.published)
        }

        val ids = shifts.map { it.employeeId }.distinct()
        val profiles = accounts.profiles(ids).associateBy { it.id }
        val rates = accounts.wages(current, ids)
        val viewer = accessGuard.currentUserId()
        return shifts.map { shift ->
            val profile = profiles[shift.employeeId]
            val response = ShiftResponse.from(shift, profile?.name)
            if (profile == null || (!employer && viewer != shift.employeeId)) response else {
                val wage = rates[shift.employeeId].wageOn(shift.workDate, profile.hourlyWage)
                response.copy(estimatedPay = estimatedPayOf(shift, wage))
            }
        }
    }

    fun getShiftDetail(id: Long): ShiftResponse {
        val shift = getShift(id)
        return shift.toResponse().copy(
            workplaceName = workplaces.nameOf(shift.workplaceId),
            coworkers = coworkersOf(shift),
            estimatedPay = estimatedPayOf(shift),
        )
    }

    /** 같은 매장·같은 날짜의 다른 근무자 이름(중복 제거). 본인 제외. */
    private fun coworkersOf(shift: Shift): List<String> {
        val employer = viewerIsEmployer()
        val others = shiftRepository
            .findByWorkplaceIdAndWorkDateBetween(shift.workplaceId, shift.workDate, shift.workDate)
            .filter { (employer || it.published) && it.id != shift.id && it.employeeId != shift.employeeId }
        val names = accounts.namesOf(others.map { it.employeeId })
        return others.mapNotNull { names[it.employeeId] }.distinct()
    }

    /** 시급 × 편성 근무시간(분). */
    private fun estimatedPayOf(shift: Shift): Int? {
        if (!viewerIsEmployer() && accessGuard.currentUserId() != shift.employeeId) return null
        val wage = accounts.find(shift.employeeId)?.hourlyWage ?: return null
        val rates = accounts.wages(shift.workplaceId, listOf(shift.employeeId))
        return estimatedPayOf(shift, rates[shift.employeeId].wageOn(shift.workDate, wage))
    }

    private fun estimatedPayOf(shift: Shift, wage: Int): Int {
        val minutes = WorkCore.minutes(shift.startTime, shift.endTime)
        return Math.toIntExact(WorkCore.pay(minutes, wage))
    }

    @Transactional
    fun create(
        workplaceId: Long,
        employeeId: Long,
        workDate: LocalDate,
        startTime: LocalTime,
        endTime: LocalTime,
    ): ShiftResponse {
        accessGuard.requireMemberOf(workplaceId)
        requireEmployeeInWorkplace(employeeId, workplaceId)
        requireNoOverlap(employeeId, workDate, startTime, endTime, excludeShiftId = null)
        // 초안(published=false)으로 저장. 알림은 '발행' 시점에 한 번만 보낸다.
        val shift = shiftRepository.save(
            Shift(
                workplaceId = workplaceId,
                employeeId = employeeId,
                workDate = workDate,
                startTime = startTime,
                endTime = endTime,
                published = false,
            ),
        )
        return shift.toResponse()
    }

    @Transactional
    fun update(
        id: Long,
        employeeId: Long?,
        workDate: LocalDate?,
        startTime: LocalTime?,
        endTime: LocalTime?,
    ): ShiftResponse {
        val shift = getShift(id, lock = true)
        requireNoCorrection(shift)
        requireEmployeeInWorkplace(employeeId ?: shift.employeeId, shift.workplaceId)
        if (shift.published && (
                employeeId != null && employeeId != shift.employeeId ||
                workDate != null && workDate != shift.workDate ||
                startTime != null && startTime != shift.startTime ||
                endTime != null && endTime != shift.endTime
            )) shift.scheduleChanges++
        employeeId?.let { shift.employeeId = it }
        workDate?.let { shift.workDate = it }
        startTime?.let { shift.startTime = it }
        endTime?.let { shift.endTime = it }
        requireNoOverlap(shift.employeeId, shift.workDate, shift.startTime, shift.endTime, excludeShiftId = shift.id)
        // 초안 수정은 조용히, 이미 발행된 근무를 바꾼 경우에만 변경 알림.
        if (shift.published) {
            notificationService.notify(
                shift.employeeId,
                NotificationType.SCHEDULE_CHANGED,
                "근무 편성이 변경되었습니다.",
                targetType = "SHIFT",
                targetId = shift.id,
            )
        }
        return shift.toResponse()
    }

    /**
     * 지정 주(from~to)의 초안 근무를 발행한다. 발행된 직원마다 알림을 1건만 보내 도배를 막는다.
     * @return 발행된 근무 수
     */
    @Transactional
    fun publish(workplaceId: Long, from: LocalDate, to: LocalDate): Int {
        accessGuard.requireMemberOf(workplaceId)
        val drafts = shiftRepository.findByWorkplaceIdAndWorkDateBetween(workplaceId, from, to)
            .filter { !it.published }
        drafts.forEach { it.published = true }
        drafts.map { it.employeeId }.distinct().forEach { employeeId ->
            notificationService.notify(
                employeeId,
                NotificationType.SCHEDULE_CHANGED,
                "새 근무표가 발행되었습니다.",
                targetType = "SHIFT",
                targetId = null,
            )
        }
        return drafts.size
    }

    @Transactional
    fun delete(id: Long) {
        val shift = getShift(id, lock = true)
        requireNoCorrection(shift)
        val shiftId = shift.id!!
        events.publishEvent(ShiftDeleting(shiftId))
        shiftRepository.delete(shift)
    }

    private fun requireNoCorrection(shift: Shift) {
        if (corrections.existsByShiftId(shift.id!!)) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "근태 정정 이력이 있는 근무는 수정하거나 삭제할 수 없습니다.")
        }
    }

    fun correctionHistory(id: Long): List<CorrectionResponse> {
        val shift = getShift(id)
        val employer = viewerIsEmployer()
        if (!employer && shift.employeeId != accessGuard.currentUserId()) {
            throw BusinessException(BusinessError.ACCESS_DENIED, "본인 근태만 조회할 수 있습니다.")
        }
        return corrections.findByShiftIdOrderByIdDesc(id)
            .filter { employer || it.employeeId == shift.employeeId }.map { it.response() }
    }

    @Transactional
    fun requestCorrection(id: Long, req: CorrectionRequest): CorrectionResponse {
        val shift = getOwnShift(id, accessGuard.currentUserId(), "정정")
        val zone = ZoneId.of("Asia/Seoul")
        val now = Instant.now()
        require(shift.published && !scheduledEnd(shift).atZone(zone).toInstant().isAfter(now)) {
            "종료된 발행 근무만 정정할 수 있습니다."
        }
        require(shift.checkedInAt == null || shift.checkedOutAt == null) { "이미 출퇴근 기록이 있습니다." }
        require(req.reason.isNotBlank() && req.reason.length <= 300) { "사유를 300자 이내로 입력하세요." }
        val start = shift.workDate.atTime(req.startTime).atZone(zone).toInstant()
        val end = WorkCore.scheduledEnd(shift.workDate, req.startTime, req.endTime).atZone(zone).toInstant()
        require(req.startTime != req.endTime && !end.isAfter(now)) { "실제 출퇴근 시각을 확인하세요." }
        if (corrections.existsByShiftIdAndApprovedIsNull(id)) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "정정 요청이 처리 중입니다.")
        }
        return corrections.save(AttendanceCorrection(
            shiftId = id, employeeId = shift.employeeId, previousIn = shift.checkedInAt, previousOut = shift.checkedOutAt,
            requestedIn = start, requestedOut = end, reason = req.reason.trim(),
        )).response()
    }

    @Transactional
    fun decideCorrection(id: Long, correctionId: Long, approve: Boolean): CorrectionResponse {
        val shift = getShift(id, lock = true)
        val entry = corrections.findById(correctionId).orElse(null)?.takeIf { it.shiftId == id }
            ?: throw NoSuchElementException("정정 요청을 찾을 수 없습니다.")
        if (entry.approved != null) throw BusinessException(BusinessError.STATE_CONFLICT, "이미 처리한 요청입니다.")
        if (approve) {
            if (!shift.published || shift.employeeId != entry.employeeId ||
                shift.checkedInAt != entry.previousIn || shift.checkedOutAt != entry.previousOut
            ) throw BusinessException(BusinessError.STATE_CONFLICT, "근무자나 출퇴근 기록이 변경되었습니다.")
            shift.checkedInAt = entry.requestedIn
            shift.checkedOutAt = entry.requestedOut
            shift.attendanceStatus = attendanceAt(shift, entry.requestedIn)
        }
        entry.approved = approve
        entry.decidedBy = accessGuard.currentUserId()
        entry.decidedAt = Instant.now()
        return entry.response()
    }

    private fun AttendanceCorrection.response() = CorrectionResponse(
        id!!, employeeId, previousIn, previousOut, requestedIn, requestedOut, reason, requestedAt, approved, decidedBy, decidedAt,
    )

    private fun attendanceAt(shift: Shift, time: Instant): AttendanceStatus {
        val start = shift.workDate.atTime(shift.startTime).atZone(ZoneId.of("Asia/Seoul")).toInstant()
        return if (time.isAfter(start)) AttendanceStatus.LATE else AttendanceStatus.PRESENT
    }

    @Transactional
    fun checkIn(shiftId: Long, currentUserId: Long, qrToken: String): ShiftResponse {
        val shift = getOwnShift(shiftId, currentUserId, "출근")
        workplaces.verifyQr(shift.workplaceId, qrToken)
        if (shift.checkedInAt != null) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "이미 출근 처리된 근무입니다.")
        }

        val now = Instant.now()
        shift.checkedInAt = now
        // checked_in_at 과 start_time 비교로 PRESENT/LATE 판정 (결근 ABSENT는 배치가 담당)
        shift.attendanceStatus = attendanceAt(shift, now)

        return shift.toResponse()
    }

    @Transactional
    fun checkOut(shiftId: Long, currentUserId: Long, qrToken: String): ShiftResponse {
        val shift = getOwnShift(shiftId, currentUserId, "퇴근")
        if (shift.checkedInAt == null) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "출근하지 않은 근무입니다.")
        }
        if (shift.checkedOutAt != null) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "이미 퇴근 처리된 근무입니다.")
        }
        workplaces.verifyQr(shift.workplaceId, qrToken)

        shift.checkedOutAt = Instant.now()
        return shift.toResponse()
    }

    /**
     * 근무 종료 시각이 지났는데도 체크인하지 않은(SCHEDULED) 근무를 결근(ABSENT) 처리한다.
     * ponytail: 매일 04시 1회. 실시간 결근 반영이 필요하면 주기를 줄이거나 조회 시점에 판정.
     */
    @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
    @Transactional
    fun markAbsentees() {
        val now = Instant.now()
        val candidates = shiftRepository.findByPublishedTrueAndAttendanceStatusAndWorkDateLessThanEqual(
            AttendanceStatus.SCHEDULED,
            LocalDate.now(ZoneId.of("Asia/Seoul")),
        )
        for (shift in candidates) {
            if (now.isAfter(scheduledEnd(shift).atZone(ZoneId.of("Asia/Seoul")).toInstant())) {
                shift.attendanceStatus = AttendanceStatus.ABSENT
            }
        }
        // JPA dirty checking이 트랜잭션 커밋 시 반영한다.
    }

    /** 편성 종료 시각. 야간 교대(end ≤ start)는 익일 종료로 보정. */
    private fun scheduledEnd(shift: Shift): LocalDateTime =
        WorkCore.scheduledEnd(shift.workDate, shift.startTime, shift.endTime)

    /** 표시용 근무자 이름을 채운 응답. */
    private fun Shift.toResponse(): ShiftResponse =
        ShiftResponse.from(this, accounts.nameOf(employeeId))

    private fun getShift(id: Long, lock: Boolean = false): Shift {
        val shift = (if (lock) shiftRepository.findOneById(id) else shiftRepository.findById(id).orElse(null))
            ?: throw NoSuchElementException("Shift not found.")
        accessGuard.requireMemberOf(shift.workplaceId)
        if (!shift.published && !viewerIsEmployer()) throw NoSuchElementException("Shift not found.")
        return shift
    }

    /** 본인 근무만 출퇴근 체크할 수 있다. */
    private fun getOwnShift(id: Long, currentUserId: Long, action: String): Shift {
        val shift = getShift(id, lock = true)
        if (shift.employeeId != currentUserId) {
            throw BusinessException(BusinessError.ACCESS_DENIED, "본인 근무만 $action 체크할 수 있습니다.")
        }
        return shift
    }

    private fun viewerIsEmployer(): Boolean =
        accounts.find(accessGuard.currentUserId())?.role == UserRole.EMPLOYER

    private fun requireNoOverlap(
        employeeId: Long,
        workDate: LocalDate,
        start: LocalTime,
        end: LocalTime,
        excludeShiftId: Long?,
    ) {
        val conflict = shiftRepository.nearbyShifts(employeeId, workDate).any {
            it.id != excludeShiftId && WorkCore.conflicts(workDate, start, end, it.workDate, it.startTime, it.endTime)
        }
        if (conflict) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "이미 편성된 근무와 시간이 겹칩니다.")
        }
    }

    private fun requireEmployeeInWorkplace(employeeId: Long, workplaceId: Long) {
        val employee = accounts.lock(employeeId)
            ?: throw BusinessException(BusinessError.INVALID_INPUT, "직원을 찾을 수 없습니다.")
        if (employee.workplaceId != workplaceId || employee.role != UserRole.EMPLOYEE) {
            throw BusinessException(BusinessError.INVALID_INPUT, "해당 매장 소속 직원이 아닙니다.")
        }
    }

}

/** Shifts last at most one day, so only the two adjacent dates can also overlap. */
internal fun ShiftPort.nearbyShifts(employeeId: Long, date: LocalDate): List<Shift> =
    findByEmployeeIdAndWorkDateBetween(employeeId, date.minusDays(1), date.plusDays(1))
