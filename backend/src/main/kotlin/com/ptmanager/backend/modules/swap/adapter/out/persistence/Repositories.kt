package com.ptmanager.backend.modules.swap.adapter.out.persistence

import com.ptmanager.backend.modules.swap.application.port.out.SwapApplicationPort
import com.ptmanager.backend.modules.swap.application.port.out.SwapRequestPort
import com.ptmanager.backend.modules.swap.domain.SwapApplication
import com.ptmanager.backend.modules.swap.domain.SwapRequest
import com.ptmanager.backend.modules.swap.domain.SwapRequestStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Component

interface SwapRequestRepository : JpaRepository<SwapRequest, Long> {

    fun findByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long): List<SwapRequest>

    fun findByShiftId(shiftId: Long): List<SwapRequest>

    fun existsByShiftIdAndStatus(shiftId: Long, status: SwapRequestStatus): Boolean

    /** 승인: status가 expectedStatus(PENDING)일 때만 원자적으로 갱신. 영향 행 0이면 이미 처리됨. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        "update SwapRequest s set s.status = :newStatus, s.substituteId = :applicantId " +
            "where s.id = :id and s.status = :expectedStatus",
    )
    fun markApproved(
        @Param("id") id: Long,
        @Param("applicantId") applicantId: Long,
        @Param("newStatus") newStatus: SwapRequestStatus,
        @Param("expectedStatus") expectedStatus: SwapRequestStatus,
    ): Int

    /** 상태 전이(거절 등): expectedStatus일 때만 원자적으로 갱신. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update SwapRequest s set s.status = :newStatus where s.id = :id and s.status = :expectedStatus")
    fun markStatus(
        @Param("id") id: Long,
        @Param("newStatus") newStatus: SwapRequestStatus,
        @Param("expectedStatus") expectedStatus: SwapRequestStatus,
    ): Int
}

interface SwapApplicationRepository : JpaRepository<SwapApplication, Long> {

    fun findBySwapRequestId(swapRequestId: Long): List<SwapApplication>

    fun findByApplicantIdOrderByCreatedAtDesc(applicantId: Long): List<SwapApplication>

    fun existsBySwapRequestIdAndApplicantId(swapRequestId: Long, applicantId: Long): Boolean

    fun deleteBySwapRequestIdIn(swapRequestIds: Collection<Long>)
}

@Component
class SwapRequestPersistenceAdapter(private val repo: SwapRequestRepository) : SwapRequestPort {
    override fun findById(id: Long) = repo.findById(id)
    override fun findAllById(ids: Iterable<Long>): List<SwapRequest> = repo.findAllById(ids)
    override fun save(entity: SwapRequest) = repo.save(entity)
    override fun deleteAll(entities: Iterable<SwapRequest>) = repo.deleteAll(entities)
    override fun findByWorkplaceIdOrderByCreatedAtDesc(workplaceId: Long) =
        repo.findByWorkplaceIdOrderByCreatedAtDesc(workplaceId)
    override fun findByShiftId(shiftId: Long) = repo.findByShiftId(shiftId)
    override fun existsByShiftIdAndStatus(shiftId: Long, status: SwapRequestStatus) =
        repo.existsByShiftIdAndStatus(shiftId, status)
    override fun markApproved(
        id: Long,
        applicantId: Long,
        newStatus: SwapRequestStatus,
        expectedStatus: SwapRequestStatus,
    ) = repo.markApproved(id, applicantId, newStatus, expectedStatus)
    override fun markStatus(id: Long, newStatus: SwapRequestStatus, expectedStatus: SwapRequestStatus) =
        repo.markStatus(id, newStatus, expectedStatus)
}

@Component
class SwapApplicationPersistenceAdapter(private val repo: SwapApplicationRepository) : SwapApplicationPort {
    override fun save(entity: SwapApplication) = repo.save(entity)
    override fun findBySwapRequestId(swapRequestId: Long) = repo.findBySwapRequestId(swapRequestId)
    override fun findByApplicantIdOrderByCreatedAtDesc(applicantId: Long) =
        repo.findByApplicantIdOrderByCreatedAtDesc(applicantId)
    override fun existsBySwapRequestIdAndApplicantId(swapRequestId: Long, applicantId: Long) =
        repo.existsBySwapRequestIdAndApplicantId(swapRequestId, applicantId)
    override fun deleteBySwapRequestIdIn(swapRequestIds: Collection<Long>) =
        repo.deleteBySwapRequestIdIn(swapRequestIds)
}
