package com.ptmanager.backend.modules.identity.application

import com.ptmanager.backend.common.BusinessError
import com.ptmanager.backend.common.BusinessException
import com.ptmanager.backend.modules.identity.api.WorkplaceAccessGuard
import com.ptmanager.backend.modules.identity.adapter.out.persistence.UserRepository
import com.ptmanager.backend.modules.identity.adapter.out.security.SecurityCurrentUser
import org.springframework.stereotype.Component

/**
 * 멀티테넌트 접근 제어. "지금 로그인한 사용자가 해당 매장의 멤버인가"를 검증한다.
 * RBAC(@PreAuthorize, 역할)과 별개로, 다른 매장의 데이터에 접근하는 것을 막는다.
 *
 * 현재 사용자 식별은 SecurityContext(JwtAuthenticationFilter가 주입한 principal=userId)에서 가져온다.
 */
@Component
class MemberAccess(
    private val currentUser: SecurityCurrentUser,
    private val userRepository: UserRepository,
) : WorkplaceAccessGuard {

    override fun currentUserId(): Long = currentUser.userId()

    override fun currentWorkplaceId(): Long {
        val user = userRepository.findById(currentUserId())
            .orElseThrow { BusinessException(BusinessError.AUTHENTICATION_FAILED, "사용자를 찾을 수 없습니다.") }
        return user.workplaceId
            ?: throw BusinessException(BusinessError.ACCESS_DENIED, "소속 매장이 없습니다.")
    }

    /** 현재 사용자가 해당 매장 소속이 아니면 403. */
    override fun requireMemberOf(workplaceId: Long) {
        if (currentWorkplaceId() != workplaceId) {
            throw BusinessException(BusinessError.ACCESS_DENIED, "해당 매장에 접근 권한이 없습니다.")
        }
    }
}
