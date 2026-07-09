package com.ptmanager.backend.modules.identity.adapter.out.persistence

import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.domain.User
import org.springframework.data.jpa.repository.JpaRepository

interface UserRepository : JpaRepository<User, Long> {

    fun findByEmailIgnoreCase(email: String): User?

    fun findByWorkplaceId(workplaceId: Long): List<User>

    fun findByWorkplaceIdAndRole(workplaceId: Long, role: UserRole): List<User>
}
