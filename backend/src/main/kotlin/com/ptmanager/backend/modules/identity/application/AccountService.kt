package com.ptmanager.backend.modules.identity.application

import com.ptmanager.backend.common.orNotFound
import com.ptmanager.backend.modules.identity.api.Accounts
import com.ptmanager.backend.modules.identity.api.UserResponse
import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.adapter.out.persistence.UserRepository
import com.ptmanager.backend.modules.identity.application.user.from
import java.time.Instant
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AccountService(private val users: UserRepository) : Accounts {
    override fun find(id: Long) = users.findById(id).orElse(null)?.let { UserResponse.from(it) }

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
        member(workplaceId, userId).workplaceId = null
    }

    @Transactional
    override fun changeWage(workplaceId: Long, userId: Long, hourlyWage: Int): UserResponse {
        val user = member(workplaceId, userId)
        user.hourlyWage = hourlyWage
        users.flush()
        return UserResponse.from(user)
    }

    @Transactional
    override fun markNoticesRead(userId: Long, at: Instant) {
        user(userId).lastReadNoticeAt = at
    }

    private fun user(id: Long) = users.findById(id).orNotFound("User not found.")

    private fun member(workplaceId: Long, userId: Long) =
        user(userId).takeIf { it.workplaceId == workplaceId } ?: throw NoSuchElementException("User not found.")
}
