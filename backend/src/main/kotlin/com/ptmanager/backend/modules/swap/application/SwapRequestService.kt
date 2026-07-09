package com.ptmanager.backend.modules.swap.application

import com.ptmanager.backend.common.BusinessError
import com.ptmanager.backend.common.BusinessException
import com.ptmanager.backend.common.orNotFound
import com.ptmanager.backend.modules.identity.api.Accounts
import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.api.WorkplaceAccessGuard
import com.ptmanager.backend.modules.notification.api.NotificationType
import com.ptmanager.backend.modules.notification.api.Notifications
import com.ptmanager.backend.modules.shift.api.ShiftDeleting
import com.ptmanager.backend.modules.shift.api.ShiftResponse
import com.ptmanager.backend.modules.shift.api.Shifts
import com.ptmanager.backend.modules.swap.adapter.out.persistence.SwapApplicationRepository
import com.ptmanager.backend.modules.swap.adapter.out.persistence.SwapRequestRepository
import com.ptmanager.backend.modules.swap.domain.SwapApplication
import com.ptmanager.backend.modules.swap.domain.SwapRequest
import com.ptmanager.backend.modules.swap.domain.SwapRequestStatus
import com.ptmanager.core.WorkCore
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

@Service
class SwapRequestService(
    private val swapRequestRepository: SwapRequestRepository,
    private val swapApplicationRepository: SwapApplicationRepository,
    private val shifts: Shifts,
    private val accounts: Accounts,
    private val notificationService: Notifications,
    private val accessGuard: WorkplaceAccessGuard,
) {

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    fun beforeShiftDeletion(event: ShiftDeleting) {
        val shiftId = event.shiftId
        // 열린(PENDING) 대타 요청이 걸린 근무는 삭제할 수 없다. (ERD: ON DELETE RESTRICT)
        if (swapRequestRepository.existsByShiftIdAndStatus(shiftId, SwapRequestStatus.PENDING)) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "대타 요청이 걸려 있어 삭제할 수 없습니다.")
        }
        // 이력(APPROVED/REJECTED) 대타 요청과 그 지원들을 함께 정리한다.
        val swaps = swapRequestRepository.findByShiftId(shiftId)
        val swapIds = swaps.mapNotNull { it.id }
        if (swapIds.isNotEmpty()) {
            swapApplicationRepository.deleteBySwapRequestIdIn(swapIds)
            swapRequestRepository.deleteAll(swaps)
        }
    }

    @Transactional
    fun createSwapRequest(requesterId: Long, shiftId: Long, reason: String): SwapRequest {
        val shift = shifts.lockPublished(shiftId)
            ?: throw NoSuchElementException("Shift not found.")
        if (shift.employeeId != requesterId) {
            throw BusinessException(BusinessError.ACCESS_DENIED, "본인 근무만 대타 요청할 수 있습니다.")
        }
        accessGuard.requireMemberOf(shift.workplaceId)
        if (shift.checkedInAt != null) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "이미 출근한 근무입니다.")
        }
        // 한 근무에 열린(PENDING) 대타 요청은 최대 1건
        if (swapRequestRepository.existsByShiftIdAndStatus(shiftId, SwapRequestStatus.PENDING)) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "해당 근무에 이미 열린 대타 요청이 있습니다.")
        }
        val saved = swapRequestRepository.save(
            SwapRequest(
                workplaceId = shift.workplaceId,
                shiftId = shiftId,
                requesterId = requesterId,
                reason = reason,
                status = SwapRequestStatus.PENDING,
            ),
        )

        // 같은 매장 직원들에게 대타 요청 알림 (요청자 제외)
        val recipients = accounts.members(shift.workplaceId, UserRole.EMPLOYEE)
            .mapNotNull { it.id }
            .filter { it != requesterId }
        notificationService.notifyAll(
            recipients,
            NotificationType.SWAP_REQUEST,
            "새 대타 요청이 등록되었습니다.",
            targetType = "SWAP_REQUEST",
            targetId = saved.id,
        )
        return saved
    }

    /** view: open(지원 가능, 본인 제외) | mine(내 요청) | pending(승인 대기) */
    fun findSwapRequests(
        workplaceId: Long,
        view: String,
        currentUserId: Long,
        status: SwapRequestStatus?,
    ): List<SwapRequest> {
        accessGuard.requireMemberOf(workplaceId)
        val all = swapRequestRepository.findByWorkplaceIdOrderByCreatedAtDesc(workplaceId)
        return when (view) {
            "open" -> all.filter { it.status == SwapRequestStatus.PENDING && it.requesterId != currentUserId }
            "mine" -> all.filter { it.requesterId == currentUserId && (status == null || it.status == status) }
            "pending" -> all.filter { it.status == SwapRequestStatus.PENDING }
            else -> all
        }
    }

    fun getDetail(id: Long): SwapRequestDetail {
        val request = getRequest(id)
        accessGuard.requireMemberOf(request.workplaceId)
        val shift = shifts.find(request.shiftId)
        val applications = swapApplicationRepository.findBySwapRequestId(id)
        return SwapRequestDetail(
            id = request.id,
            workplaceId = request.workplaceId,
            shiftId = request.shiftId,
            requesterId = request.requesterId,
            substituteId = request.substituteId,
            reason = request.reason,
            status = request.status,
            createdAt = request.createdAt,
            shift = shift?.let { it.copy(employeeName = accounts.nameOf(it.employeeId)) },
            applications = toApplicationResponses(applications),
        )
    }

    fun listApplications(swapRequestId: Long): List<SwapApplicationResponse> {
        val request = getRequest(swapRequestId)
        accessGuard.requireMemberOf(request.workplaceId)
        return toApplicationResponses(swapApplicationRepository.findBySwapRequestId(swapRequestId))
    }

    fun myApplications(applicantId: Long, status: SwapRequestStatus?): List<SwapApplicationResponse> {
        val all = swapApplicationRepository.findByApplicantIdOrderByCreatedAtDesc(applicantId)
        val filtered = if (status == null) all else all.filter { it.status == status }
        return toApplicationResponses(filtered)
    }

    @Transactional
    fun apply(swapRequestId: Long, applicantId: Long): SwapApplicationResponse {
        val request = getRequest(swapRequestId)
        if (request.requesterId == applicantId) {
            throw BusinessException(BusinessError.ACCESS_DENIED, "본인 요청에는 지원할 수 없습니다.")
        }
        if (request.status != SwapRequestStatus.PENDING) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "마감된 대타 요청입니다.")
        }
        accessGuard.requireMemberOf(request.workplaceId)
        if (swapApplicationRepository.existsBySwapRequestIdAndApplicantId(swapRequestId, applicantId)) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "이미 지원한 요청입니다.")
        }
        val targetShift = shifts.lockPublished(request.shiftId)
            ?: throw NoSuchElementException("Shift not found.")
        // 더블부킹: 확정 근무 + 다른 열린 대타에 낸 PENDING 지원까지 포함해 시간 겹침 검사
        if (hasTimeConflict(targetShift, applicantId)) {
            throw BusinessException(BusinessError.INVALID_INPUT, "같은 시간대에 이미 근무/지원이 있어 지원할 수 없습니다.")
        }
        val saved = swapApplicationRepository.save(
            SwapApplication(swapRequestId = swapRequestId, applicantId = applicantId),
        )
        return toApplicationResponse(saved, accounts.nameOf(applicantId))
    }

    @Transactional
    fun approve(swapRequestId: Long, applicantId: Long): SwapRequest {
        val request = getRequest(swapRequestId)
        accessGuard.requireMemberOf(request.workplaceId)

        val targetShift = shifts.lockPublished(request.shiftId)
            ?: throw NoSuchElementException("Shift not found.")
        if (request.status != SwapRequestStatus.PENDING || targetShift.employeeId != request.requesterId ||
            targetShift.checkedInAt != null || targetShift.workplaceId != request.workplaceId
        ) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "대타 승인 가능한 근무가 아닙니다.")
        }
        val applicant = accounts.lock(applicantId)
        if (applicant?.role != UserRole.EMPLOYEE || applicant.workplaceId != request.workplaceId ||
            !swapApplicationRepository.existsBySwapRequestIdAndApplicantId(swapRequestId, applicantId)
        ) {
            throw BusinessException(BusinessError.INVALID_INPUT, "해당 매장의 지원자를 선택하세요.")
        }
        // 지원 이후 편성이나 대기 지원이 달라졌을 수 있다.
        if (hasTimeConflict(targetShift, applicantId)) {
            throw BusinessException(BusinessError.INVALID_INPUT, "대타자에게 같은 시간대 근무/지원이 있어 승인할 수 없습니다.")
        }

        // 원자적 동시성 가드: PENDING일 때만 APPROVED로 전이 (영향 행 0이면 이미 처리됨)
        val updated = swapRequestRepository.markApproved(
            swapRequestId, applicantId, SwapRequestStatus.APPROVED, SwapRequestStatus.PENDING,
        )
        if (updated == 0) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "이미 처리된 대타 요청입니다.")
        }
        // markApproved가 영속성 컨텍스트를 clear 하므로 재조회한다.
        val approved = getRequest(swapRequestId)

        val applications = swapApplicationRepository.findBySwapRequestId(swapRequestId)
        if (applications.none { it.applicantId == applicantId && it.status == SwapRequestStatus.PENDING }) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "대기 중인 지원이 없습니다.")
        }
        applications.forEach {
            it.status = if (it.applicantId == applicantId) SwapRequestStatus.APPROVED else SwapRequestStatus.REJECTED
        }

        // 근무자를 대타자로 재배정 (requester_id 는 이력 보존을 위해 변경하지 않음)
        shifts.reassign(approved.shiftId, applicantId)

        notificationService.notify(
            approved.requesterId, NotificationType.SWAP_RESULT, "대타 요청이 승인되었습니다.",
            targetType = "SWAP_REQUEST", targetId = approved.id,
        )
        notificationService.notify(
            applicantId, NotificationType.SWAP_RESULT, "대타 지원이 승인되었습니다.",
            targetType = "SWAP_REQUEST", targetId = approved.id,
        )
        return approved
    }

    @Transactional
    fun reject(id: Long): SwapRequest {
        val request = getRequest(id)
        accessGuard.requireMemberOf(request.workplaceId)

        val updated = swapRequestRepository.markStatus(
            id, SwapRequestStatus.REJECTED, SwapRequestStatus.PENDING,
        )
        if (updated == 0) {
            throw BusinessException(BusinessError.STATE_CONFLICT, "이미 처리된 대타 요청입니다.")
        }
        val rejected = getRequest(id)
        notificationService.notify(
            rejected.requesterId, NotificationType.SWAP_RESULT, "대타 요청이 거절되었습니다.",
            targetType = "SWAP_REQUEST", targetId = rejected.id,
        )
        return rejected
    }

    /** 지원자가 이미 묶여 있는 근무들: 확정 배정 근무 + 다른 열린 대타에 낸 PENDING 지원의 대상 근무. */
    private fun hasTimeConflict(target: ShiftResponse, employeeId: Long): Boolean {
        val assigned = shifts.nearby(employeeId, target.workDate)
        val pendingRequestIds = swapApplicationRepository.findByApplicantIdOrderByCreatedAtDesc(employeeId)
            .filter { it.status == SwapRequestStatus.PENDING }
            .map { it.swapRequestId }
            .distinct()
        // findById 반복 대신 두 번의 배치 조회로 대상 근무를 모은다.
        val pendingShiftIds = swapRequestRepository.findAllById(pendingRequestIds).map { it.shiftId }
        val pendingAppShifts = shifts.scheduled(pendingShiftIds)
        return (assigned + pendingAppShifts).any {
            it.id != target.id && WorkCore.conflicts(
                target.workDate, target.startTime, target.endTime,
                it.workDate, it.startTime, it.endTime,
            )
        }
    }

    private fun getRequest(id: Long): SwapRequest =
        swapRequestRepository.findById(id).orNotFound("Swap request not found.")

    private fun toApplicationResponses(applications: List<SwapApplication>): List<SwapApplicationResponse> {
        val names = accounts.namesOf(applications.map { it.applicantId })
        return applications.map { toApplicationResponse(it, names[it.applicantId]) }
    }

    // applicantName은 호출부에서 명시적으로 넘긴다. (기본인자에서 DB를 치던 N+1 함정 제거)
    private fun toApplicationResponse(
        application: SwapApplication,
        applicantName: String?,
    ): SwapApplicationResponse =
        SwapApplicationResponse(
            id = application.id,
            swapRequestId = application.swapRequestId,
            applicantId = application.applicantId,
            applicantName = applicantName,
            status = application.status,
            createdAt = application.createdAt,
        )
}
