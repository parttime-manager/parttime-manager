package com.ptmanager.backend.modules.identity.adapter.inbound.web

import com.ptmanager.backend.modules.identity.api.UserResponse
import com.ptmanager.backend.modules.identity.application.user.*
import com.ptmanager.backend.modules.notification.api.*
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/users")
class UserController(
    private val userService: UserService,
    private val preferences: Preferences,
) {

    @PatchMapping("/me")
    fun updateProfile(
        @AuthenticationPrincipal userId: Long,
        @Valid @RequestBody request: UpdateProfileRequest,
    ): UserResponse = UserResponse.from(userService.updateProfile(userId, request.name))

    @GetMapping("/me/notification-setting")
    fun getNotificationSetting(@AuthenticationPrincipal userId: Long): NotificationSettingResponse =
        preferences.getNotificationSetting(userId)

    @PatchMapping("/me/notification-setting")
    fun updateNotificationSetting(
        @AuthenticationPrincipal userId: Long,
        @RequestBody request: NotificationSettingUpdate,
    ): NotificationSettingResponse = preferences.updateNotificationSetting(userId, request)

    @PostMapping("/me/device-tokens")
    @ResponseStatus(HttpStatus.CREATED)
    fun registerDeviceToken(
        @AuthenticationPrincipal userId: Long,
        @Valid @RequestBody request: RegisterDeviceTokenRequest,
    ): DeviceTokenResponse =
        preferences.registerDeviceToken(userId, request.token, request.platform)

    @DeleteMapping("/me/device-tokens/{token}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteDeviceToken(
        @AuthenticationPrincipal userId: Long,
        @PathVariable token: String,
    ) = preferences.deleteDeviceToken(userId, token)
}
