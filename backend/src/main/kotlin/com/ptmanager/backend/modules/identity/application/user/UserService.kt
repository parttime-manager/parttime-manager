package com.ptmanager.backend.modules.identity.application.user

import com.ptmanager.backend.common.orNotFound
import com.ptmanager.backend.modules.identity.adapter.out.persistence.UserRepository
import com.ptmanager.backend.modules.identity.domain.User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class UserService(
    private val userRepository: UserRepository,
) {

    @Transactional
    fun updateProfile(userId: Long, name: String): User {
        val user = userRepository.findById(userId)
            .orNotFound("User not found.")
        user.name = name
        return user
    }
}
