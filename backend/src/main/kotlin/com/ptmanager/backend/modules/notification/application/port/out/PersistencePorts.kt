package com.ptmanager.backend.modules.notification.application.port.out

import com.ptmanager.backend.modules.notification.domain.DeviceToken
import com.ptmanager.backend.modules.notification.domain.Notification
import com.ptmanager.backend.modules.notification.domain.NotificationSetting
import java.util.Optional
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable

interface NotificationPort {
    fun findById(id: Long): Optional<Notification>
    fun saveAll(entities: Iterable<Notification>): List<Notification>
    fun findByUserIdOrderByCreatedAtDesc(userId: Long, pageable: Pageable): Page<Notification>
    fun findByUserIdAndReadOrderByCreatedAtDesc(userId: Long, read: Boolean, pageable: Pageable): Page<Notification>
    fun findByUserIdAndRead(userId: Long, read: Boolean): List<Notification>
    fun countByUserIdAndReadFalse(userId: Long): Long
}

interface NotificationSettingPort {
    fun findById(id: Long): Optional<NotificationSetting>
    fun findAllById(ids: Iterable<Long>): List<NotificationSetting>
    fun save(entity: NotificationSetting): NotificationSetting
}

interface DeviceTokenPort {
    fun findByToken(token: String): DeviceToken?
    fun findByUserIdIn(userIds: Collection<Long>): List<DeviceToken>
    fun save(entity: DeviceToken): DeviceToken
    fun flush()
    fun delete(entity: DeviceToken)
    fun deleteByTokenIn(tokens: Collection<String>)
}
