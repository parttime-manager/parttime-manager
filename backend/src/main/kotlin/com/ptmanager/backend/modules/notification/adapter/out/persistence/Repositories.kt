package com.ptmanager.backend.modules.notification.adapter.out.persistence

import com.ptmanager.backend.modules.notification.application.port.out.DeviceTokenPort
import com.ptmanager.backend.modules.notification.application.port.out.NotificationPort
import com.ptmanager.backend.modules.notification.application.port.out.NotificationSettingPort
import com.ptmanager.backend.modules.notification.domain.DeviceToken
import com.ptmanager.backend.modules.notification.domain.Notification
import com.ptmanager.backend.modules.notification.domain.NotificationSetting
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Component

interface NotificationRepository : JpaRepository<Notification, Long> {

    fun findByUserIdOrderByCreatedAtDesc(userId: Long, pageable: Pageable): Page<Notification>

    fun findByUserIdAndReadOrderByCreatedAtDesc(userId: Long, read: Boolean, pageable: Pageable): Page<Notification>

    /** markAllRead 용 (페이지네이션 없이 미읽음 전체). */
    fun findByUserIdAndRead(userId: Long, read: Boolean): List<Notification>

    fun countByUserIdAndReadFalse(userId: Long): Long
}

interface NotificationSettingRepository : JpaRepository<NotificationSetting, Long>

interface DeviceTokenRepository : JpaRepository<DeviceToken, Long> {

    fun findByToken(token: String): DeviceToken?

    fun findByUserIdIn(userIds: Collection<Long>): List<DeviceToken>

    fun deleteByTokenIn(tokens: Collection<String>)
}

@Component
class NotificationPersistenceAdapter(private val repo: NotificationRepository) : NotificationPort {
    override fun findById(id: Long) = repo.findById(id)
    override fun saveAll(entities: Iterable<Notification>): List<Notification> = repo.saveAll(entities)
    override fun findByUserIdOrderByCreatedAtDesc(userId: Long, pageable: Pageable) =
        repo.findByUserIdOrderByCreatedAtDesc(userId, pageable)
    override fun findByUserIdAndReadOrderByCreatedAtDesc(userId: Long, read: Boolean, pageable: Pageable) =
        repo.findByUserIdAndReadOrderByCreatedAtDesc(userId, read, pageable)
    override fun findByUserIdAndRead(userId: Long, read: Boolean) = repo.findByUserIdAndRead(userId, read)
    override fun countByUserIdAndReadFalse(userId: Long) = repo.countByUserIdAndReadFalse(userId)
}

@Component
class NotificationSettingPersistenceAdapter(private val repo: NotificationSettingRepository) : NotificationSettingPort {
    override fun findById(id: Long) = repo.findById(id)
    override fun findAllById(ids: Iterable<Long>): List<NotificationSetting> = repo.findAllById(ids)
    override fun save(entity: NotificationSetting) = repo.save(entity)
}

@Component
class DeviceTokenPersistenceAdapter(private val repo: DeviceTokenRepository) : DeviceTokenPort {
    override fun findByToken(token: String) = repo.findByToken(token)
    override fun findByUserIdIn(userIds: Collection<Long>) = repo.findByUserIdIn(userIds)
    override fun save(entity: DeviceToken) = repo.save(entity)
    override fun flush() = repo.flush()
    override fun delete(entity: DeviceToken) = repo.delete(entity)
    override fun deleteByTokenIn(tokens: Collection<String>) = repo.deleteByTokenIn(tokens)
}
