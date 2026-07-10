package com.ptmanager.backend.modules.workplace.application.port.out

import com.ptmanager.backend.modules.workplace.domain.JoinRequest
import com.ptmanager.backend.modules.workplace.domain.JoinRequestStatus
import com.ptmanager.backend.modules.workplace.domain.Workplace
import java.util.Optional

interface WorkplacePort {
    fun findById(id: Long): Optional<Workplace>
    fun existsById(id: Long): Boolean
    fun findByInviteCode(inviteCode: String): Workplace?
    fun existsByInviteCode(inviteCode: String): Boolean
    fun save(entity: Workplace): Workplace
}

interface JoinRequestPort {
    fun findById(id: Long): Optional<JoinRequest>
    fun save(entity: JoinRequest): JoinRequest
    fun findByWorkplaceIdAndStatusOrderByCreatedAtDesc(
        workplaceId: Long,
        status: JoinRequestStatus,
    ): List<JoinRequest>
    fun existsByWorkplaceIdAndUserIdAndStatus(
        workplaceId: Long,
        userId: Long,
        status: JoinRequestStatus,
    ): Boolean
    fun markStatus(id: Long, newStatus: JoinRequestStatus, expectedStatus: JoinRequestStatus): Int
}
