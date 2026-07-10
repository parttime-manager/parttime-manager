package com.ptmanager.backend.modules.identity.adapter.out.persistence

import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.application.port.out.UserPort
import com.ptmanager.backend.modules.identity.application.port.out.WageHistoryPort
import com.ptmanager.backend.modules.identity.domain.User
import com.ptmanager.backend.modules.identity.domain.WageHistory
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.stereotype.Component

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

@Component
class UserPersistenceAdapter(private val repo: UserRepository) : UserPort {
    override fun findById(id: Long) = repo.findById(id)
    override fun findAllById(ids: Iterable<Long>): List<User> = repo.findAllById(ids)
    override fun findOneById(id: Long) = repo.findOneById(id)
    override fun findByEmailIgnoreCase(email: String) = repo.findByEmailIgnoreCase(email)
    override fun findByWorkplaceId(workplaceId: Long) = repo.findByWorkplaceId(workplaceId)
    override fun findByWorkplaceIdAndRole(workplaceId: Long, role: UserRole) =
        repo.findByWorkplaceIdAndRole(workplaceId, role)
    override fun save(entity: User) = repo.save(entity)
    override fun flush() = repo.flush()
}

@Component
class WageHistoryPersistenceAdapter(private val repo: WageHistoryRepository) : WageHistoryPort {
    override fun findByWorkplaceIdAndEmployeeIdInOrderByEffectiveFromDesc(
        workplaceId: Long,
        ids: Collection<Long>,
    ) = repo.findByWorkplaceIdAndEmployeeIdInOrderByEffectiveFromDesc(workplaceId, ids)
    override fun save(entity: WageHistory) = repo.save(entity)
}
