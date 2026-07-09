package com.ptmanager.backend.modules.identity.application.user

import com.ptmanager.backend.modules.identity.api.UserResponse
import com.ptmanager.backend.modules.identity.domain.User
import jakarta.validation.constraints.NotBlank

data class UpdateProfileRequest(
    @field:NotBlank val name: String,
)

internal fun UserResponse.Companion.from(entity: User): UserResponse = UserResponse(
    id = entity.id,
    email = entity.email,
    name = entity.name,
    role = entity.role,
    workplaceId = entity.workplaceId,
    hourlyWage = entity.hourlyWage,
    lastReadNoticeAt = entity.lastReadNoticeAt,
    createdAt = entity.createdAt,
    updatedAt = entity.updatedAt,
)
