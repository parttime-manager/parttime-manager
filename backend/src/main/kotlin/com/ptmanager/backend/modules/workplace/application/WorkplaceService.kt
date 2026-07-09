package com.ptmanager.backend.modules.workplace.application

import com.ptmanager.backend.common.BusinessError
import com.ptmanager.backend.common.BusinessException
import com.ptmanager.backend.common.orNotFound
import com.ptmanager.backend.modules.identity.api.Accounts
import com.ptmanager.backend.modules.identity.api.UserResponse
import com.ptmanager.backend.modules.identity.api.UserRole
import com.ptmanager.backend.modules.identity.api.WorkplaceAccessGuard
import com.ptmanager.backend.modules.workplace.api.Workplaces
import com.ptmanager.backend.modules.workplace.adapter.out.persistence.WorkplaceRepository
import com.ptmanager.backend.modules.workplace.domain.Workplace
import java.security.SecureRandom
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class WorkplaceService(
    private val workplaceRepository: WorkplaceRepository,
    private val accounts: Accounts,
    private val accessGuard: WorkplaceAccessGuard,
    private val qrCodeService: QrCodeService,
) : Workplaces {
    override fun nameOf(id: Long): String? = workplaceRepository.findById(id).orElse(null)?.name

    override fun exists(id: Long): Boolean = workplaceRepository.existsById(id)

    override fun verifyQr(workplaceId: Long, token: String) = qrCodeService.verify(workplaceId, token)

    /** 매장 QR 출근 토큰을 발급한다. (사장이 매장에 게시) */
    fun issueQrToken(workplaceId: Long): String {
        accessGuard.requireMemberOf(workplaceId)
        return qrCodeService.issue(workplaceId)
    }

    fun getWorkplace(id: Long): Workplace {
        accessGuard.requireMemberOf(id)
        return workplaceRepository.findById(id)
            .orNotFound("Workplace not found.")
    }

    fun findMembers(workplaceId: Long, role: UserRole?): List<UserResponse> {
        accessGuard.requireMemberOf(workplaceId)
        return accounts.members(workplaceId, role)
    }

    /** 매장 멤버의 시급을 설정한다. (사장) */
    @Transactional
    fun updateMemberWage(workplaceId: Long, userId: Long, hourlyWage: Int): UserResponse {
        accessGuard.requireMemberOf(workplaceId)
        return accounts.changeWage(workplaceId, userId, hourlyWage)
    }

    /** 매장에서 멤버를 내보낸다. (사장) 유저 계정은 유지하고 매장 소속만 해제한다. */
    @Transactional
    fun removeMember(workplaceId: Long, userId: Long) {
        accessGuard.requireMemberOf(workplaceId)
        // 사장이 자기 자신을 내보내면 매장이 주인 없이 남으므로 막는다.
        if (userId == accessGuard.currentUserId()) {
            throw BusinessException(BusinessError.INVALID_INPUT, "자기 자신은 내보낼 수 없습니다.")
        }
        accounts.remove(workplaceId, userId)
    }

    @Transactional
    fun createWorkplace(name: String, address: String?): Workplace {
        val workplace = workplaceRepository.save(
            Workplace(name = name, address = address, inviteCode = generateUniqueInviteCode()),
        )
        // 생성자는 해당 매장에 소속된다.
        accounts.assign(accessGuard.currentUserId(), workplace.id!!)
        return workplace
    }

    private fun generateUniqueInviteCode(): String {
        var code: String
        do {
            code = buildString {
                repeat(CODE_LENGTH) {
                    append(CODE_ALPHABET[RANDOM.nextInt(CODE_ALPHABET.length)])
                }
            }
        } while (workplaceRepository.existsByInviteCode(code))
        return code
    }

    companion object {
        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val CODE_LENGTH = 6
        private val RANDOM = SecureRandom()
    }
}
