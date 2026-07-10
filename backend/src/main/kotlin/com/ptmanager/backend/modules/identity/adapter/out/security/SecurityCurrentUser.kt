package com.ptmanager.backend.modules.identity.adapter.out.security

import com.ptmanager.backend.modules.identity.application.port.out.CurrentUserProvider
import com.ptmanager.backend.common.BusinessError
import com.ptmanager.backend.common.BusinessException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component

@Component
class SecurityCurrentUser : CurrentUserProvider {
    override fun userId(): Long {
        val authentication = SecurityContextHolder.getContext().authentication
            ?: throw BusinessException(BusinessError.AUTHENTICATION_FAILED, "인증이 필요합니다.")
        return authentication.principal as? Long
            ?: throw BusinessException(BusinessError.AUTHENTICATION_FAILED, "인증이 필요합니다.")
    }

}
