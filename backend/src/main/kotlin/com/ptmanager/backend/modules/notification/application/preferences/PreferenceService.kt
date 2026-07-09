package com.ptmanager.backend.modules.notification.application.preferences

import com.ptmanager.backend.modules.notification.api.*
import com.ptmanager.backend.modules.notification.adapter.out.persistence.DeviceTokenRepository
import com.ptmanager.backend.modules.notification.adapter.out.persistence.NotificationSettingRepository
import com.ptmanager.backend.modules.notification.domain.DeviceToken
import com.ptmanager.backend.modules.notification.domain.NotificationSetting
import java.util.NoSuchElementException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

internal fun DeviceTokenResponse.Companion.from(entity: DeviceToken): DeviceTokenResponse = DeviceTokenResponse(
    id = entity.id,
    userId = entity.userId,
    token = entity.token,
    platform = entity.platform,
    updatedAt = entity.updatedAt,
)

internal fun NotificationSettingResponse.Companion.from(entity: NotificationSetting): NotificationSettingResponse = NotificationSettingResponse(
    userId = entity.userId,
    swapEnabled = entity.swapEnabled,
    noticeEnabled = entity.noticeEnabled,
    attendanceEnabled = entity.attendanceEnabled,
    joinRequestEnabled = entity.joinRequestEnabled,
)

@Service
class PreferenceService(
    private val notificationSettingRepository: NotificationSettingRepository,
    private val deviceTokenRepository: DeviceTokenRepository,
) : Preferences {
    @Transactional
    override fun forgetDevice(userId: Long, token: String) {
        deviceTokenRepository.findByToken(token)?.let {
            if (it.userId == userId) deviceTokenRepository.delete(it)
        }
    }

    override fun getNotificationSetting(userId: Long) = NotificationSettingResponse.from(setting(userId))

    private fun setting(userId: Long): NotificationSetting =
        notificationSettingRepository.findById(userId)
            .orElseGet { NotificationSetting(userId = userId) }

    @Transactional
    override fun updateNotificationSetting(userId: Long, update: NotificationSettingUpdate): NotificationSettingResponse {
        val setting = setting(userId)
        update.swapEnabled?.let { setting.swapEnabled = it }
        update.noticeEnabled?.let { setting.noticeEnabled = it }
        update.attendanceEnabled?.let { setting.attendanceEnabled = it }
        update.joinRequestEnabled?.let { setting.joinRequestEnabled = it }
        return NotificationSettingResponse.from(notificationSettingRepository.save(setting))
    }

    @Transactional
    override fun registerDeviceToken(userId: Long, token: String, platform: Platform): DeviceTokenResponse {
        val deviceToken = deviceTokenRepository.findByToken(token)
            ?: DeviceToken(token = token)
        deviceToken.userId = userId
        deviceToken.platform = platform
        val saved = deviceTokenRepository.save(deviceToken)
        deviceTokenRepository.flush()
        return DeviceTokenResponse.from(saved)
    }

    @Transactional
    override fun deleteDeviceToken(userId: Long, token: String) {
        val deviceToken = deviceTokenRepository.findByToken(token)
            ?: throw NoSuchElementException("Device token not found.")
        // 본인 토큰이 아니면 존재 자체를 숨긴다(404).
        if (deviceToken.userId != userId) {
            throw NoSuchElementException("Device token not found.")
        }
        deviceTokenRepository.delete(deviceToken)
    }
}
