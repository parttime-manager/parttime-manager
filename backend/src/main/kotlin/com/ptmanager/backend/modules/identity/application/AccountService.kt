package com.ptmanager.backend.modules.identity.application

import com.ptmanager.backend.common.orNotFound
import com.ptmanager.backend.modules.identity.api.Accounts
import com.ptmanager.backend.modules.identity.api.UserResponse
import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.adapter.out.persistence.UserRepository
import com.ptmanager.backend.modules.identity.application.user.from
import com.ptmanager.backend.modules.identity.api.WageRate
import com.ptmanager.backend.modules.identity.domain.WageHistory
import com.ptmanager.backend.modules.identity.adapter.out.persistence.WageHistoryRepository
import java.time.LocalDate
import java.time.ZoneId
import java.time.Instant
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AccountService(private val users: UserRepository, private val history: WageHistoryRepository) : Accounts {
    override fun find(id: Long) = users.findById(id).orElse(null)?.let { UserResponse.from(it) }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    override fun lock(id: Long) = users.findOneById(id)?.let { UserResponse.from(it) }

    override fun profiles(ids: Iterable<Long>) = users.findAllById(ids).map { UserResponse.from(it) }

    override fun members(workplaceId: Long, role: UserRole?): List<UserResponse> {
        val members = if (role == null) {
            users.findByWorkplaceId(workplaceId)
        } else {
            users.findByWorkplaceIdAndRole(workplaceId, role)
        }
        return members.map { UserResponse.from(it) }
    }

    @Transactional
    override fun assign(userId: Long, workplaceId: Long) {
        user(userId).workplaceId = workplaceId
    }

    @Transactional
    override fun remove(workplaceId: Long, userId: Long) {
        val user = member(workplaceId, userId)
        latestOrInitial(workplaceId, userId, user.hourlyWage)
        user.workplaceId = null
    }

    override fun wages(workplaceId: Long, ids: Collection<Long>) =
        history.findByWorkplaceIdAndEmployeeIdInOrderByEffectiveFromDesc(workplaceId, ids)
            .groupBy({ it.employeeId }, { WageRate(it.effectiveFrom, it.hourlyWage) })

    @Transactional
    override fun changeWage(workplaceId: Long, userId: Long, hourlyWage: Int): UserResponse {
        val user = member(workplaceId, userId)
        require(hourlyWage >= 0)
        val today = LocalDate.now(ZoneId.of("Asia/Seoul"))
        val latest = latestOrInitial(workplaceId, userId, user.hourlyWage)
        if (latest.effectiveFrom == today) {
            latest.hourlyWage = hourlyWage
        } else {
            history.save(WageHistory(null, workplaceId, userId, today, hourlyWage))
        }
        user.hourlyWage = hourlyWage
        users.flush()
        return UserResponse.from(user)
    }

    @Transactional
    override fun markNoticesRead(userId: Long, at: Instant) {
        user(userId).lastReadNoticeAt = at
    }

    private fun latestOrInitial(workplaceId: Long, userId: Long, wage: Int) =
        history.findByWorkplaceIdAndEmployeeIdInOrderByEffectiveFromDesc(workplaceId, listOf(userId)).firstOrNull()
            ?: history.save(WageHistory(null, workplaceId, userId, LocalDate.of(1, 1, 1), wage))

    private fun user(id: Long) = users.findById(id).orNotFound("User not found.")

    private fun member(workplaceId: Long, userId: Long) =
        users.findOneById(userId)?.takeIf { it.workplaceId == workplaceId } ?: throw NoSuchElementException("User not found.")
}
