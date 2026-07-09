package com.ptmanager.backend.modules.notification.api

import jakarta.validation.constraints.NotBlank
import java.time.Instant

data class RegisterDeviceTokenRequest(
    @field:NotBlank val token: String,
    val platform: Platform = Platform.ANDROID,
)

/** 알림 카테고리별 on/off 부분 수정. null인 필드는 변경하지 않는다. */
data class NotificationSettingUpdate(
    val swapEnabled: Boolean? = null,
    val noticeEnabled: Boolean? = null,
    val attendanceEnabled: Boolean? = null,
    val joinRequestEnabled: Boolean? = null,
)

data class DeviceTokenResponse(
    val id: Long?,
    val userId: Long,
    val token: String,
    val platform: Platform,
    val updatedAt: Instant?,
) {
    companion object
}

data class NotificationSettingResponse(
    val userId: Long,
    val swapEnabled: Boolean,
    val noticeEnabled: Boolean,
    val attendanceEnabled: Boolean,
    val joinRequestEnabled: Boolean,
) {
    companion object
}

interface Preferences {
    fun getNotificationSetting(userId: Long): NotificationSettingResponse
    fun updateNotificationSetting(userId: Long, update: NotificationSettingUpdate): NotificationSettingResponse
    fun registerDeviceToken(userId: Long, token: String, platform: Platform): DeviceTokenResponse
    fun deleteDeviceToken(userId: Long, token: String)
    fun forgetDevice(userId: Long, token: String)
}
