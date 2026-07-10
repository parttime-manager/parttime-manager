package com.ptmanager.backend.modules.workplace.adapter.out.persistence

import com.ptmanager.backend.modules.workplace.application.port.out.JoinRequestPort
import com.ptmanager.backend.modules.workplace.application.port.out.WorkplacePort
import com.ptmanager.backend.modules.workplace.domain.JoinRequest
import com.ptmanager.backend.modules.workplace.domain.JoinRequestStatus
import com.ptmanager.backend.modules.workplace.domain.Workplace
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Component

interface WorkplaceRepository : JpaRepository<Workplace, Long> {

    fun findByInviteCode(inviteCode: String): Workplace?

    fun existsByInviteCode(inviteCode: String): Boolean
}

interface JoinRequestRepository : JpaRepository<JoinRequest, Long> {

    fun findByWorkplaceIdAndStatusOrderByCreatedAtDesc(
        workplaceId: Long,
        status: JoinRequestStatus,
    ): List<JoinRequest>

    fun existsByWorkplaceIdAndUserIdAndStatus(
        workplaceId: Long,
        userId: Long,
        status: JoinRequestStatus,
    ): Boolean

    /** 상태 전이(승인/거절): expectedStatus(PENDING)일 때만 원자적으로 갱신. 영향 행 0이면 이미 처리됨. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update JoinRequest j set j.status = :newStatus where j.id = :id and j.status = :expectedStatus")
    fun markStatus(
        @Param("id") id: Long,
        @Param("newStatus") newStatus: JoinRequestStatus,
        @Param("expectedStatus") expectedStatus: JoinRequestStatus,
    ): Int
}

@Component
class WorkplacePersistenceAdapter(private val repo: WorkplaceRepository) : WorkplacePort {
    override fun findById(id: Long) = repo.findById(id)
    override fun existsById(id: Long) = repo.existsById(id)
    override fun findByInviteCode(inviteCode: String) = repo.findByInviteCode(inviteCode)
    override fun existsByInviteCode(inviteCode: String) = repo.existsByInviteCode(inviteCode)
    override fun save(entity: Workplace) = repo.save(entity)
}

@Component
class JoinRequestPersistenceAdapter(private val repo: JoinRequestRepository) : JoinRequestPort {
    override fun findById(id: Long) = repo.findById(id)
    override fun save(entity: JoinRequest) = repo.save(entity)
    override fun findByWorkplaceIdAndStatusOrderByCreatedAtDesc(workplaceId: Long, status: JoinRequestStatus) =
        repo.findByWorkplaceIdAndStatusOrderByCreatedAtDesc(workplaceId, status)
    override fun existsByWorkplaceIdAndUserIdAndStatus(
        workplaceId: Long,
        userId: Long,
        status: JoinRequestStatus,
    ) = repo.existsByWorkplaceIdAndUserIdAndStatus(workplaceId, userId, status)
    override fun markStatus(id: Long, newStatus: JoinRequestStatus, expectedStatus: JoinRequestStatus) =
        repo.markStatus(id, newStatus, expectedStatus)
}
