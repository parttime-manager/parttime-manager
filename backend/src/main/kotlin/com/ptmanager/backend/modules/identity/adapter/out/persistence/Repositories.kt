package com.ptmanager.backend.modules.identity.adapter.out.persistence

import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.domain.User
import com.ptmanager.backend.modules.identity.domain.WageHistory
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.JpaRepository

interface UserRepository : JpaRepository<User, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findOneById(id: Long): User?

    fun findByEmailIgnoreCase(email: String): User?

    fun findByWorkplaceId(workplaceId: Long): List<User>

    fun findByWorkplaceIdAndRole(workplaceId: Long, role: UserRole): List<User>
}

interface WageHistoryRepository : JpaRepository<WageHistory, Long> {
    fun findByWorkplaceIdAndEmployeeIdInOrderByEffectiveFromDesc(
        workplaceId: Long, ids: Collection<Long>,
    ): List<WageHistory>
}
