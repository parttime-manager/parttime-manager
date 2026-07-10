package com.ptmanager.backend.modules.identity.application.port.out

import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.domain.User
import com.ptmanager.backend.modules.identity.domain.WageHistory
import java.util.Optional

interface UserPort {
    fun findById(id: Long): Optional<User>
    fun findAllById(ids: Iterable<Long>): List<User>
    fun findOneById(id: Long): User?
    fun findByEmailIgnoreCase(email: String): User?
    fun findByWorkplaceId(workplaceId: Long): List<User>
    fun findByWorkplaceIdAndRole(workplaceId: Long, role: UserRole): List<User>
    fun save(entity: User): User
    fun flush()
}

interface WageHistoryPort {
    fun findByWorkplaceIdAndEmployeeIdInOrderByEffectiveFromDesc(
        workplaceId: Long,
        ids: Collection<Long>,
    ): List<WageHistory>
    fun save(entity: WageHistory): WageHistory
}
