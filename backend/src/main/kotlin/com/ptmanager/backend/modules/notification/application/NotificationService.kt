package com.ptmanager.backend.modules.notification.application

import com.ptmanager.backend.common.orNotFound
import com.ptmanager.backend.modules.notification.adapter.out.persistence.NotificationRepository
import com.ptmanager.backend.modules.notification.api.NotificationType
import com.ptmanager.backend.modules.notification.api.Notifications
import com.ptmanager.backend.modules.notification.domain.Notification
import java.util.NoSuchElementException
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class NotificationService(
    private val notificationRepository: NotificationRepository,
    private val eventPublisher: ApplicationEventPublisher,
) : Notifications {

    fun findByUser(userId: Long, isRead: Boolean?, pageable: Pageable): Page<Notification> =
        if (isRead == null) {
            notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
        } else {
            notificationRepository.findByUserIdAndReadOrderByCreatedAtDesc(userId, isRead, pageable)
        }

    fun unreadCount(userId: Long): Long =
        notificationRepository.countByUserIdAndReadFalse(userId)

    /** 알림 1건. 트랜잭션 보장을 위해 프록시를 타야 하므로 @Transactional 을 유지한다. */
    @Transactional
    override fun notify(
        userId: Long,
        type: NotificationType,
        message: String,
        targetType: String?,
        targetId: Long?,
    ) = notifyAll(listOf(userId), type, message, targetType, targetId)

    /** 여러 사용자에게 같은 알림을 발송한다. (대타 요청·공지 등 fan-out) */
    @Transactional
    override fun notifyAll(
        userIds: List<Long>,
        type: NotificationType,
        message: String,
        targetType: String?,
        targetId: Long?,
    ) {
        if (userIds.isEmpty()) return
        // 인앱 인박스에는 한 번에 배치 저장하고,
        // FCM 푸시는 트랜잭션 커밋 후에만 나가도록 이벤트로 넘긴다. (NotificationPushListener)
        notificationRepository.saveAll(
            userIds.map { userId ->
                Notification(
                    userId = userId,
                    type = type,
                    message = message,
                    targetType = targetType,
                    targetId = targetId,
                    read = false,
                )
            },
        )
        eventPublisher.publishEvent(PushRequested(userIds, type, message, targetType, targetId))
    }

    @Transactional
    fun markRead(id: Long, userId: Long) {
        val notification = notificationRepository.findById(id)
            .orNotFound("Notification not found.")
        // 본인 알림이 아니면 존재 자체를 숨긴다(정보 노출 방지).
        if (notification.userId != userId) {
            throw NoSuchElementException("Notification not found.")
        }
        notification.read = true
    }

    @Transactional
    fun markAllRead(userId: Long) {
        val unread = notificationRepository.findByUserIdAndRead(userId, false)
        unread.forEach { it.read = true }
    }
}
